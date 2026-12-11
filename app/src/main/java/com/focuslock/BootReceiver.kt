package com.focuslock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** If the phone is rebooted mid-session (locked or on excuse break), resume it. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Store.hasSession(context)) {
            ContextCompat.startForegroundService(context, Intent(context, LockService::class.java))
            if (Store.active(context)) {
                context.startActivity(
                    Intent(context, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
