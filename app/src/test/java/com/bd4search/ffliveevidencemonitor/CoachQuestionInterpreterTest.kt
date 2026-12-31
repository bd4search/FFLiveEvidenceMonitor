package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Test

class CoachQuestionInterpreterTest {
    @Test fun classifiesBanglaAndBanglishOvershootReports() {
        assertEquals(CoachObservation.AIM_OVERSHOOTS_REPORTED, CoachQuestionInterpreter.classify("drag দিলে মাথার উপর চলে যায়"))
        assertEquals(CoachObservation.AIM_OVERSHOOTS_REPORTED, CoachQuestionInterpreter.classify("aim goes above target"))
    }

    @Test fun classifiesLowAimReports() {
        assertEquals(CoachObservation.AIM_STAYS_LOW_REPORTED, CoachQuestionInterpreter.classify("aim বুকে থাকে"))
        assertEquals(CoachObservation.AIM_STAYS_LOW_REPORTED, CoachQuestionInterpreter.classify("niche atke jay"))
    }

    @Test fun classifiesPerformanceReports() {
        assertEquals(CoachObservation.PERFORMANCE_FEELS_UNSTABLE, CoachQuestionInterpreter.classify("game এ lag হচ্ছে"))
        assertEquals(CoachObservation.PERFORMANCE_FEELS_UNSTABLE, CoachQuestionInterpreter.classify("frame drop"))
    }

    @Test fun unknownAndBlankQuestionsDoNotGetInventedCategories() {
        assertEquals(CoachObservation.NO_SPECIFIC_ISSUE, CoachQuestionInterpreter.classify(""))
        assertEquals(CoachObservation.NO_SPECIFIC_ISSUE, CoachQuestionInterpreter.classify("আমার সেটিংস কেমন?"))
    }
}
