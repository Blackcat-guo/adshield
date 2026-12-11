package com.jingping.adshield.skip

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppGraph.init(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName) return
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
        super.onDestroy()
    }
}
