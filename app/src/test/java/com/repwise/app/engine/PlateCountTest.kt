package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class PlateCountTest {
    @Test fun plates() {
        assertEquals(listOf(0, 1, 2, 3, 4), (0..4).map { PlateCount.on(it, 4) })
        assertEquals(listOf(0, 2, 3, 4), (0..3).map { PlateCount.on(it, 3) })
        assertEquals(listOf(0, 1, 2, 2, 3, 3, 4, 4), (0..7).map { PlateCount.on(it, 6) })
        assertEquals(4, PlateCount.on(1, 1)); assertEquals(4, PlateCount.on(2, 0)); assertEquals(0, PlateCount.on(-1, 3))
    }
}
