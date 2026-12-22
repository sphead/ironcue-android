package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class MonthlyBarTest {
    private fun at(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    @Test fun heaviestPerMonth() {
        val r = MonthlyBar.of(listOf(at(2026, 8, 1) to 30.0, at(2026, 9, 2) to 40.0, at(2026, 9, 9) to 45.0, at(2026, 11, 3) to 50.0, at(2026, 12, 1) to 0.0, at(2026, 12, 2) to 60.0), ZoneOffset.UTC)
        assertEquals(listOf(45.0, 50.0, 60.0), r.map { it.kg })
        assertEquals(15.0, MonthlyBar.gain(r)!!, 1e-9)
        assertNull(MonthlyBar.gain(r.take(1)))
        assertNull(MonthlyBar.gain(r.reversed()))
    }
}
