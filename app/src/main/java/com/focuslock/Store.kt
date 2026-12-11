package com.focuslock

import android.content.Context

/** Persistent store so the lock and excuse state survive app kills and reboots. */
object Store {
    const val EXCUSE_DURATION_MS = 10 * 60_000L

    private fun p(c: Context) = c.getSharedPreferences("focuslock", Context.MODE_PRIVATE)

    @Synchronized
    fun start(c: Context, minutes: Int, excuses: Int, allowOpen: Boolean, allowExit: Boolean) {
        val total = minutes * 60_000L
        p(c).edit()
            .putLong("total_ms", total)
            .putLong("end", System.currentTimeMillis() + total)
            .putInt("excuses_left", excuses.coerceIn(1, 10))
            .putLong("excuse_end", 0L)
            .putLong("paused_remaining", 0L)
            .putBoolean("open", allowOpen)
            .putBoolean("exit", allowExit)
            .commit()
    }

    @Synchronized
    fun resolveExcuseIfExpired(c: Context) {
        val prefs = p(c)
        val exEnd = prefs.getLong("excuse_end", 0L)
        val now = System.currentTimeMillis()
        if (exEnd > 0L && exEnd <= now) {
            val rem = prefs.getLong("paused_remaining", 0L)
            if (rem > 0L) {
                prefs.edit()
                    .putLong("end", now + rem)
                    .putLong("excuse_end", 0L)
                    .putLong("paused_remaining", 0L)
                    .commit()
            } else {
                stop(c)
            }
        }
    }

    @Synchronized
    fun takeExcuse(c: Context): Boolean {
        resolveExcuseIfExpired(c)
        val prefs = p(c)
        val now = System.currentTimeMillis()
        val currentEnd = prefs.getLong("end", 0L)
        val leftCount = prefs.getInt("excuses_left", 0)
        val exEnd = prefs.getLong("excuse_end", 0L)
        if (exEnd > now || currentEnd <= now || leftCount <= 0) return false

        val remaining = (currentEnd - now).coerceAtLeast(0L)
        prefs.edit()
            .putLong("paused_remaining", remaining)
            .putLong("excuse_end", now + EXCUSE_DURATION_MS)
            .putLong("end", 0L)
            .putInt("excuses_left", leftCount - 1)
            .commit()
        return true
    }

    @Synchronized
    fun endExcuseEarly(c: Context) {
        val prefs = p(c)
        val now = System.currentTimeMillis()
        val exEnd = prefs.getLong("excuse_end", 0L)
        if (exEnd > now) {
            val rem = prefs.getLong("paused_remaining", 0L)
            if (rem > 0L) {
                prefs.edit()
                    .putLong("end", now + rem)
                    .putLong("excuse_end", 0L)
                    .putLong("paused_remaining", 0L)
                    .commit()
            } else {
                stop(c)
            }
        }
    }

    fun totalMs(c: Context) = p(c).getLong("total_ms", 0L)
    fun end(c: Context) = p(c).getLong("end", 0L)
    fun excuseEnd(c: Context) = p(c).getLong("excuse_end", 0L)
    fun pausedRemaining(c: Context) = p(c).getLong("paused_remaining", 0L)
    fun excusesLeft(c: Context) = p(c).getInt("excuses_left", 0)

    fun isInExcuse(c: Context): Boolean = excuseEnd(c) > System.currentTimeMillis()

    fun active(c: Context): Boolean {
        resolveExcuseIfExpired(c)
        return !isInExcuse(c) && end(c) > System.currentTimeMillis()
    }

    fun hasSession(c: Context): Boolean {
        resolveExcuseIfExpired(c)
        return isInExcuse(c) || end(c) > System.currentTimeMillis()
    }

    fun allowOpen(c: Context) = p(c).getBoolean("open", false)
    fun allowExit(c: Context) = p(c).getBoolean("exit", true)

    @Synchronized
    fun stop(c: Context) {
        p(c).edit()
            .putLong("end", 0L)
            .putLong("excuse_end", 0L)
            .putLong("paused_remaining", 0L)
            .putInt("excuses_left", 0)
            .putLong("total_ms", 0L)
            .commit()
    }
}
