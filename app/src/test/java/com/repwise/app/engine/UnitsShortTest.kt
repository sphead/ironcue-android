package com.repwise.app.engine

import org.junit.Assert.assertTrue
import org.junit.Test

class UnitsShortTest {
    @Test fun shortTotals() {
        val was = Units.lbs
        try {
            Units.lbs = false
            assertTrue(Units.short(0.0) == "0")
            assertTrue(Units.short(840.4) == "840")
            assertTrue(Units.short(8_449.0) == "8.4k")
            assertTrue(Units.short(8_000.0) == "8k")
            assertTrue(Units.short(12_900.0) == "12k")
            assertTrue(Units.short(1_250_000.0) == "1.2M")
            Units.lbs = true
            assertTrue(Units.short(1000.0) == "2.2k")
        } finally { Units.lbs = was }
    }
}
