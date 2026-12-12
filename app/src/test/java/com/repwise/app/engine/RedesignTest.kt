package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class RedesignTest {
    private val zone = ZoneId.of("America/Toronto")
    private fun at(y: Int, m: Int, d: Int, h: Int = 10) = LocalDate.of(y, m, d).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun weekStripMarksTrainedDaysAndToday() {
        // Thursday 3 Dec 2026; trained Monday and Wednesday, and last week (ignored).
        val strip = WeekStrip.compute(listOf(at(2026, 11, 30), at(2026, 12, 2), at(2026, 11, 26)), at(2026, 12, 3, 9), zone, Locale.ENGLISH)
        assertEquals(7, strip.size)
        assertEquals(LocalDate.of(2026, 11, 30), strip[0].date)
        assertEquals(listOf(StripState.DONE, StripState.PAST, StripState.DONE, StripState.TODAY, StripState.FUTURE, StripState.FUTURE, StripState.FUTURE), strip.map { it.state })
        assertEquals("M", strip[0].letter)
        val trainedToday = WeekStrip.compute(listOf(at(2026, 12, 3, 7)), at(2026, 12, 3, 9), zone, Locale.ENGLISH)
        assertEquals(StripState.TODAY_DONE, trainedToday[3].state)
        // Sunday: the week still starts on Monday.
        val sunday = WeekStrip.compute(emptyList(), at(2026, 12, 6, 20), zone, Locale.ENGLISH)
        assertEquals(LocalDate.of(2026, 11, 30), sunday[0].date)
        assertEquals(StripState.TODAY, sunday[6].state)
    }

    @Test fun recordHistoryMatchesDetectWorkoutByWorkout() {
        val rnd = java.util.Random(7)
        val rows = mutableListOf<LoggedSet>()
        var t = at(2026, 1, 1)
        for (w in 1..40L) {
            t += 2 * 86_400_000L
            for (ex in 1..5L) {
                if (rnd.nextInt(3) == 0) continue
                repeat(1 + rnd.nextInt(3)) {
                    val weight = if (ex == 4L || ex == 5L) 0.0 else (40 + rnd.nextInt(30)).toDouble()
                    rows += LoggedSet(ex, w, weight, 3 + rnd.nextInt(10), rnd.nextInt(4), t)
                }
            }
        }
        val names = (1..5L).associateWith { "E$it" }
        val timed = setOf(5L)
        val expected = mutableListOf<Pair<Long, PersonalRecord>>()
        rows.groupBy { it.workoutId }.toSortedMap().forEach { (wid, sets) ->
            val before = rows.filter { it.workoutId < wid }
            Records.detect(sets, before, names, timed).forEach { expected += wid to it }
        }
        val got = RecordHistory.compute(rows, names, timed)
        assertEquals(expected.size, got.size)
        val norm = { r: PersonalRecord -> "${r.exerciseId}|${r.kind}|${"%.3f".format(r.value)}|${"%.3f".format(r.previous)}" }
        assertEquals(expected.map { "${it.first}|${norm(it.second)}" }.sorted(), got.map { "${it.workoutId}|${norm(it.record)}" }.sorted())
        assertTrue(got.zipWithNext().all { (a, b) -> a.at >= b.at })
    }

    @Test fun bodyMapCoversEveryProgramAndGoal() {
        ProgramCatalog.all.forEach { p ->
            val lv = BodyMap.levels(p.id)
            assertEquals(BodyArea.entries.size, lv.size)
            assertTrue(p.id, lv.values.any { it > 0 })
        }
        val inGoals = BodyMap.goals.flatMap { it.programIds }.toSet()
        ProgramCatalog.all.forEach { assertTrue("${it.id} has a goal", it.id in inGoals) }
        BodyMap.goals.flatMap { it.programIds }.forEach { assertTrue(it, ProgramCatalog.byId(it) != null) }
        assertTrue(BodyMap.backFirst(BodyMap.levels("glute_focus")))
        assertTrue(!BodyMap.backFirst(BodyMap.levels("arms_shoulders")))
        assertEquals(null, BodyMap.mainText(BodyMap.levels("first_steps")))
        assertEquals("Glutes, Back of legs", BodyMap.mainText(BodyMap.levels("glute_focus")))
    }

    @Test fun everyProgramHasBodyPictures() {
        val used = mutableSetOf<String>()
        ProgramCatalog.all.forEach { p ->
            val v = BodyPictures.of(p.id)
            assertTrue("${p.id} front", v.front in BodyPictures.all)
            assertTrue("${p.id} back", v.back in BodyPictures.all)
            assertTrue("${p.id} front is a front view", !v.front.endsWith("_back") && v.front != "body_allback")
            assertTrue("${p.id} back is a back view", v.back.endsWith("_back") || v.back == "body_allback")
            used += v.front; used += v.back
        }
        assertTrue("every picture is used", BodyPictures.all.toSet() == used)
        assertEquals(BodyPictures.all.size, BodyPictures.all.toSet().size)
        assertEquals("body_glute_back", BodyPictures.of("glute_focus").side(back = true))
        assertEquals("body_ppl_front", BodyPictures.of("upper_lower_12").front)
    }

    @Test fun everyProgramShowsOnceOnTheProgramsScreen() {
        val now = at(2026, 12, 12)
        val shown = ProgramShelf.sections(ProgramFilter.ALL, now).flatMap { (_, l) -> l.map { it.id } }
        assertEquals(shown.size, shown.toSet().size)
        assertEquals(ProgramCatalog.all.map { it.id }.toSet(), shown.toSet())
        assertEquals(ProgramCatalog.all.size, ProgramShelf.total())
        // Filters
        assertTrue("free", ProgramShelf.sections(ProgramFilter.FREE, now).all { (_, l) -> l.all { it.free } })
        assertTrue("home", ProgramShelf.sections(ProgramFilter.HOME, now).flatMap { it.second }.none { it.needs == com.repwise.app.model.Equipment.FULL_GYM })
        assertTrue("short", ProgramShelf.sections(ProgramFilter.SHORT, now).flatMap { it.second }.all { p -> p.dayOptions.any { it <= 3 } })
        assertEquals(10, ProgramShelf.sections(ProgramFilter.NEW, now).sumOf { it.second.size })
        // "New" stops after March 2027.
        assertTrue("new label ends", ProgramShelf.sections(ProgramFilter.NEW, at(2027, 3, 2)).isEmpty())
        assertTrue("new ids exist", ProgramShelf.NEW_IDS.all { ProgramCatalog.byId(it) != null })
        // New programs get their own pictures; full-body ones share the push-pull-legs pair.
        assertEquals("body_runner_back", BodyPictures.of("runner_strength").back)
        assertEquals("body_ppl_front", BodyPictures.of("five_day_split").front)
        assertEquals("3 or 6 days", ProgramShelf.daysText(ProgramCatalog.byId("push_pull_legs")!!))
    }
}
