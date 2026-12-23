package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import kotlin.math.max

// ============================================================================
// Badges: earned from what you've logged; nothing extra is stored.
// Same rules as iOS Achievements.swift.
// ============================================================================

enum class BadgeKind { WORKOUTS, STREAK, VOLUME, RECORDS, PLATE_CLUB, EXPLORER, LEG_DAYS, CHIN_UP, COMEBACK, YEAR, WARMED_UP, BALANCED, EASY_WEEK, GYM_PARTNER, CREW_GOAL, GOOD_SPORT, FINISHER }

/** One badge. [threshold] is workouts, streak weeks, kg lifted, PR count, or plates per side. */
data class BadgeDef(val kind: BadgeKind, val threshold: Long, val tier: Int) {
    val id: String get() = "${kind.name.lowercase()}-$threshold"

    /** Big text inside the hex medal. */
    fun medal(lbs: Boolean = Units.lbs): String = when (kind) {
        BadgeKind.WORKOUTS, BadgeKind.RECORDS -> "$threshold"
        BadgeKind.STREAK -> tr("{0} wk", threshold)
        BadgeKind.VOLUME -> if (lbs) "${Math.round(threshold * Units.LB_PER_KG / 1000.0)}k" else "${threshold / 1000}t"
        BadgeKind.PLATE_CLUB, BadgeKind.EXPLORER, BadgeKind.LEG_DAYS, BadgeKind.CHIN_UP, BadgeKind.WARMED_UP, BadgeKind.EASY_WEEK, BadgeKind.GYM_PARTNER, BadgeKind.GOOD_SPORT, BadgeKind.FINISHER -> "$threshold"
        BadgeKind.BALANCED -> tr("{0} d", 30)
        BadgeKind.CREW_GOAL -> tr("{0} wk", threshold)
        BadgeKind.COMEBACK -> tr("{0} wk", threshold / 7)
        BadgeKind.YEAR -> tr("1 yr")
    }

    fun title(lbs: Boolean = Units.lbs): String = when (kind) {
        BadgeKind.WORKOUTS -> if (threshold == 1L) tr("First workout") else tr("{0} workouts", threshold)
        BadgeKind.STREAK -> tr("{0}-week streak", threshold)
        BadgeKind.VOLUME -> if (lbs) tr("{0} lb lifted", "%,d".format(Math.round(threshold * Units.LB_PER_KG / 1000.0) * 1000))
            else tr("{0} tonnes lifted", threshold / 1000)
        BadgeKind.RECORDS -> if (threshold == 1L) tr("First personal record") else tr("{0} personal records", threshold)
        BadgeKind.PLATE_CLUB -> tr("{0}-plate club", threshold)
        BadgeKind.EXPLORER -> tr("Explorer")
        BadgeKind.LEG_DAYS -> tr("Leg day")
        BadgeKind.CHIN_UP -> tr("First chin-up")
        BadgeKind.COMEBACK -> tr("Comeback")
        BadgeKind.YEAR -> tr("One year")
        BadgeKind.WARMED_UP -> tr("Warmed up")
        BadgeKind.BALANCED -> tr("Balanced")
        BadgeKind.EASY_WEEK -> tr("Easy week")
        BadgeKind.GYM_PARTNER -> tr("Gym partner")
        BadgeKind.CREW_GOAL -> tr("Crew goal")
        BadgeKind.GOOD_SPORT -> tr("Good sport")
        BadgeKind.FINISHER -> tr("Finisher")
    }

    fun description(lbs: Boolean = Units.lbs): String = when (kind) {
        BadgeKind.WORKOUTS -> if (threshold == 1L) tr("You logged your first workout.") else tr("You've finished {0} workouts.", threshold)
        BadgeKind.STREAK -> tr("You hit your weekly goal {0} weeks in a row.", threshold)
        BadgeKind.VOLUME -> if (lbs) tr("Every set you've logged adds up to {0} lb.", "%,d".format(Math.round(threshold * Units.LB_PER_KG / 1000.0) * 1000))
            else tr("Every set you've logged adds up to {0} tonnes.", threshold / 1000)
        BadgeKind.RECORDS -> if (threshold == 1L) tr("You beat one of your own bests.") else tr("You've beaten your own bests {0} times.", threshold)
        BadgeKind.PLATE_CLUB -> tr("You lifted {0} on a barbell: {1} big plates on each side.", Units.w(Achievements.plateClubKg(threshold.toInt(), lbs)), threshold)
        BadgeKind.EXPLORER -> tr("You've logged {0} different exercises.", threshold)
        BadgeKind.LEG_DAYS -> tr("You've finished {0} leg workouts.", threshold)
        BadgeKind.CHIN_UP -> tr("You logged your first chin-up.")
        BadgeKind.COMEBACK -> tr("You came back after {0} weeks off.", threshold / 7)
        BadgeKind.YEAR -> tr("You've trained with Ironcue for a year.")
        BadgeKind.WARMED_UP -> tr("You did your warm-up sets in {0} workouts.", threshold)
        BadgeKind.BALANCED -> tr("No muscle group fell behind for 30 days.")
        BadgeKind.EASY_WEEK -> tr("You finished a lighter week. Recovery is part of the plan.")
        BadgeKind.GYM_PARTNER -> tr("You trained live with someone {0} times.", threshold)
        BadgeKind.CREW_GOAL -> tr("Your crew hit its weekly goal {0} weeks in a row.", threshold)
        BadgeKind.GOOD_SPORT -> tr("You finished {0} duels, win or lose.", threshold)
        BadgeKind.FINISHER -> tr("You finished a whole program.")
    }
}

data class EarnedBadge(val def: BadgeDef, val earnedAt: Long)

/** Where you stand on a badge you haven't earned yet ([current] and [target] in the badge's own unit). */
data class BadgeProgress(val def: BadgeDef, val current: Double, val target: Double) {
    val fraction: Float get() = if (target <= 0) 0f else (current / target).toFloat().coerceIn(0f, 1f)
}

data class Trophies(val earned: List<EarnedBadge>, val next: List<BadgeProgress>)

object Achievements {
    private const val DAY_MS = 86_400_000L
    private val CHIN_UPS = setOf("Chin-Up", "Chin Ups", "Weighted Chin Ups")
    val all: List<BadgeDef> = buildList {
        listOf(1L, 10, 25, 50, 100, 250, 500).forEachIndexed { i, n -> add(BadgeDef(BadgeKind.WORKOUTS, n, i)) }
        listOf(2L, 4, 8, 12, 26, 52).forEachIndexed { i, n -> add(BadgeDef(BadgeKind.STREAK, n, i)) }
        listOf(10_000L, 50_000, 100_000, 250_000, 500_000, 1_000_000).forEachIndexed { i, n -> add(BadgeDef(BadgeKind.VOLUME, n, i)) }
        listOf(1L, 10, 25, 50, 100).forEachIndexed { i, n -> add(BadgeDef(BadgeKind.RECORDS, n, i)) }
        listOf(1L, 2, 3, 4).forEachIndexed { i, n -> add(BadgeDef(BadgeKind.PLATE_CLUB, n, i + 1)) }
        add(BadgeDef(BadgeKind.EXPLORER, 25, 0))
        add(BadgeDef(BadgeKind.LEG_DAYS, 10, 1))
        add(BadgeDef(BadgeKind.CHIN_UP, 1, 2))
        add(BadgeDef(BadgeKind.COMEBACK, 14, 0))
        add(BadgeDef(BadgeKind.YEAR, 365, 4))
        add(BadgeDef(BadgeKind.WARMED_UP, 10, 1))
        add(BadgeDef(BadgeKind.BALANCED, 1, 2))
        add(BadgeDef(BadgeKind.EASY_WEEK, 1, 0))
        add(BadgeDef(BadgeKind.GYM_PARTNER, 10, 2))
        add(BadgeDef(BadgeKind.CREW_GOAL, 4, 3))
        add(BadgeDef(BadgeKind.GOOD_SPORT, 5, 2))
        add(BadgeDef(BadgeKind.FINISHER, 1, 4))
    }

    /** Bar + n big plates per side: 20 kg bar with 20 kg plates, or 45 lb bar with 45 lb plates. */
    fun plateClubKg(plates: Int, lbs: Boolean): Double =
        if (lbs) (45.0 + 90.0 * plates) * Units.KG_PER_LB else 20.0 + 40.0 * plates

    /**
     * Replays your history workout by workout and records when each badge was first earned.
     * [weeklyGoal] is the user's training days per week (for streak badges).
     */
    fun compute(
        sets: List<LoggedSet>,
        infos: Map<Long, ExerciseInfo>,
        weeklyGoal: Int,
        lbs: Boolean = Units.lbs,
        facts: BadgeFacts = BadgeFacts(),
        offsetMs: (Long) -> Long = { java.util.TimeZone.getDefault().getOffset(it).toLong() },
    ): Trophies {
        val goal = max(1, weeklyGoal)
        val earned = linkedMapOf<String, EarnedBadge>()
        val workouts = sets.groupBy { it.workoutId }.values
            .map { w -> w.minOf { it.startedAt } to w }
            .sortedBy { it.first }

        var count = 0L
        var volume = 0.0
        var records = 0L
        var heaviestBarbell = 0.0
        var bestStreak = 0L
        val perWeek = mutableMapOf<Long, Int>()
        val before = mutableListOf<LoggedSet>()
        val tried = HashSet<Long>()
        val legs = setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES)
        var legDays = 0L
        var lastAt: Long? = null
        val firstAt = workouts.firstOrNull()?.first ?: 0L
        var groupsOk = 0

        fun award(kind: BadgeKind, value: Double, at: Long) {
            all.filter { it.kind == kind && it.id !in earned }.forEach { d ->
                val reached = if (kind == BadgeKind.PLATE_CLUB) value + 0.01 >= plateClubKg(d.threshold.toInt(), lbs) else value >= d.threshold
                if (reached) earned[d.id] = EarnedBadge(d, at)
            }
        }

        for ((at, w) in workouts) {
            count++
            volume += w.sumOf { it.weightKg * it.reps }
            records += Records.detect(w, before, emptyMap()).count { it.kind != PrKind.HEAVIEST }
            w.filter { infos[it.exerciseId]?.equipType == EquipType.BARBELL }.maxOfOrNull { it.weightKg }?.let { heaviestBarbell = max(heaviestBarbell, it) }

            val wk = Streaks.weekIndex(at, offsetMs)
            perWeek[wk] = (perWeek[wk] ?: 0) + 1
            if ((perWeek[wk] ?: 0) >= goal) {
                var run = 0L
                var k = wk
                while ((perWeek[k] ?: 0) >= goal) { run++; k-- }
                bestStreak = max(bestStreak, run)
            }

            award(BadgeKind.WORKOUTS, count.toDouble(), at)
            award(BadgeKind.VOLUME, volume, at)
            award(BadgeKind.RECORDS, records.toDouble(), at)
            award(BadgeKind.STREAK, bestStreak.toDouble(), at)
            award(BadgeKind.PLATE_CLUB, heaviestBarbell, at)
            tried += w.map { it.exerciseId }
            // A leg workout: at least half of its sets train legs.
            if (w.count { infos[it.exerciseId]?.muscle in legs } * 2 >= w.size) legDays++
            award(BadgeKind.EXPLORER, tried.size.toDouble(), at)
            award(BadgeKind.LEG_DAYS, legDays.toDouble(), at)
            if (w.any { infos[it.exerciseId]?.name in CHIN_UPS && it.reps > 0 }) award(BadgeKind.CHIN_UP, 1.0, at)
            lastAt?.let { award(BadgeKind.COMEBACK, ((at - it) / DAY_MS).toDouble(), at) }
            award(BadgeKind.YEAR, ((at - firstAt) / DAY_MS).toDouble(), at)
            lastAt = at
            before += w
            if ("balanced-1" !in earned) { groupsOk = balancedGroups(before, infos, goal, at); award(BadgeKind.BALANCED, if (groupsOk == Radar.axes.size) 1.0 else 0.0, at) }
        }
        BadgeFacts.KINDS.forEach { k -> award(k, facts.count(k).toDouble(), facts.reachedAt[k] ?: lastAt ?: 0L) }

        val next = BadgeKind.entries.mapNotNull { kind ->
            val d = all.firstOrNull { it.kind == kind && it.id !in earned } ?: return@mapNotNull null
            when (kind) {
                BadgeKind.WORKOUTS -> BadgeProgress(d, count.toDouble(), d.threshold.toDouble())
                BadgeKind.VOLUME -> BadgeProgress(d, volume, d.threshold.toDouble())
                BadgeKind.RECORDS -> BadgeProgress(d, records.toDouble(), d.threshold.toDouble())
                BadgeKind.STREAK -> BadgeProgress(d, bestStreak.toDouble(), d.threshold.toDouble())
                BadgeKind.PLATE_CLUB -> BadgeProgress(d, heaviestBarbell, plateClubKg(d.threshold.toInt(), lbs))
                BadgeKind.EXPLORER -> BadgeProgress(d, tried.size.toDouble(), d.threshold.toDouble())
                BadgeKind.LEG_DAYS -> BadgeProgress(d, legDays.toDouble(), d.threshold.toDouble())
                BadgeKind.BALANCED -> BadgeProgress(d, groupsOk.toDouble(), Radar.axes.size.toDouble())
                BadgeKind.WARMED_UP, BadgeKind.GYM_PARTNER, BadgeKind.CREW_GOAL, BadgeKind.GOOD_SPORT ->
                    if (facts.count(kind) == 0) null else BadgeProgress(d, facts.count(kind).toDouble(), d.threshold.toDouble())
                // Surprises: not listed as something to work toward (nobody should stop training for a badge).
                BadgeKind.CHIN_UP, BadgeKind.COMEBACK, BadgeKind.YEAR, BadgeKind.EASY_WEEK, BadgeKind.FINISHER -> null
            }
        }
        return Trophies(earned.values.sortedByDescending { it.earnedAt }, next)
    }

    /**
     * How many of the 6 muscle groups got enough sets over the last 30 days (at least 60% of what your week needs).
     * Zero until there are 8 workouts in those 30 days, so a single full-body day doesn't count.
     */
    fun balancedGroups(sets: List<LoggedSet>, infos: Map<Long, ExerciseInfo>, daysPerWeek: Int, now: Long): Int {
        val from = now - 30 * DAY_MS
        val recent = sets.filter { it.startedAt in (from + 1)..now }
        if (recent.map { it.workoutId }.distinct().size < 8) return 0
        val counts = Radar.counts(recent, infos.mapValues { it.value.muscle }, from, now + 1)
        return Radar.target(daysPerWeek).count { (g, t) -> (counts[g] ?: 0) >= t * 0.6 * 30 / 7 }
    }

    /** Badges earned by the workout that was just finished. */
    fun newlyEarned(before: Trophies, after: Trophies): List<EarnedBadge> {
        val had = before.earned.map { it.def.id }.toSet()
        return after.earned.filter { it.def.id !in had }.sortedBy { Achievements.all.indexOf(it.def) }
    }
}

// ============================================================================
// All-time bests per exercise (the Records list)
// ============================================================================

data class BestLift(
    val exerciseId: Long,
    val name: String,
    /** Best estimated one-rep max, kg (0 for bodyweight-only exercises). */
    val bestMaxKg: Double,
    /** The set behind it. */
    val weightKg: Double,
    val reps: Int,
    val at: Long,
    val bodyweightOnly: Boolean,
)

object BestLifts {
    fun compute(sets: List<LoggedSet>, names: Map<Long, String>): List<BestLift> =
        sets.groupBy { it.exerciseId }.mapNotNull { (id, s) ->
            val name = names[id] ?: return@mapNotNull null
            if (s.all { it.weightKg <= 0 }) {
                val top = s.maxBy { it.reps }
                BestLift(id, name, 0.0, 0.0, top.reps, top.startedAt, true)
            } else {
                val top = s.filter { it.weightKg > 0 }.maxBy { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }
                BestLift(id, name, ProgressionEngine.e1rm(top.weightKg, top.reps, top.rir), top.weightKg, top.reps, top.startedAt, false)
            }
        }.sortedWith(compareBy<BestLift>({ it.bodyweightOnly }, { -it.bestMaxKg }, { -it.reps }))
}


/** The Records wall: your top 3 lifts, newest records first, and a filter by muscle group. */
object RecordsWall {
    private const val DAY_MS = 86_400_000L

    /** The three heaviest lifts by estimated max (weighted exercises only). */
    fun top3(best: List<BestLift>): List<BestLift> = best.filter { !it.bodyweightOnly && it.bestMaxKg > 0 }.sortedByDescending { it.bestMaxKg }.take(3)

    /** Newest first, optionally only one muscle group. */
    fun list(best: List<BestLift>, muscleOf: Map<Long, com.repwise.app.model.Muscle>, group: MuscleGroup?): List<BestLift> =
        best.filter { group == null || muscleOf[it.exerciseId]?.let { m -> MuscleGroup.of(m) } == group }.sortedByDescending { it.at }

    /** Set in the last 7 days. */
    fun isNew(r: BestLift, now: Long): Boolean = now - r.at in 0..7 * DAY_MS
}


/** Badges on community posts: a safe key per badge ("streak_4"), and which badges a workout earned. */
object PostBadges {
    fun key(d: BadgeDef): String = d.id.replace('-', '_')
    fun fromKey(key: String): BadgeDef? = Achievements.all.firstOrNull { key(it) == key }

    /** Badges earned while this workout was being done or right after it was saved (newest first, at most 5). */
    fun earnedIn(earned: List<EarnedBadge>, startedAt: Long, finishedAt: Long): List<BadgeDef> =
        earned.filter { it.earnedAt in startedAt..(finishedAt + 60_000L) }.sortedByDescending { it.def.tier }.map { it.def }.take(5)
}

/** One lift's story for the Records wall: best set, most reps, biggest workout, best each month. */
data class LiftStory(
    val exerciseId: Long,
    /** The set with the best estimated max (weight × reps), or null if no weighted sets. */
    val bestWeightKg: Double?, val bestReps: Int?, val bestAt: Long?, val bestMaxKg: Double,
    val mostReps: Int, val mostRepsWeightKg: Double, val mostRepsAt: Long?,
    /** Most weight moved in one workout (sum of weight × reps). */
    val bestWorkoutKg: Double, val bestWorkoutAt: Long?,
    /** Best estimated max per calendar month, oldest first; 0 for months with no sets. */
    val monthly: List<Double>,
)

object LiftStories {
    /** [months] calendar months ending with the one containing [now], in [zone]. Logged sets with reps > 0 only. */
    fun of(sets: List<LoggedSet>, exerciseId: Long, now: Long, months: Int = 8, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): LiftStory? {
        val mine = sets.filter { it.exerciseId == exerciseId && it.reps > 0 && it.startedAt <= now }
        if (mine.isEmpty()) return null
        val best = mine.filter { it.weightKg > 0 }.maxByOrNull { ProgressionEngine.e1rm(it.weightKg, it.reps, null) }
        val mostReps = mine.maxWith(compareBy<LoggedSet> { it.reps }.thenBy { it.weightKg })
        val byWorkout = mine.groupBy { it.workoutId }.mapValues { (_, s) -> s.sumOf { it.weightKg * it.reps } }
        val topWorkout = byWorkout.maxByOrNull { it.value }
        val thisMonth = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().withDayOfMonth(1)
        val monthly = (months - 1 downTo 0).map { back ->
            val m = thisMonth.minusMonths(back.toLong())
            val from = m.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = m.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
            mine.filter { it.startedAt in from until to && it.weightKg > 0 }.maxOfOrNull { ProgressionEngine.e1rm(it.weightKg, it.reps, null) } ?: 0.0
        }
        return LiftStory(
            exerciseId,
            best?.weightKg, best?.reps, best?.startedAt, best?.let { ProgressionEngine.e1rm(it.weightKg, it.reps, null) } ?: 0.0,
            mostReps.reps, mostReps.weightKg, mostReps.startedAt,
            topWorkout?.value ?: 0.0, topWorkout?.key?.let { id -> mine.first { it.workoutId == id }.startedAt },
            monthly,
        )
    }
}
