package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class BodyMapsTest {
    private val H = 3_600_000L
    private val DAY = 86_400_000L
    private fun set(ex: Long, at: Long) = LoggedSet(ex, 1, 50.0, 8, null, at)
    private val muscleOf = mapOf(1L to Muscle.CHEST, 2L to Muscle.BACK, 3L to Muscle.QUADS, 4L to Muscle.HAMSTRINGS, 5L to Muscle.BICEPS,
        6L to Muscle.TRICEPS, 7L to Muscle.SHOULDERS, 8L to Muscle.GLUTES, 9L to Muscle.CALVES, 10L to Muscle.CORE)
    private fun ex(id: Long, name: String, m: Muscle, compound: Boolean = true, p: Pattern = Pattern.HORIZONTAL_PUSH) =
        ExerciseInfo(id, name, m, EquipType.BARBELL, compound, 2.5, pattern = p)

    @Test fun whatAnExerciseWorks() {
        val (main, helps) = BodyMaps.works(ex(1, "Bench", Muscle.CHEST))
        assertEquals(listOf("chest"), main); assertEquals(listOf("shoulders", "armsback"), helps)
        val (m2, h2) = BodyMaps.works(ex(2, "Row", Muscle.BACK, p = Pattern.HORIZONTAL_PULL))
        assertEquals(listOf("back", "upperback"), m2); assertEquals(listOf("arms", "shoulders"), h2)
    }

    @Test fun exercisesForAGroupPutYourFavouritesFirst() {
        val all = listOf(ex(1, "B Row", Muscle.BACK), ex(2, "A Face Pull", Muscle.BACK, false), ex(3, "C Pulldown", Muscle.BACK), ex(4, "Bench", Muscle.CHEST))
        assertEquals(listOf(2L, 1L, 3L), BodyMaps.exercisesFor("upperback", all, mapOf(2L to 5)).map { it.id })
        assertEquals(listOf(1L, 3L), BodyMaps.exercisesFor("upperback", all, emptyMap(), 2).map { it.id })
        assertTrue(BodyMaps.exercisesFor("nothing", all, emptyMap()).isEmpty())
    }

    @Test fun recoveryStates() {
        val now = 100 * DAY
        val sets = List(9) { set(1, now - 10 * H) } + List(3) { set(3, now - 20 * H) } + List(3) { set(2, now - 30 * H) }
        val r = BodyMaps.recovery(sets, muscleOf, now)
        assertEquals(BodyMaps.Recovery.RESTING, r["chest"]); assertEquals(BodyMaps.Recovery.ALMOST, r["legs"])
        assertEquals(BodyMaps.Recovery.READY, r["back"]); assertEquals(BodyMaps.Recovery.READY, r["calves"])
        assertEquals(38, BodyMaps.hoursToReady("chest", sets, muscleOf, now))
        assertEquals(0, BodyMaps.hoursToReady("back", sets, muscleOf, now))
        assertEquals(listOf("back", "shoulders", "glutes", "legsback"), BodyMaps.bestToday(r))
        assertEquals(BodyMaps.Recovery.ALMOST, BodyMaps.recovery(List(40) { set(1, now - 70 * H) }, muscleOf, now)["chest"])
        assertEquals(BodyMaps.Recovery.READY, BodyMaps.recovery(listOf(set(1, now + H)), muscleOf, now)["chest"])
    }

    @Test fun heatAndFullBodyWeeks() {
        val per = BodyMaps.setsPerGroup(listOf(set(2, 10), set(2, 20), set(1, 30), set(1, 999)), muscleOf, 0, 100)
        assertEquals(mapOf("back" to 2, "upperback" to 2, "chest" to 1), per)
        assertEquals(mapOf("back" to 0.5, "upperback" to 0.5, "chest" to 0.25), BodyMaps.heat(per, 4))
        val utc = ZoneId.of("UTC")
        val monday = BodyMaps.weekStart(30 * DAY, utc)
        val full = (1L..10L).map { set(it, monday + DAY) }
        assertEquals(11, BodyMaps.groupsHit(BodyMaps.setsPerGroup(full, muscleOf, 0, Long.MAX_VALUE)).size)
        assertEquals(1, BodyMaps.fullBodyWeeks(full, muscleOf, monday + 20 * DAY, utc))
        assertEquals(0, BodyMaps.fullBodyWeeks(full.filter { it.exerciseId != 9L }, muscleOf, monday + 20 * DAY, utc))
        val split = full.mapIndexed { i, s -> if (i < 5) s.copy(startedAt = s.startedAt + 7 * DAY) else s }
        assertEquals(0, BodyMaps.fullBodyWeeks(split, muscleOf, monday + 20 * DAY, utc))
        assertEquals(0, BodyMaps.fullBodyWeeks(emptyList(), muscleOf, 0))
    }

    @Test fun balance() {
        assertNull(BodyMaps.balance(emptyMap()).headline)
        val b = BodyMaps.balance(mapOf(Muscle.CHEST to 14, Muscle.BACK to 4, Muscle.QUADS to 10, Muscle.HAMSTRINGS to 6, Muscle.TRICEPS to 4))
        assertEquals("Back is behind", b.headline); assertEquals(Muscle.BACK, b.fix); assertEquals(listOf("back", "upperback"), b.behind)
        assertEquals(1.0, b.push + b.pull + b.legs, 1e-9)
        assertEquals(Muscle.HAMSTRINGS, BodyMaps.balance(mapOf(Muscle.QUADS to 10, Muscle.HAMSTRINGS to 2)).fix)
        assertEquals(Muscle.QUADS, BodyMaps.balance(mapOf(Muscle.CHEST to 6, Muscle.BACK to 6, Muscle.BICEPS to 2)).fix)
        val even = BodyMaps.balance(mapOf(Muscle.CHEST to 8, Muscle.BACK to 8, Muscle.QUADS to 8, Muscle.HAMSTRINGS to 6))
        assertNull(even.headline); assertTrue(even.behind.isEmpty())
    }

    private fun close(a: BodyMaps.RGB, b: BodyMaps.RGB) { assertEquals(a.r, b.r, 1e-9); assertEquals(a.g, b.g, 1e-9); assertEquals(a.b, b.b, 1e-9) }

    @Test fun palette() {
        val accent = BodyMaps.RGB(1.0, 0.0, 0.0)
        val p = BodyMaps.palette(mapOf("chest" to 1.0), mapOf("back" to BodyMaps.ready), accent, highlight = "core")
        val chest = BodyMaps.slots.indexOf("chest"); val back = BodyMaps.slots.indexOf("back"); val core = BodyMaps.slots.indexOf("core")
        assertEquals(4, p.size); assertEquals(16, p[0].size)
        assertEquals(BodyMaps.graphite, p[2][BodyMaps.slots.indexOf("legs")]); close(p[0][chest], p[2][chest])
        close(accent.times(0.92), p[0][chest]); assertEquals(BodyMaps.clay, p[0][1])
        close(BodyMaps.muscleRest.mix(BodyMaps.ready, 0.85), p[0][back])
        assertEquals(BodyMaps.muscleRest.mix(BodyMaps.RGB.WHITE, 0.45), p[0][core])
        assertEquals(BodyMaps.muscleRest, BodyMaps.palette(mapOf("chest" to 1.0), accent = accent, shown = emptySet())[0][chest])
        assertEquals(0xFFFF0000.toInt(), accent.argb())
    }

    @Test fun focusCard() {
        val h = 3_600_000L; val now = 100 * 86_400_000L
        assertEquals(BodyMaps.Focus(100, null, null, 0.0, 0), BodyMaps.focus("chest", emptyList(), muscleOf, now))
        val f = BodyMaps.focus("chest", listOf(set(1, now - 12 * h), LoggedSet(1, 1, 80.0, 5, null, now - 12 * h)), muscleOf, now)
        assertEquals(50, f.recovered); assertEquals(0, f.daysAgo); assertEquals(1L, f.topId); assertEquals(80.0, f.topKg, 1e-9); assertEquals(5, f.topReps)
        assertEquals(100, BodyMaps.focus("chest", listOf(set(1, now - 30 * h)), muscleOf, now).recovered)
    }

    @Test fun upNextQueue() {
        var q = emptyList<Long>()
        q = UpNext.add(q, 1)!!
        assertNull(UpNext.add(q, 1))
        for (i in 2L..6L) q = UpNext.add(q, i)!!
        assertNull(UpNext.add(q, 7))
        assertEquals(listOf(2L, 3L, 4L, 5L, 6L), UpNext.toAdd(q, setOf(1L)))
    }
}
