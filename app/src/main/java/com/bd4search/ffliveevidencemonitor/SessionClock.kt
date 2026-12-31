package com.bd4search.ffliveevidencemonitor
class SessionClock {
    private var startedAtMs: Long? = null
    val isRunning: Boolean get() = startedAtMs != null
    fun start(nowMs: Long): Boolean {
        if (isRunning) return false
        startedAtMs = nowMs
        return true
    }
    fun stop(nowMs: Long): Long? {
        val start = startedAtMs ?: return null
        startedAtMs = null
        return (nowMs - start).coerceAtLeast(0L)
    }
    fun elapsed(nowMs: Long): Long? = startedAtMs?.let { (nowMs - it).coerceAtLeast(0L) }
}
