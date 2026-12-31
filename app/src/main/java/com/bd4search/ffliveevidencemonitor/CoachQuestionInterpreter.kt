package com.bd4search.ffliveevidencemonitor

/**
 * Conservative offline intent mapping for the assistant chat.
 * It classifies only explicit user-reported symptoms; it does not inspect gameplay.
 */
object CoachQuestionInterpreter {
    fun classify(question: String): CoachObservation {
        val text = question.trim().lowercase()
        if (text.isBlank()) return CoachObservation.NO_SPECIFIC_ISSUE
        val overshoots = listOf(
            "overshoot", "goes above", "go above", "above target", "too high",
            "মাথার উপর", "মাথার ওপর", "উপরে চলে", "বেশি উপরে", "ওভার", "over aim",
            "head er upor", "mathar upor", "beshi upore", "upore chole"
        )
        val staysLow = listOf(
            "stays low", "too low", "below target", "under target",
            "বুকে থাকে", "নিচে থাকে", "নিচে আটকে", "নিচে চলে", "chest e", "niche thake",
            "niche atke", "buk e thake"
        )
        val unstable = listOf(
            "lag", "stutter", "frame drop", "unstable performance", "overheat", "heating",
            "ল্যাগ", "ফ্রেম ড্রপ", "গরম", "হিট", "আটকে যায়", "কাঁপে"
        )
        return when {
            overshoots.any(text::contains) -> CoachObservation.AIM_OVERSHOOTS_REPORTED
            staysLow.any(text::contains) -> CoachObservation.AIM_STAYS_LOW_REPORTED
            unstable.any(text::contains) -> CoachObservation.PERFORMANCE_FEELS_UNSTABLE
            else -> CoachObservation.NO_SPECIFIC_ISSUE
        }
    }
}
