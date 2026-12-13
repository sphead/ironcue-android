package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostUnitsTest {
    @Test fun newPostsUseThePostersUnitForEveryone() = try {
        Units.lbs = false
        assertEquals("115 lb × 10", PostUnits.best("115 lb × 10", "lb"))
        assertEquals("10,399 lb", PostUnits.whole(4717.0, "lb"))
        Units.lbs = true
        assertEquals("52.5 kg × 10", PostUnits.best("52.5 kg × 10", "kg"))
        assertEquals("1,000 kg", PostUnits.whole(1000.0, "kg"))
    } finally { Units.lbs = false }

    @Test fun olderPostsFollowTheViewer() = try {
        Units.lbs = true
        assertEquals("115.1 lb × 10", PostUnits.best("52.2 kg × 10", null))
        assertEquals("12 reps", PostUnits.best("12 reps", null))
        assertEquals("45 s", PostUnits.best("45 s", null))
        assertEquals("2,205 lb", PostUnits.whole(1000.0, null))
        Units.lbs = false
        assertEquals("52.2 kg × 10", PostUnits.best("52.2 kg × 10", null))
        assertEquals("1,000 kg", PostUnits.whole(1000.0, "stone"))
    } finally { Units.lbs = false }

    @Test fun bestTextAndRestoreReadBothUnits() {
        assertEquals("115 lb × 10", PostUnits.bestText(52.163, 10, true))
        assertEquals("60 kg × 8", PostUnits.bestText(60.0, 8, false))
        val b = PostRestore.parseBest("115 lb × 10")!!
        assertTrue("got ${b.kg}", kotlin.math.abs(b.kg - 115 * Units.KG_PER_LB) < 0.001); assertEquals(10, b.reps)
        assertNull(PostRestore.parseBest("5000 lb × 10"))
        assertNull(PostRestore.parseBest("NaN lb × 10"))
    }
}
