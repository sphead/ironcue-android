package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProReminderTest {
    private val d = ProReminder.DAY
    private val now = 1_800_000_000_000L
    private fun plan(inDays: Long, free: Boolean = false, yearly: Boolean = true, renew: Boolean = true) =
        ProReminder.Plan(now + inDays * d, renew, yearly, free)

    @Test fun freeDays() {
        assertFalse(ProReminder.due(plan(6, free = true), now))
        assertTrue(ProReminder.due(plan(5, free = true), now))
        assertTrue(ProReminder.due(plan(1, free = true, yearly = false), now))
        assertFalse("already over", ProReminder.due(plan(0, free = true), now))
        assertEquals(now + 4 * d, ProReminder.notifyAt(plan(7, free = true), now))
        assertNull(ProReminder.notifyAt(plan(2, free = true), now))
    }

    @Test fun yearlyRenewal() {
        assertFalse(ProReminder.due(plan(91), now))
        assertTrue(ProReminder.due(plan(90), now))
        assertTrue(ProReminder.due(plan(60), now))
        assertFalse(ProReminder.due(plan(59), now))
        assertEquals(now + 290 * d, ProReminder.notifyAt(plan(365), now))
    }

    @Test fun silentWhenCancelledOrMonthly() {
        assertFalse(ProReminder.due(plan(3, free = true, renew = false), now))
        assertFalse(ProReminder.due(plan(3, yearly = false), now))
        assertNull(ProReminder.notifyAt(plan(20, yearly = false), now))
        assertFalse(ProReminder.due(null, now))
    }

    @Test fun periodEnds() {
        val jan31 = java.time.Instant.parse("2027-01-31T10:00:00Z").toEpochMilli()
        fun at(s: String) = java.time.Instant.parse(s).toEpochMilli()
        assertEquals(at("2027-02-07T10:00:00Z"), ProReminder.periodEnd(jan31, 7, false, at("2027-02-01T00:00:00Z")))
        assertEquals("trial over: first paid month", at("2027-03-07T10:00:00Z"), ProReminder.periodEnd(jan31, 7, false, at("2027-02-08T00:00:00Z")))
        assertEquals(at("2027-02-28T10:00:00Z"), ProReminder.periodEnd(jan31, null, false, at("2027-02-01T00:00:00Z")))
        assertEquals(at("2029-01-31T10:00:00Z"), ProReminder.periodEnd(jan31, null, true, at("2028-06-01T00:00:00Z")))
    }

    @Test fun coachAnswersEveryPresetQuestion() {
        for (q in CoachQA.starters) assertTrue(q, CoachQA.answer(q, emptyList(), emptyMap(), null, now).text.isNotBlank())
        assertTrue(CoachQA.answer(CoachQA.PAIN, emptyList(), emptyMap(), null, now).text.contains("health professional"))
    }
}
