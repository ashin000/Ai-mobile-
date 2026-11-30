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
    override fun onServiceConnected() { active = this }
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
