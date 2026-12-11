package com.focuslock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.format.DateFormat
import java.util.Date

/** Foreground service: keeps the app alive during both active lock and 10-min excuse breaks. */
class LockService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scheduleCurrentPhase()
        return START_STICKY
    }

    private fun scheduleCurrentPhase() {
        handler.removeCallbacksAndMessages(null)
        Store.resolveExcuseIfExpired(this)
        val now = System.currentTimeMillis()

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("lock", "Focus lock", NotificationManager.IMPORTANCE_LOW)
        )

        if (Store.isInExcuse(this)) {
            val exEnd = Store.excuseEnd(this)
            val resumeAt = DateFormat.getTimeFormat(this).format(Date(exEnd))
            val left = Store.excusesLeft(this)
            val n = Notification.Builder(this, "lock")
                .setSmallIcon(R.drawable.ic_stat_lock)
                .setContentTitle("Excuse break active")
                .setContentText("Focus lock resumes at $resumeAt ($left excuses left)")
                .setOngoing(true)
                .build()
            startFg(n)

            handler.postDelayed({
                Store.resolveExcuseIfExpired(this)
                if (Store.active(this)) {
                    startActivity(
                        Intent(this, LockActivity::class.java).addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    )
                    scheduleCurrentPhase()
                } else {
                    stopSelf()
                }
            }, (exEnd - now).coerceAtLeast(100L))
            return
        }

        val end = Store.end(this)
        if (end <= now) {
            stopSelf()
            return
        }

        val until = DateFormat.getTimeFormat(this).format(Date(end))
        val n = Notification.Builder(this, "lock")
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle("Focus lock active")
            .setContentText("Phone locked until $until")
            .setOngoing(true)
            .build()
        startFg(n)

        handler.postDelayed({
            Store.stop(this)
            stopSelf()
        }, (end - now).coerceAtLeast(100L))
    }

    private fun startFg(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
