package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class FrameTimingTrackerTest {
    @Test fun summaryReportsIntervalsAndSlowFrames() {
        val tracker = FrameTimingTracker()
        tracker.onFrame(1_000_000_000L)
        tracker.onFrame(1_008_333_333L)
        tracker.onFrame(1_016_666_666L)
        tracker.onFrame(1_050_000_000L)
        val summary = tracker.summary(120f)!!
        assertEquals(3, summary.sampleCount)
        assertTrue(summary.averageFrameMs > 16.0)
        assertEquals(1, summary.slowFrameCount)
        assertEquals(120f, summary.targetRefreshHz)
    }

    @Test fun invalidAndNonIncreasingTimestampsAreIgnored() {
        val tracker = FrameTimingTracker()
        tracker.onFrame(100L)
        tracker.onFrame(100L)
        tracker.onFrame(90L)
        assertNull(tracker.summary(60f))
    }

    @Test fun resetClearsPreviousFrameAndSamples() {
        val tracker = FrameTimingTracker()
        tracker.onFrame(1_000L)
        tracker.onFrame(2_000L)
        tracker.reset()
        assertNull(tracker.summary(60f))
        tracker.onFrame(10_000L)
        assertNull(tracker.summary(60f))
    }

    @Test fun invalidTargetRefreshRateReturnsNoSummary() {
        val tracker = FrameTimingTracker()
        tracker.onFrame(1_000L)
        tracker.onFrame(2_000L)
        assertNull(tracker.summary(0f))
    }
}
