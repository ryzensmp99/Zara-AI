package com.zaraai.assistant.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ZaraAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName != null) {
            lastPackageName = event.packageName.toString()
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun readScreenText(maxItems: Int = 80): String {
        val root = rootInActiveWindow ?: return ""
        val collected = LinkedHashSet<String>()
        traverseText(root, collected, maxItems)
        return collected.joinToString(separator = "\n")
    }

    private fun traverseText(
        node: AccessibilityNodeInfo?,
        output: MutableSet<String>,
        maxItems: Int
    ) {
        if (node == null || output.size >= maxItems) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.length > 1) {
            output.add(text)
        } else if (desc.length > 1) {
            output.add(desc)
        }
        for (i in 0 until node.childCount) {
            if (output.size >= maxItems) break
            traverseText(node.getChild(i), output, maxItems)
        }
    }

    fun clickElementByText(target: String): Boolean {
        val query = target.trim().lowercase()
        if (query.isEmpty()) return false
        val root = rootInActiveWindow ?: return false
        val match = findMatchingNode(root, query) ?: return false
        var current: AccessibilityNodeInfo? = match
        while (current != null) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
        }
        return false
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        if (text.contains(query) || desc.contains(query)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findMatchingNode(node.getChild(i), query)
            if (found != null) return found
        }
        return null
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findScrollableNode(root)
        if (scrollable != null) {
            val action = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            if (scrollable.performAction(action)) return true
        }
        return dispatchScrollGesture(forward)
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollableNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun dispatchScrollGesture(forward: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val startY = if (forward) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.30f
        val endY = if (forward) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.75f

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 260))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    companion object {
        @Volatile
        var instance: ZaraAccessibilityService? = null
            private set

        @Volatile
        var lastPackageName: String? = null
            private set

        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, ZaraAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentString = splitter.next()
                val enabledComponent = ComponentName.unflattenFromString(componentString)
                if (enabledComponent != null && enabledComponent == expected) {
                    return true
                }
            }
            return false
        }
    }
}
