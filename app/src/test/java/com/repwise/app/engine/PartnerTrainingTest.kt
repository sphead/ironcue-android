package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PartnerTrainingTest {
    private val day = 86_400_000L
    private val t0 = 1_790_000_000_000L
    private fun s(id: Long, at: Long, kg: Double, reps: Int = 5) = ExerciseSession(id, at, listOf(SetLog(kg, reps, 2)))

    // ---- comeback

    @Test fun noComebackWithoutABreak() {
        val times = (0 until 10).map { t0 + it * 3 * day }
        assertNull(Comeback.status(times, times.last() + day))
    }

    @Test fun comebackRampsOverSessions() {
        val before = (0 until 6).map { t0 + it * 3 * day }
        val last = before.last()
        // 30 days off, first session back today
        var st = Comeback.status(before, last + 30 * day)!!
        assertEquals(30, st.breakDays); assertEquals(0, st.sessionsDone); assertEquals(3, st.sessionsTotal)
        assertEquals(0.85, st.factor, 1e-9)
        // after one session back
        st = Comeback.status(before + (last + 30 * day), last + 32 * day)!!
        assertEquals(1, st.sessionsDone); assertEquals(0.9, st.factor, 1e-9)
        // after three sessions back: done
        assertNull(Comeback.status(before + listOf(last + 30 * day, last + 32 * day, last + 34 * day), last + 36 * day))
    }

    @Test fun comebackNeedsTrainingBeforeTheBreak() {
        assertNull(Comeback.status(listOf(t0, t0 + day), t0 + 40 * day))
        assertNull(Comeback.status(listOf(t0, t0 + day, t0 + 20 * day), t0 + 22 * day)) // only 2 before the break
    }

    @Test fun longerBreaksStartLighter() {
        assertEquals(0.9 to 2, Comeback.plan(12))
        assertEquals(0.75 to 4, Comeback.plan(60))
        assertEquals(0.65 to 6, Comeback.plan(200))
        assertEquals(100.0, Comeback.referenceKg(listOf(s(1, t0, 90.0), s(1, t0 + day, 100.0), s(1, t0 + 50 * day, 70.0)), t0 + 2 * day)!!, 1e-9)
    }

    @Test fun planUsesComebackWeights() {
        val ex = ExerciseInfo(1, "Barbell Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5)
        val history = mapOf(1L to (0 until 6).map { s(1, t0 + it * 3 * day, 100.0) })
        val profile = CoachProfile(Goal.STRENGTH, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val plan = ProgressionEngine.generate(profile, listOf(ex), history, now = t0 + 15 * day + 60 * day)
        val w = plan.items.first().sets.first().weightKg!!
        assertTrue("comeback weight $w", w <= 75.0)          // 60 days off → 75% of 100
        assertTrue(plan.notes.any { "comeback" in it.lowercase() })
    }

    // ---- fair fight

    @Test fun fairScoreIsYourOwnImprovement() {
        val start = t0 + 100 * day
        val history = mapOf(
            1L to listOf(s(1, start - 30 * day, 100.0), s(1, start + 5 * day, 110.0)),   // +10%
            2L to listOf(s(2, start - 10 * day, 40.0), s(2, start + 6 * day, 40.0)),     // 0%
            3L to listOf(s(3, start + 7 * day, 20.0)),                                   // new lift: not counted
            4L to listOf(s(4, start - 200 * day, 50.0), s(4, start + 8 * day, 60.0)),    // baseline too old: not counted
        )
        val sc = FairFight.score(history, start, start + 30 * day)
        assertEquals(5.0, sc.pct!!, 1e-9)
        assertEquals(2, sc.lifts)
        assertEquals(4, sc.sessions)
        assertNull(FairFight.score(emptyMap(), start, start + day).pct)
    }

    @Test fun oneFlukeIsCapped() {
        val start = t0 + 100 * day
        val h = mapOf(1L to listOf(s(1, start - day, 20.0), s(1, start + day, 100.0)))
        assertEquals(50.0, FairFight.score(h, start, start + 30 * day).pct!!, 1e-9)
    }

    @Test fun verdicts() {
        assertEquals(FairFight.Verdict.PARTNER, FairFight.verdict(FairScore(4.8, 5, 12), FairScore(6.2, 4, 10)))
        assertEquals(FairFight.Verdict.ME, FairFight.verdict(FairScore(3.0, 5, 12), FairScore(2.9, 4, 10)))   // tie on % → more sessions
        assertEquals(FairFight.Verdict.TIE, FairFight.verdict(FairScore(3.0, 5, 10), FairScore(3.1, 4, 10)))
        assertEquals(FairFight.Verdict.NOT_YET, FairFight.verdict(FairScore(null, 0, 1), FairScore(3.0, 4, 10)))
    }

    // ---- synced schedule

    private val anchor = LocalDate.of(2026, 11, 23) // Monday
    private val mwf = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)

    @Test fun rotationAdvancesOnSharedTrainingDays() {
        val days = (0 until 14).map { SyncedSchedule.dayFor(SyncSplit.PUSH_PULL_LEGS, mwf, anchor, anchor.plusDays(it.toLong())) }
        assertEquals(DayType.PUSH, days[0].day)      // Mon
        assertEquals(DayType.PULL, days[1].day)      // Tue (off): next training day's type
        assertEquals(DayType.PULL, days[2].day)      // Wed
        assertEquals(DayType.LEGS, days[4].day)      // Fri
        assertEquals(DayType.PUSH, days[7].day)      // next Mon
        assertTrue(days[0].trainingDay && !days[1].trainingDay)
        // Far in the future matches stepping day by day
        val far = anchor.plusDays(400)
        var count = 0; var d = anchor
        while (d.isBefore(far)) { if (d.dayOfWeek in mwf) count++; d = d.plusDays(1) }
        assertEquals(SyncSplit.PUSH_PULL_LEGS.days[count % 3], SyncedSchedule.dayFor(SyncSplit.PUSH_PULL_LEGS, mwf, anchor, far).day)
    }

    @Test fun upcomingAndSuggestions() {
        val up = SyncedSchedule.upcoming(SyncSplit.UPPER_LOWER, mwf, anchor, anchor.plusDays(1), 3)
        assertEquals(listOf(DayType.LOWER, DayType.UPPER, DayType.LOWER), up.map { it.day })
        assertEquals(listOf(25, 27, 30), up.map { it.date.dayOfMonth })
        assertEquals(SyncSplit.FULL_BODY, SyncSplit.suggested(3, 5))
        assertEquals(SyncSplit.UPPER_LOWER, SyncSplit.suggested(4, 6))
        assertEquals(SyncSplit.PUSH_PULL_LEGS, SyncSplit.suggested(5, 6))
        assertEquals(anchor, SyncedSchedule.mondayOf(LocalDate.of(2026, 11, 29)))
        assertEquals(SyncSplit.UPPER_LOWER, SyncSplit.parse("UPPER_LOWER"))
        assertNull(SyncSplit.parse("x"))
    }

    @Test fun planHonoursForcedDay() {
        val exercises = listOf(
            ExerciseInfo(1, "Barbell Bench Press", Muscle.CHEST, EquipType.BARBELL, true, 2.5),
            ExerciseInfo(2, "Barbell Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5),
            ExerciseInfo(3, "Romanian Deadlift", Muscle.HAMSTRINGS, EquipType.BARBELL, true, 2.5),
            ExerciseInfo(4, "Barbell Row", Muscle.BACK, EquipType.BARBELL, true, 2.5),
        )
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.BEGINNER, 3, Equipment.FULL_GYM)
        val plan = ProgressionEngine.generate(profile, exercises, emptyMap(), options = SessionOptions(forcedDay = DayType.LEGS, syncedWith = "Priya"))
        assertEquals(DayType.LEGS, plan.day)
        assertTrue(plan.items.none { it.exercise.muscle == Muscle.CHEST || it.exercise.muscle == Muscle.BACK })
        assertTrue(plan.notes.any { it.contains("Priya") })
    }
}
