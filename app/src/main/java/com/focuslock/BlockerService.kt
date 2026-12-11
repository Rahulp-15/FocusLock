package com.focuslock

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager

/**
 * While a session is active, any window that is not on the allow-list
 * (this app, system UI, phone calls, keyboard, optionally WhatsApp/SMS)
 * is immediately replaced by the lock screen. Settings is NOT allowed,
 * so the accessibility switch can't be turned off during a session.
 * Notifications still arrive normally in the shade.
 */
class BlockerService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!Store.active(this)) return
        val pkg = event.packageName?.toString() ?: return
        if (isAllowed(pkg)) return
        startActivity(
            Intent(this, LockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
    }

    private fun isAllowed(pkg: String): Boolean {
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return true

        // Phone calls (incl. emergency) must always work.
        val dialer = getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        if (pkg == dialer || pkg.contains("incallui") || pkg.contains("dialer")) return true

        // Keyboards, otherwise typing the PIN / emergency text would be blocked.
        val imm = getSystemService(InputMethodManager::class.java)
        if (imm.enabledInputMethodList.any { it.packageName == pkg }) return true

        // Optional: allow opening WhatsApp and the default SMS app.
        if (Store.allowOpen(this)) {
            if (pkg == "com.whatsapp" || pkg == Telephony.Sms.getDefaultSmsPackage(this)) return true
        }
        return false
    }

    override fun onInterrupt() {}
}
