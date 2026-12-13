package com.jingping.adshield.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import com.jingping.adshield.AppGraph
import com.jingping.adshield.MainActivity
import com.jingping.adshield.R
import com.jingping.adshield.data.FilterMode
import com.jingping.adshield.util.VpnController
import java.util.concurrent.atomic.AtomicBoolean

class AdShieldVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var proxy: DnsProxy? = null
    private var adProxy: AdProxy? = null
    private val stopping = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastNotifyAt = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                shutdown()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 10)
                VpnState.pauseFor(minutes)
                updateNotification(force = true)
                return START_STICKY
            }
            else -> {
                if (VpnState.running.value && proxy != null) {
                    // 从最近任务划掉后可能通过 startForegroundService 重新拉起，
                    // 这里再声明一次前台状态，满足系统的 5 秒内 startForeground 要求。
                    runCatching { startForegroundSafely() }
                    updateNotification(force = true)
                    return START_STICKY
                }
                startVpn()
            }
        }
        return START_STICKY
    }

    private fun startVpn() {
        AppGraph.init(this)
        stopping.set(false)
        createChannel()

        if (!startForegroundSafely()) {
            VpnState.setError("无法启动前台服务")
            runCatching { stopForeground(true) }
            stopSelf()
            return
        }

        val strongMode = AppGraph.settings.strongMode.value
        if (strongMode) {
            val local = AdProxy(
                matcher = { com.jingping.adshield.data.RuleRuntime.engine },
                protect = { socket -> runCatching { protect(socket) }.getOrDefault(false) },
                onBlocked = { host, ruleId ->
                    runCatching { AppGraph.stats.recordBlocked(host, ruleId) }
                    maybeNotify()
                },
                upstreamProvider = { AppGraph.settings.upstreamProxy() },
                traffic = AppGraph.traffic,
                rateLimit = { AppGraph.rateLimiter }
            )
            if (!local.start(AdProxy.DEFAULT_PORT)) {
                VpnState.setError("强力模式启动失败：本地代理端口被占用")
                runCatching { stopForeground(true) }
                stopSelf()
                return
            }
            adProxy = local
        }

        val built = try {
            buildTun(strongMode)
        } catch (e: Exception) {
            adProxy?.stop()
            adProxy = null
            VpnState.setError(e.message ?: "VPN 建立失败")
            runCatching { stopForeground(true) }
            stopSelf()
            return
        }
        if (built == null) {
            adProxy?.stop()
            adProxy = null
            VpnState.setError("VPN 权限被拒绝，请在首页重新开启")
            runCatching { stopForeground(true) }
            stopSelf()
            return
        }

        tun = built
        VpnState.setRunning(true)
        VpnState.setError(null)
        VpnState.pauseFor(0)

        val dnsProxy = DnsProxy(
            tun = built,
            matcher = { com.jingping.adshield.data.RuleRuntime.engine },
            upstream = { AppGraph.settings.dnsUpstream.value },
            blockResponse = { AppGraph.settings.blockResponse.value },
            paused = { VpnState.isPaused() },
            protect = { socket -> runCatching { protect(socket) }.getOrDefault(false) },
            onBlocked = { host, ruleId ->
                runCatching { AppGraph.stats.recordBlocked(host, ruleId) }
                maybeNotify()
            },
            traffic = AppGraph.traffic,
            rateLimit = { AppGraph.rateLimiter }
        )
        proxy = dnsProxy
        dnsProxy.start()
        updateNotification(force = true)
    }

    private fun buildTun(strongMode: Boolean): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession(if (strongMode) "净屏 · DNS + HTTP/HTTPS 广告过滤" else "净屏 · DNS 广告过滤")
            .setMtu(1500)
            .addAddress("10.111.222.1", 32)
            .addDnsServer("10.111.222.2")
            .addRoute("10.111.222.2", 32)
            .addAddress("fd00:ad51::1", 128)
            .addDnsServer("fd00:ad51::2")
            .addRoute("fd00:ad51::2", 128)
            .setBlocking(true)

        if (strongMode) {
            // 让支持系统代理的应用把 HTTP/HTTPS 请求交给本机代理；HTTPS 只读取 CONNECT 主机名，不做 MITM。
            runCatching {
                builder.setHttpProxy(ProxyInfo.buildDirectProxy("127.0.0.1", AdProxy.DEFAULT_PORT))
            }
        }

        val settings = AppGraph.settings
        if (settings.filterMode.value == FilterMode.SELECTED) {
            val packages = settings.selectedPackages.value
            if (packages.isNotEmpty()) {
                packages.forEach { pkg ->
                    runCatching { builder.addAllowedApplication(pkg) }
                }
            } else {
                runCatching { builder.addAllowedApplication(packageName) }
            }
        } else {
            runCatching { builder.addDisallowedApplication(packageName) }
        }
        return builder.establish()
    }

    private fun startForegroundSafely(): Boolean {
        val notification = buildNotification()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Exception) {
            // 某些 ROM 对前台服务类型校验严格，退回普通前台服务
            runCatching { startForeground(NOTIFICATION_ID, notification) }.isSuccess
        }
    }

    private fun maybeNotify() {
        val now = System.currentTimeMillis()
        if (now - lastNotifyAt < 3000) return
        lastNotifyAt = now
        mainHandler.post { updateNotification() }
    }

    private fun updateNotification(force: Boolean = false) {
        if (!VpnState.running.value && !force) return
        val manager = getSystemService(NotificationManager::class.java)
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun buildNotification(): Notification {
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), pendingFlags
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AdShieldVpnService::class.java).setAction(ACTION_STOP),
            pendingFlags
        )
        val pauseIntent = PendingIntent.getService(
            this, 2,
            Intent(this, AdShieldVpnService::class.java).setAction(ACTION_PAUSE).putExtra(EXTRA_MINUTES, 10),
            pendingFlags
        )
        val today = runCatching { AppGraph.stats.todayBlocked.value }.getOrDefault(0)
        val paused = VpnState.isPaused()
        val strong = AppGraph.settings.strongMode.value
        val text = when {
            paused -> "已暂停 10 分钟，广告可能恢复显示"
            strong && today > 0 -> "强力模式 · 今日已拦截 $today 个广告请求"
            strong -> "强力模式：DNS + HTTP/HTTPS 广告过滤"
            today > 0 -> "今日已拦截 $today 个广告域名"
            else -> "正在通过本地 DNS 过滤广告域名"
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("净屏 · 防护中")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(R.drawable.ic_shield, if (paused) "继续防护" else "暂停 10 分钟", pauseIntent).build())
            .addAction(Notification.Action.Builder(R.drawable.ic_shield, "停止", stopIntent).build())
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

    private fun shutdown() {
        if (!stopping.compareAndSet(false, true)) return
        runCatching { AppGraph.stats.flushAsync() }
        runCatching { proxy?.stop() }
        proxy = null
        runCatching { adProxy?.stop() }
        adProxy = null
        runCatching { tun?.close() }
        tun = null
        VpnState.setRunning(false)
        VpnState.setError(null)
        runCatching { stopForeground(true) }
        runCatching { stopSelf() }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // manifest 里 stopWithTask=false，保证划掉任务时还能收到这个回调。
        // 常驻开启：重新拉起前台服务；常驻关闭：结束当前 VPN，避免划掉后仍占后台。
        if (!stopping.get() && VpnState.running.value) {
            if (AppGraph.settings.backgroundResident.value) {
                val restart = Intent(this, AdShieldVpnService::class.java).setAction(ACTION_START)
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(restart)
                    } else {
                        startService(restart)
                    }
                }
            } else {
                shutdown()
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onRevoke() {
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        runCatching { proxy?.stop() }
        proxy = null
        runCatching { adProxy?.stop() }
        adProxy = null
        runCatching { tun?.close() }
        tun = null
        VpnState.setRunning(false)
        runCatching { AppGraph.stats.flushAsync() }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.jingping.adshield.action.START"
        const val ACTION_STOP = "com.jingping.adshield.action.STOP"
        const val ACTION_PAUSE = "com.jingping.adshield.action.PAUSE"
        const val EXTRA_MINUTES = "minutes"
        private const val CHANNEL_ID = "adshield_status"
        private const val NOTIFICATION_ID = 1001

        fun start(context: android.content.Context) = VpnController.start(context)
        fun stop(context: android.content.Context) = VpnController.stop(context)
    }
}
