package com.jingping.adshield.skip

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.jingping.adshield.AppGraph
import com.jingping.adshield.core.SkipMatcher
import com.jingping.adshield.core.UiNodeSnapshot
import com.jingping.adshield.data.FilterMode
import com.jingping.adshield.util.ClickThrottle
import java.util.concurrent.atomic.AtomicBoolean

class SkipAccessibilityService : AccessibilityService() {

    private val matcher = SkipMatcher(
        rewardGuard = { AppGraph.settings.listenRewardGuard.value }
    )
    private val throttle = ClickThrottle()
    private val handler = Handler(Looper.getMainLooper())
    private val pending = AtomicBoolean(false)
    private var lastScanPackage: String = ""
    private val overlay by lazy { AdDomainOverlay(this) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppGraph.init(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName) return

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) {
            if (AppGraph.settings.longPressIdentify.value && shouldHandle(pkg)) {
                handleLongPress(event)
            }
            return
        }

        if (!AppGraph.settings.skipEnabled.value) return
        if (!shouldHandle(pkg)) return

        val windowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (pending.get()) return
        pending.set(true)
        lastScanPackage = pkg
        val delay = if (windowChange) 260L else 380L
        handler.postDelayed({
            pending.set(false)
            scanAndClick(pkg)
        }, delay)
    }

    /** 长按识别：把长按元素附近的最近网络请求列出，用户点选后立即写规则。 */
    private fun handleLongPress(event: AccessibilityEvent) {
        val source = event.source
        val label = source?.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: source?.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: event.text?.joinToString(" ")?.trim()?.takeIf { it.isNotEmpty() }
        val events = AppGraph.traffic.recentSince(8_000L, 40)
        if (events.isEmpty()) {
            Toast.makeText(this, "最近 8 秒没有网络请求，请先开启防护", Toast.LENGTH_SHORT).show()
            return
        }
        overlay.show(
            anchorLabel = label,
            events = events,
            onBlock = { host -> applyDomainRule(host, allow = false) },
            onAllow = { host -> applyDomainRule(host, allow = true) }
        )
    }

    /** 与设置页的域名管理保持一致：写入前先从黑白名单中移除同名条目，避免冲突。 */
    private fun applyDomainRule(host: String, allow: Boolean) {
        val target = host.trim().lowercase()
        if (target.isEmpty()) return
        val settings = AppGraph.settings
        fun filter(text: String): String = text.lines()
            .filter { line ->
                line.trim().substringAfterLast(' ')
                    .removePrefix("@@").removePrefix("||").removeSuffix("^")
                    .lowercase() != target
            }
            .joinToString("\n")
            .trim()
        fun append(text: String): String = if (text.isBlank()) target else text + "\n" + target

        val custom = filter(settings.customRules.value)
        val whitelist = filter(settings.whitelist.value)
        if (allow) settings.setWhitelist(append(whitelist)) else settings.setCustomRules(append(custom))
        if (allow) settings.setCustomRules(custom) else settings.setWhitelist(whitelist)
        AppGraph.rules.rebuild()
        Toast.makeText(this, (if (allow) "已放行 " else "已拦截 ") + target, Toast.LENGTH_SHORT).show()
    }

    private fun shouldHandle(pkg: String): Boolean {
        val settings = AppGraph.settings
        return if (settings.filterMode.value == FilterMode.SELECTED) {
            pkg in settings.selectedPackages.value
        } else {
            true
        }
    }

    private fun scanAndClick(pkg: String) {
        if (!AppGraph.settings.skipEnabled.value) return
        if (!shouldHandle(pkg)) return
        val root = rootInActiveWindow ?: return
        val nodes = ArrayList<UiNodeSnapshot>(64)
        val nodeMap = HashMap<String, AccessibilityNodeInfo>(64)
        collect(root, nodes, nodeMap, 0)
        val decision = matcher.decide(pkg, nodes) ?: return
        val text = decision.nodeText ?: return
        if (!throttle.allow(pkg, text)) return
        val node = nodeMap[text] ?: return
        if (clickNode(node)) {
            AppGraph.stats.recordSkip(pkg, text)
            throttle.record(pkg, text)
        } else if (clickByGesture(node)) {
            AppGraph.stats.recordSkip(pkg, text)
            throttle.record(pkg, text)
        }
    }

    private fun collect(
        node: AccessibilityNodeInfo?,
        out: ArrayList<UiNodeSnapshot>,
        nodeMap: HashMap<String, AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > 28 || out.size >= 500) return
        val text = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        if (!text.isNullOrEmpty() || !desc.isNullOrEmpty()) {
            out.add(
                UiNodeSnapshot(
                    text = text,
                    contentDescription = desc,
                    viewId = node.viewIdResourceName,
                    clickable = node.isClickable,
                    actionCount = node.actionList?.size ?: 0
                )
            )
            val label = text?.takeIf { it.isNotEmpty() } ?: desc
            if (label != null && label.length <= 24 && !nodeMap.containsKey(label)) {
                nodeMap[label] = node
            }
        }
        for (i in 0 until node.childCount) {
            collect(node.getChild(i), out, nodeMap, depth + 1)
        }
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 4) {
            if (current.isClickable) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            current = current.parent
            depth++
        }
        return false
    }

    private fun clickByGesture(node: AccessibilityNodeInfo): Boolean {
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val path = Path().apply { moveTo(rect.exactCenterX(), rect.exactCenterY()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        overlay.dismiss()
        super.onDestroy()
    }
}
