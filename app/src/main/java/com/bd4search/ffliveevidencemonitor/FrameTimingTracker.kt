package com.bd4search.ffliveevidencemonitor

/**
 * Measures frame intervals only for a View/Choreographer callback owned by this app.
 * It does not measure another app or a game.
 */
class FrameTimingTracker(private val maxSamples: Int = 600) {
    private val intervalsNs = ArrayDeque<Long>()
    private var previousFrameNs: Long? = null

    init { require(maxSamples > 1) }

    fun onFrame(frameTimeNs: Long) {
        val previous = previousFrameNs
        previousFrameNs = frameTimeNs
        if (previous == null) return
        val interval = frameTimeNs - previous
        if (interval <= 0L) return
        if (intervalsNs.size == maxSamples) intervalsNs.removeFirst()
        intervalsNs.addLast(interval)
    }

    fun summary(targetRefreshHz: Float): FrameTimingSummary? {
        if (intervalsNs.isEmpty() || targetRefreshHz <= 0f) return null
        val sorted = intervalsNs.sorted()
        val average = sorted.average()
        val p95Index = ((sorted.size - 1) * 0.95).toInt()
        val targetInterval = 1_000_000_000.0 / targetRefreshHz
        val slowFrames = sorted.count { it > targetInterval * 1.5 }
        return FrameTimingSummary(
            sampleCount = sorted.size,
            averageFrameMs = average / 1_000_000.0,
            p95FrameMs = sorted[p95Index] / 1_000_000.0,
            slowFrameCount = slowFrames,
            targetRefreshHz = targetRefreshHz
        )
    }

    fun reset() {
        intervalsNs.clear()
        previousFrameNs = null
    }
}

data class FrameTimingSummary(
    val sampleCount: Int,
    val averageFrameMs: Double,
    val p95FrameMs: Double,
    val slowFrameCount: Int,
    val targetRefreshHz: Float
)
