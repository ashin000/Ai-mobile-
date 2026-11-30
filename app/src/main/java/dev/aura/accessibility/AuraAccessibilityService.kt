package dev.aura.accessibility

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.*

/** Only a confirmed, short-lived voice request can press WhatsApp's Send button. */
class AuraAccessibilityService : AccessibilityService() {
    companion object { var active: AuraAccessibilityService? = null; private set }
    override fun onServiceConnected() { active = this; updateScope() }

    fun updateScope() {
        serviceInfo = serviceInfo.apply {
            packageNames = if (getSharedPreferences("voice", MODE_PRIVATE).getBoolean("screenControls", false)) null
                else arrayOf("com.whatsapp")
        }
    }

    fun currentAppWindow(): AccessibilityNodeInfo? {
        if (getSystemService(KeyguardManager::class.java).isDeviceLocked ||
            !getSharedPreferences("voice", MODE_PRIVATE).getBoolean("screenControls", false)) return null
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString() ?: return null
        if (packageManager.getLaunchIntentForPackage(pkg) == null) return null
        return root
    }

    fun button(root: AccessibilityNodeInfo, label: String): AccessibilityNodeInfo? {
        val matches = root.findAccessibilityNodeInfosByText(label).filter {
            it.isVisibleToUser && !it.isPassword && it.isEnabled &&
                (it.text?.toString().equals(label,true) || it.contentDescription?.toString().equals(label,true))
        }.mapNotNull { child ->
            generateSequence(child) { it.parent }.take(12).firstOrNull { it.isClickable && it.isVisibleToUser && it.isEnabled }
        }.distinct()
        return matches.singleOrNull()
    }

    fun scroll(root: AccessibilityNodeInfo, forward: Boolean): Boolean {
        val action = if (forward) AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD
        val queue = java.util.ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var target: AccessibilityNodeInfo? = null
        var visited = 0
        while (queue.isNotEmpty() && visited++ < 1000) {
            val node = queue.removeFirst()
            if (!node.isVisibleToUser) continue
            if (node.isEnabled && action in node.actionList) {
                if (target != null) return false
                target = node
            }
            repeat(node.childCount) { node.getChild(it)?.let(queue::addLast) }
        }
        return queue.isEmpty() && target?.performAction(action.id) == true
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() { active = null; super.onDestroy() }

    suspend fun send(name: String, number: String, body: String): Boolean {
        val pkg = "com.whatsapp"
        val uri = Uri.parse("https://wa.me/" + number.removePrefix("+")).buildUpon().appendQueryParameter("text",body).build()
        startActivity(Intent(Intent.ACTION_VIEW,uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val deadline = SystemClock.elapsedRealtime() + 10000
        while (SystemClock.elapsedRealtime() < deadline) {
            delay(250)
            if (active !== this || getSystemService(KeyguardManager::class.java).isDeviceLocked) return false
            val root = rootInActiveWindow ?: continue
            if (root.packageName != pkg) continue
            fun nodes(id: String) = root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
            val title = nodes("conversation_contact_name").singleOrNull()?.text?.toString()
            if (!name.equals(title,true) || nodes("entry").singleOrNull()?.text?.toString() != body) continue
            val send = nodes("send").singleOrNull() ?: continue
            if (send.isVisibleToUser && send.isEnabled && send.isClickable) return send.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        return false
    }
}
