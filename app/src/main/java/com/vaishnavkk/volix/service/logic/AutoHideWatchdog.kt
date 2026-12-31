package com.vaishnavkk.volix.service.logic

/**
 * Pure monotonic deadline tracker ensuring the floating volume pill always auto-hides
 * after its configured delay — even if orientation changes, window layout updates, or
 * interrupted animations occur mid-countdown.
 */
class AutoHideWatchdog(
    private val minTimeoutMs: Long = MIN_TIMEOUT_MS
) {
    var deadlineMs: Long? = null
        private set

    fun arm(nowMs: Long, timeoutMs: Long) {
        deadlineMs = nowMs + timeoutMs.coerceAtLeast(minTimeoutMs)
    }

    /**
     * Ensures an active hide deadline exists if [isVisible] && ![isDragging] without
     * unnecessarily pushing back an already-running countdown (e.g., on screen rotation).
     */
    fun ensureArmed(nowMs: Long, timeoutMs: Long, isVisible: Boolean, isDragging: Boolean) {
        if (!isVisible || isDragging) return
        if (deadlineMs == null) {
            arm(nowMs, timeoutMs)
        }
    }

    fun disarm() {
        deadlineMs = null
    }

    fun remainingMs(nowMs: Long): Long? {
        val target = deadlineMs ?: return null
        return (target - nowMs).coerceAtLeast(0L)
    }

    fun shouldHide(nowMs: Long, isVisible: Boolean, isDragging: Boolean): Boolean {
        val target = deadlineMs ?: return false
        return isVisible && !isDragging && nowMs >= target
    }

    companion object {
        const val MIN_TIMEOUT_MS = 300L
        const val POLL_INTERVAL_MS = 120L
    }
}
