package dev.mannevral.geminiwatchdiag

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GeminiAccessibilityProbe : AccessibilityService() {
    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_FOCUSED or
                    AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val root = rootInActiveWindow ?: return
        val sb = StringBuilder()
        sb.appendLine("Captured: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
        sb.appendLine("Package: ${event.packageName ?: "unknown"}")
        sb.appendLine("Event: ${event.eventType}")
        sb.appendLine("Window: ${root.className}")
        sb.appendLine("---- VISIBLE NODE TREE (max 100 nodes) ----")
        var count = 0
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || count >= 100 || depth > 12) return
            count++
            val indent = " ".repeat(depth.coerceAtMost(12) * 2)
            val text = node.text?.toString()?.replace('\n', ' ')?.take(160)
            val desc = node.contentDescription?.toString()?.replace('\n', ' ')?.take(120)
            sb.append(indent).append(node.className)
                .append(" id=").append(node.viewIdResourceName)
                .append(" text=").append(text)
                .append(" desc=").append(desc)
                .append(" editable=").append(node.isEditable)
                .append(" focused=").append(node.isFocused)
                .append(" clickable=").append(node.isClickable)
                .appendLine()
            for (i in 0 until node.childCount) walk(node.getChild(i), depth + 1)
        }
        walk(root, 0)
        getSharedPreferences("probe", MODE_PRIVATE).edit()
            .putString("last_snapshot", sb.toString()).apply()
    }

    override fun onInterrupt() {}

    companion object {
        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, GeminiAccessibilityProbe::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            return splitter.any { it.equals(expected.flattenToString(), ignoreCase = true) }
        }
    }
}
