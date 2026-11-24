package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Same checks as iOS BodyLogTests. */
class BodyLogTest {
    private val day = 86_400_000L

    @Test fun formatsInTheUsersUnits() {
        assertEquals("80 kg", BodyLog.format(BodyMetric.WEIGHT, 80.0, lbs = false))
        assertEquals("176.4 lb", BodyLog.format(BodyMetric.WEIGHT, 80.0, lbs = true))
        assertEquals("32 in", BodyLog.format(BodyMetric.WAIST, 81.28, lbs = true))
        assertEquals("18.5%", BodyLog.format(BodyMetric.BODY_FAT, 18.5, lbs = true))
        assertEquals(81.28, BodyMetric.WAIST.fromDisplay(32.0, lbs = true), 1e-9)
    }

    @Test fun changeOverThirtyDays() {
        val now = 100 * day
        val e = listOf(
            BodyEntry(1, BodyMetric.WEIGHT, 82.0, now - 31 * day), BodyEntry(2, BodyMetric.WEIGHT, 81.0, now - 10 * day),
            BodyEntry(3, BodyMetric.WEIGHT, 80.0, now), BodyEntry(4, BodyMetric.WAIST, 90.0, now),
        )
        assertEquals(-2.0, BodyLog.change(e, BodyMetric.WEIGHT, 30, now)!!, 1e-9)
        assertNull(BodyLog.change(e, BodyMetric.WAIST, 30, now))
        assertEquals(80.0, BodyLog.latest(e, BodyMetric.WEIGHT)!!.value, 0.0)
    }
}
