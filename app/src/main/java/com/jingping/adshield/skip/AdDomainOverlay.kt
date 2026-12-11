package com.jingping.adshield.skip

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.jingping.adshield.core.AdDomainHeuristics
import com.jingping.adshield.data.TrafficEvent

/**
 * 无障碍长按识别浮层：列出最近几秒经过 VPN 的域名，点选即可立即写入拦截/放行规则。
 * 使用 TYPE_ACCESSIBILITY_OVERLAY，不需要悬浮窗权限。
 */
class AdDomainOverlay(private val service: AccessibilityService) {

    private val handler = Handler(Looper.getMainLooper())
    private val windowManager: WindowManager
        get() = service.getSystemService(WindowManager::class.java)
    private var root: View? = null
    private val dismissRunnable = Runnable { dismiss() }

    fun show(
        anchorLabel: String?,
        events: List<TrafficEvent>,
        onBlock: (String) -> Unit,
        onAllow: (String) -> Unit
    ) {
        dismiss()
        val density = service.resources.displayMetrics.density
        val dp: (Int) -> Int = { value -> (value * density + 0.5f).toInt() }

        val wrapper = FrameLayout(service).apply {
            setPadding(dp(14), dp(14), dp(14), dp(24))
        }
        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#E5E5EA"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(12))
            elevation = dp(12).toFloat()
        }

        card.addView(TextView(service).apply {
            text = "识别广告域名"
            setTextColor(Color.parseColor("#111114"))
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        card.addView(TextView(service).apply {
            text = if (anchorLabel.isNullOrBlank()) {
                "长按位置附近 8 秒内的网络请求，选择要处理的域名"
            } else {
                "「" + anchorLabel.take(24) + "」附近 8 秒内的网络请求"
            }
            setTextColor(Color.parseColor("#6E6E73"))
            textSize = 12f
            setPadding(0, dp(3), 0, dp(6))
        })

        val candidates = events
            .filter { it.host.isNotBlank() }
            .distinctBy { it.host }
            .sortedWith(compareByDescending<TrafficEvent> { AdDomainHeuristics.score(it.host) }.thenByDescending { it.time })
            .take(7)

        if (candidates.isEmpty()) {
            card.addView(TextView(service).apply {
                text = "最近 8 秒没有记录到域名。请先在首页开启防护，再重试长按。"
                setTextColor(Color.parseColor("#6E6E73"))
                textSize = 13f
                setPadding(0, dp(10), 0, dp(10))
            })
        } else {
            candidates.forEachIndexed { index, event ->
                if (index > 0) card.addView(View(service).apply {
                    setBackgroundColor(Color.parseColor("#EFEFF4"))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                })
                card.addView(buildRow(event, dp, onBlock, onAllow))
            }
        }

        card.addView(TextView(service).apply {
            text = "长按位置与域名不一定唯一对应，请按需选择；拦截会写入自定义规则并立即生效。"
            setTextColor(Color.parseColor("#8E8E93"))
            textSize = 10.5f
            setPadding(0, dp(8), 0, 0)
        })

        val close = TextView(service).apply {
            text = "关闭"
            setTextColor(Color.parseColor("#0A84FF"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(2))
            setOnClickListener { dismiss() }
        }
        card.addView(close)

        wrapper.addView(card)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
        }

        runCatching {
            windowManager.addView(wrapper, params)
            root = wrapper
            handler.postDelayed(dismissRunnable, 15_000L)
        }
    }

    private fun buildRow(
        event: TrafficEvent,
        dp: (Int) -> Int,
        onBlock: (String) -> Unit,
        onAllow: (String) -> Unit
    ): View {
        val row = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(9), 0, dp(9))
        }
        val texts = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(service).apply {
            text = event.host
            setTextColor(Color.parseColor("#111114"))
            textSize = 14f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        val channel = when (event.channel) {
            com.jingping.adshield.data.TrafficChannel.DNS -> "DNS"
            com.jingping.adshield.data.TrafficChannel.HTTP -> "HTTP"
            com.jingping.adshield.data.TrafficChannel.HTTPS -> "HTTPS"
        }
        texts.addView(TextView(service).apply {
            text = if (AdDomainHeuristics.isLikelyAd(event.host)) {
                "疑似广告 · " + channel + (event.ip?.let { " · " + it } ?: "")
            } else {
                "普通请求 · " + channel + (event.ip?.let { " · " + it } ?: "")
            }
            setTextColor(
                if (AdDomainHeuristics.isLikelyAd(event.host)) Color.parseColor("#FF9500")
                else Color.parseColor("#8E8E93")
            )
            textSize = 10.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        row.addView(actionButton("拦截", "#FF3B30") {
            onBlock(event.host)
            dismiss()
        })
        row.addView(actionButton("放行", "#34C759") {
            onAllow(event.host)
            dismiss()
        })
        return row
    }

    private fun actionButton(label: String, color: String, onClick: () -> Unit): TextView =
        TextView(service).apply {
            text = label
            setTextColor(Color.parseColor(color))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding((10 * service.resources.displayMetrics.density).toInt(), 0, 0, 0)
            setOnClickListener { onClick() }
        }

    fun dismiss() {
        handler.removeCallbacks(dismissRunnable)
        val view = root ?: return
        root = null
        runCatching { windowManager.removeView(view) }
    }
}
