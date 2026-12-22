package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ActivitySummaryTest {
    @Test fun week() {
        val now = 1_800_000_000_000L; val d = 86_400_000L
        fun i(k: String, days: Long, n: Int = 0) = ActivitySummary.Item(k, now - days * d, n)
        val w = ActivitySummary.of(listOf(i("likes", 1, 4), i("likes", 2, 0), i("likes", 8, 9), i("comment", 3), i("follow", 6), i("record", 1), i("badge", 0)), now)
        assertEquals(ActivitySummary.Week(5, 1, 1), w)
        assertFalse(ActivitySummary.of(emptyList(), now).any)
    }
}
