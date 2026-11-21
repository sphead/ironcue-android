package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import com.repwise.app.model.allows
import java.util.Locale
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * The coach: a transparent, rules-based engine built on established strength-training
 * methods, tuned per user by [PersonalModel]:
 *  - Rep ranges / sets / effort (RIR = reps in reserve) from goal + experience
 *  - Double progression: add reps inside the range, then add weight and reset reps
 *  - RIR autoregulation + learned increment size per lift
 *  - Stall detection on estimated 1RM, with an automatic ~10% deload
 *  - Recovery-aware day selection, weekly volume check
 *  - Session options: time budget, "feeling off", areas to avoid, swaps, too heavy / too light
 *
 * Every prescription comes with a plain-language reason and a "Why?" breakdown.
 */
object ProgressionEngine {

    private const val HOUR_MS = 3_600_000L
    private const val MAX_EXERCISES = 7

    data class Scheme(val repMin: Int, val repMax: Int, val sets: Int, val targetRir: Int)

    fun scheme(goal: Goal, experience: Experience, compound: Boolean): Scheme {
        val base = when (goal) {
            Goal.STRENGTH -> if (compound) Scheme(3, 6, 4, 2) else Scheme(6, 10, 3, 2)
            Goal.HYPERTROPHY -> if (compound) Scheme(6, 10, 3, 2) else Scheme(10, 15, 3, 1)
            Goal.ENDURANCE -> if (compound) Scheme(12, 15, 3, 2) else Scheme(15, 20, 2, 2)
        }
        return when (experience) {
            Experience.BEGINNER -> base.copy(sets = max(2, base.sets - 1), targetRir = base.targetRir + 1)
            Experience.INTERMEDIATE -> base
            Experience.ADVANCED -> base.copy(sets = base.sets + 1, targetRir = max(0, base.targetRir - 1))
        }
    }

    /** Hard sets per muscle per week the coach aims for. */
    fun weeklyTarget(goal: Goal?): Int = when (goal) {
        Goal.HYPERTROPHY, null -> 12
        Goal.STRENGTH -> 9
        Goal.ENDURANCE -> 9
    }

    /** Epley estimate, counting reps left in reserve as reps you could have done. */
    fun e1rm(weightKg: Double, reps: Int, rir: Int?): Double =
        if (weightKg <= 0.0 || reps <= 0) 0.0 else weightKg * (1.0 + (reps + (rir ?: 0)) / 30.0)

    fun bestE1rm(session: ExerciseSession): Double =
        session.sets.maxOfOrNull { e1rm(it.weightKg, it.reps, it.rir) } ?: 0.0

    fun recoveryHours(m: Muscle): Double = if (m.large) 72.0 else 48.0

    fun freshness(m: Muscle, lastTrained: Map<Muscle, Long>, now: Long): Double {
        val t = lastTrained[m] ?: return 1.0
        val hours = (now - t).toDouble() / HOUR_MS
        return (hours / recoveryHours(m)).coerceIn(0.0, 1.0)
    }

    fun dayOptions(daysPerWeek: Int): List<DayType> = when {
        daysPerWeek <= 3 -> listOf(DayType.FULL_BODY)
        daysPerWeek == 4 -> listOf(DayType.UPPER, DayType.LOWER)
        else -> listOf(DayType.PUSH, DayType.PULL, DayType.LEGS)
    }

    // ================================================================ plan

    fun generate(
        profile: CoachProfile,
        exercises: List<ExerciseInfo>,
        history: Map<Long, List<ExerciseSession>>,
        personal: Map<Long, PersonalStats> = emptyMap(),
        options: SessionOptions = SessionOptions(),
        now: Long = System.currentTimeMillis(),
    ): WorkoutPlan {
        val byId = exercises.associateBy { it.id }
        val weekAgo = now - 7 * 24 * HOUR_MS
        val lastTrained = mutableMapOf<Muscle, Long>()
        val weeklySets = mutableMapOf<Muscle, Int>()

        history.forEach { (exerciseId, sessions) ->
            val ex = byId[exerciseId] ?: return@forEach
            sessions.forEach { s ->
                val prev = lastTrained[ex.muscle]
                if (prev == null || s.timestamp > prev) lastTrained[ex.muscle] = s.timestamp
                if (s.timestamp >= weekAgo) {
                    val hard = s.sets.count { (it.rir ?: 2) <= 4 }
                    weeklySets[ex.muscle] = (weeklySets[ex.muscle] ?: 0) + hard
                }
            }
        }
        val hasAnyHistory = history.values.any { it.isNotEmpty() }
        val avoid = options.avoid
        val notes = mutableListOf<String>()

        val day = dayOptions(profile.daysPerWeek)
            .maxBy { d -> d.muscles.map { freshness(it, lastTrained, now) }.average() }
        val readiness = (day.muscles.map { freshness(it, lastTrained, now) }.average() * 100).roundToInt()

        // ---- exercise selection (equipment + areas to avoid today)
        val equipmentOk = exercises.filter { profile.equipment.allows(it.equipType) }
        val available = equipmentOk.filter { !SessionPlanner.loadsAvoided(it, avoid) }
        val picks = mutableListOf<Pair<ExerciseInfo, Boolean>>() // exercise, isPrimary
        for (m in day.muscles) {
            if (picks.size >= MAX_EXERCISES) break
            val taken = picks.map { it.first.id }.toSet()
            val candidates = available.filter { it.muscle == m && it.id !in taken }
            if (candidates.isEmpty()) continue
            val first = pickPrimary(candidates, history)
            // Main lifts = the first pick for each large muscle (kept longest when time is short).
            picks += first to (m.large || picks.isEmpty())
            if (m in day.doubled && picks.size < MAX_EXERCISES) {
                pickAccessory(candidates.filter { it.id != first.id }, history)?.let { picks += it to false }
            }
        }

        // ---- user swaps ("equipment taken" / preference)
        val chosen = picks.map { (ex, primary) ->
            val toId = options.swaps[ex.id]
            val to = toId?.let { id -> available.firstOrNull { it.id == id } }
            Triple(to ?: ex, primary, if (to != null) ex else null)
        }

        // ---- prescriptions
        val target = weeklyTarget(profile.goal)
        val bumped = mutableSetOf<Muscle>()
        var items = chosen.map { (ex, primary, swappedFrom) ->
            val sch = scheme(profile.goal, profile.experience, ex.isCompound)
            var planned = if (swappedFrom != null && history[ex.id].isNullOrEmpty()) {
                swappedPrescription(swappedFrom, ex, profile, history, personal, options.starting)
            } else {
                val p = prescribe(ex, sch, history[ex.id].orEmpty(), personal[ex.id], options.starting)
                if (swappedFrom != null) p.copy(reason = "Swapped in for ${swappedFrom.name}. ${p.reason}") else p
            }
            planned = planned.copy(primary = primary, details = explain(ex, sch, history[ex.id].orEmpty(), personal[ex.id]))

            val done = weeklySets[ex.muscle] ?: 0
            if (hasAnyHistory && ex.muscle !in bumped && done < target / 2 && planned.sets.isNotEmpty()) {
                bumped += ex.muscle
                planned = planned.copy(
                    sets = planned.sets + planned.sets.last(),
                    reason = planned.reason +
                        " ${ex.muscle.label} volume is low this week ($done hard sets vs ~$target) → +1 set.",
                )
            }
            planned
        }

        // ---- coming back after a break from a lift: start lighter, the deload-return rule restores it next time
        items = items.map { p ->
            val days = Comeback.daysSince(history[p.exercise.id].orEmpty(), now) ?: return@map p
            val f = Comeback.factor(days)
            if (f >= 1.0) return@map p
            val step = stepOf(p.exercise)
            p.copy(
                sets = p.sets.map { s ->
                    s.copy(weightKg = s.weightKg?.let { w -> if (w > 0) max(step, roundTo(w * f, step)) else w })
                },
                reason = p.reason + " Back after ${days / 7} weeks off this lift: ${((1 - f) * 100).roundToInt()}% lighter today to ease back in.",
            )
        }
        val sinceAny = history.values.flatten().maxOfOrNull { it.timestamp }?.let { (now - it) / (24 * HOUR_MS) }
        if (sinceAny != null && sinceAny >= 14) {
            notes += "Welcome back! It's been ${sinceAny / 7} weeks, so weights start lighter today and return to normal next session."
        }

        // ---- "too heavy" / "too light" taps for today
        items = items.map { p ->
            val steps = options.loadAdjust[p.exercise.id] ?: 0
            if (steps == 0) p else {
                val step = stepOf(p.exercise)
                val delta = steps * step
                p.copy(
                    sets = p.sets.map { s -> s.weightKg?.takeIf { it > 0 }?.let { s.copy(weightKg = max(step, it + delta)) } ?: s },
                    reason = p.reason + " Adjusted ${if (delta < 0) "−" else "+"}${Units.w(kotlin.math.abs(delta))} from your feedback.",
                )
            }
        }

        // ---- feeling off today: lighter, fewer sets, further from failure
        if (options.feelingOff) {
            items = items.map { p ->
                val step = stepOf(p.exercise)
                p.copy(
                    sets = p.sets.take(max(2, p.sets.size - 1)).map { s ->
                        s.copy(
                            weightKg = s.weightKg?.let { w -> if (w > 0) max(step, roundTo(w * 0.9, step)) else w },
                            rir = s.rir + 1,
                        )
                    },
                )
            }
            notes += "Feeling off: loads −10%, one set fewer, stopping 1 rep further from failure. Showing up still counts."
        }

        // ---- program block: lighter week / test week
        options.block?.let { b ->
            if (b.phase == BlockPhase.LIGHTER && !options.feelingOff) {
                items = items.map { p ->
                    val step = stepOf(p.exercise)
                    p.copy(sets = p.sets.take(max(2, p.sets.size - 1)).map { s ->
                        s.copy(weightKg = s.weightKg?.let { w -> if (w > 0) max(step, roundTo(w * 0.9, step)) else w })
                    })
                }
            }
            if (b.phase == BlockPhase.TEST && !options.feelingOff) {
                items = items.map { p ->
                    if (!p.primary || p.sets.isEmpty()) return@map p
                    val top = Programs.topSetKg(p.exercise, history[p.exercise.id].orEmpty()) ?: return@map p
                    p.copy(
                        sets = listOf(PlannedSet(top, 3, 1)) + p.sets.drop(1),
                        reason = p.reason + " Test week: first set is a heavy 3 at ${Units.w(top)} (stop with 1 rep left), then your normal sets.",
                    )
                }
            }
            notes += Programs.note(b)
        }

        // ---- areas to avoid today: no scores, no history, no diagnosis; just skip and point to a professional
        if (avoid.isNotEmpty()) {
            val areas = avoid.joinToString(" and ") { it.label.lowercase() }
            notes += "Avoiding your $areas today: exercises that load it are left out. " +
                "Pain that is sharp, sudden, spreading or doesn't go away should be checked by a health professional."
        }

        // ---- change vs last session (shown as "↑ 2.5 kg" in the UI)
        items = items.map { p ->
            val last = history[p.exercise.id]?.maxByOrNull { it.timestamp }?.sets?.maxOfOrNull { it.weightKg }
            val planned = p.sets.firstOrNull()?.weightKg
            if (last != null && last > 0 && planned != null && planned > 0) p.copy(deltaKg = planned - last) else p
        }

        // ---- time budget
        options.minutes?.let { budget ->
            val (fitted, timeNotes) = SessionPlanner.fitToTime(items, budget)
            items = fitted
            if (timeNotes.isNotEmpty()) notes += "Your $budget min: ${timeNotes.joinToString("; ")}."
        }

        val minutes = SessionPlanner.estimateMinutes(items).roundToInt()
        notes.add(
            0,
            if (!hasAnyHistory) {
                if (options.starting != null) {
                    "First session: weights are estimated from people with your build and experience, set light on purpose. RepWise calibrates from what you log."
                } else {
                    "First session: choose weights that leave 2–3 reps in the tank. RepWise calibrates from what you log."
                }
            } else {
                "${day.label} day picked because those muscles are the most recovered ($readiness% fresh)."
            },
        )
        if (hasAnyHistory && readiness < 60) notes += "Recovery is still low. Consider a lighter session or a rest day."
        if (items.isEmpty()) notes += "No exercises fit your equipment and the areas you're avoiding today. Consider a rest day."
        return WorkoutPlan(day, readiness, items, notes, minutes)
    }

    /** Prescription for an exercise you've never done, converted from the one it replaces. */
    private fun swappedPrescription(
        from: ExerciseInfo,
        to: ExerciseInfo,
        profile: CoachProfile,
        history: Map<Long, List<ExerciseSession>>,
        personal: Map<Long, PersonalStats>,
        starting: StartingEstimates?,
    ): PlannedExercise {
        val fromScheme = scheme(profile.goal, profile.experience, from.isCompound)
        val toScheme = scheme(profile.goal, profile.experience, to.isCompound)
        if (history[from.id].isNullOrEmpty() && starting != null) {
            // Neither lift has history: estimate the new exercise directly.
            val est = StartingWeights.forExercise(to, starting, toScheme.repMax, toScheme.targetRir)
            if (est != null) {
                return PlannedExercise(
                    to, List(toScheme.sets) { PlannedSet(est, toScheme.repMax, toScheme.targetRir) },
                    "Swapped in for ${from.name}. First time: about ${Units.w(est)}, estimated on the light side. RepWise calibrates after this session.",
                )
            }
        }
        val base = prescribe(from, fromScheme, history[from.id].orEmpty(), personal[from.id], starting)
        val baseWeight = base.sets.firstOrNull()?.weightKg
        val converted = SessionPlanner.convertLoad(from, to, baseWeight)
        val reps = if (to.isCompound == from.isCompound) base.sets.first().reps else toScheme.repMax
        val sets = List(toScheme.sets) { PlannedSet(converted, reps, toScheme.targetRir) }
        val reason = when {
            converted == null -> "Swapped in for ${from.name}. New exercise, so pick a weight for $reps reps " +
                "with ~${toScheme.targetRir} left in the tank."
            converted == 0.0 -> "Swapped in for ${from.name}. Bodyweight: aim for $reps clean reps."
            else -> "Swapped in for ${from.name}: ${Units.w(baseWeight ?: 0.0)} converts to about ${Units.w(converted)}" +
                (if (to.equipType == EquipType.DUMBBELL) " per dumbbell" else "") +
                ". Rounded down to be safe; the coach recalibrates after this session."
        }
        return PlannedExercise(to, sets, reason)
    }

    private fun pickPrimary(c: List<ExerciseInfo>, h: Map<Long, List<ExerciseSession>>): ExerciseInfo =
        c.sortedWith(
            compareByDescending<ExerciseInfo> { it.isCompound }
                .thenByDescending { h[it.id]?.size ?: 0 },
        ).first()

    private fun pickAccessory(c: List<ExerciseInfo>, h: Map<Long, List<ExerciseSession>>): ExerciseInfo? =
        c.minByOrNull { ex -> h[ex.id]?.maxOfOrNull { it.timestamp } ?: 0L }

    // ================================================================ "Why?" breakdown

    fun explain(ex: ExerciseInfo, sch: Scheme, sessions: List<ExerciseSession>, personal: PersonalStats?): List<String> {
        val lines = mutableListOf<String>()
        lines += "Target: ${sch.repMin}–${sch.repMax} reps, ${sch.sets} sets, stop ~${sch.targetRir} reps before failure."
        val last = sessions.filter { it.sets.isNotEmpty() }.maxByOrNull { it.timestamp }
        if (last != null) {
            val setsTxt = last.sets.joinToString(", ") { s ->
                (if (s.weightKg > 0) "${Units.num(s.weightKg)}×${s.reps}" else "${s.reps}") + (s.rir?.let { " @$it" } ?: "")
            }
            lines += "Last time: $setsTxt"
            val best = sessions.maxOf { bestE1rm(it) }
            if (best > 0) lines += "Best estimated 1RM: ${Units.w(best)}"
        }
        lines += personal?.summary ?: "Still learning how you respond to this lift."
        lines += "Progression: hit ${sch.repMax} reps on every set → weight goes up; miss ${sch.repMin} twice → weight comes down."
        return lines
    }

    // ================================================================ per-exercise progression

    fun prescribe(
        ex: ExerciseInfo,
        sch: Scheme,
        sessions: List<ExerciseSession>,
        personal: PersonalStats? = null,
        starting: StartingEstimates? = null,
    ): PlannedExercise {
        val p = prescribeRaw(ex, sch, sessions, personal, starting)
        if (!Units.lbs) return p
        // In lb mode, land every prescribed weight on a loadable 5 lb step.
        val step = stepOf(ex)
        return p.copy(sets = p.sets.map { s -> s.weightKg?.takeIf { it > 0 }?.let { s.copy(weightKg = roundTo(it, step)) } ?: s })
    }

    private fun prescribeRaw(
        ex: ExerciseInfo,
        sch: Scheme,
        sessions: List<ExerciseSession>,
        personal: PersonalStats?,
        starting: StartingEstimates?,
    ): PlannedExercise {
        val sorted = sessions.filter { it.sets.isNotEmpty() }.sortedByDescending { it.timestamp }
        val last = sorted.firstOrNull()
        val bodyweight = ex.equipType == EquipType.BODYWEIGHT

        fun sets(w: Double?, reps: Int) = List(sch.sets) { PlannedSet(w, reps, sch.targetRir) }

        if (last == null) {
            return if (bodyweight) {
                PlannedExercise(
                    ex, sets(0.0, sch.repMin),
                    "New exercise: do clean reps up to ${sch.repMax}, stopping ~${sch.targetRir} reps short of failure.",
                )
            } else {
                val est = StartingWeights.forExercise(ex, starting, sch.repMax, sch.targetRir)
                if (est != null) {
                    return PlannedExercise(
                        ex, sets(est, sch.repMax),
                        "First time: about ${Units.w(est)}" + (if (ex.equipType == EquipType.DUMBBELL) " per dumbbell" else "") +
                            ", estimated from people with your build and experience, and set on the light side on purpose. " +
                            "If ${sch.repMax} reps feel easy, go up a step. RepWise calibrates after this session.",
                    )
                }
                PlannedExercise(
                    ex, sets(null, sch.repMax),
                    "New exercise: pick a weight you can lift for ${sch.repMax} reps with ~${sch.targetRir} left in the tank. " +
                        "Next time RepWise sets the weight for you.",
                )
            }
        }

        val top = last.sets.maxOf { it.weightKg }
        val topSets = last.sets.filter { it.weightKg == top }
        val minReps = topSets.minOf { it.reps }
        val rirs = last.sets.mapNotNull { it.rir }
        val avgRir = if (rirs.isEmpty()) sch.targetRir.toDouble() else rirs.average()
        val rirTxt = if (rirs.isEmpty()) "" else " at ~${fmt1(avgRir)} RIR"
        val step = stepOf(ex)

        // ---- pure bodyweight: progress reps
        if (bodyweight && top == 0.0) {
            val tooHard = rirs.isNotEmpty() && avgRir < sch.targetRir - 1
            val reps = if (tooHard) minReps else minReps + 1
            var reason = if (tooHard) {
                "Last time was a grind ($minReps reps$rirTxt). Match it today with better form."
            } else {
                "Last time your weakest set was $minReps reps$rirTxt → aim for $reps on every set."
            }
            if (minReps >= sch.repMax + 5) {
                reason += " You're past ${sch.repMax + 5} reps; move to a harder variation or add weight."
            }
            return PlannedExercise(ex, sets(0.0, reps), reason)
        }

        // ---- coming back from a deload: return to the previous working weight
        val prevTop = sorted.getOrNull(1)?.sets?.maxOf { it.weightKg }
        if (prevTop != null && top < prevTop * 0.93) {
            return PlannedExercise(
                ex, sets(prevTop, sch.repMin),
                "Deload done. Back to ${Units.w(prevTop)} for ${sch.repMin} reps; you should feel fresher.",
            )
        }

        // ---- stall detection (skipped if a deload already happened in the window)
        val recentDeload = (0 until minOf(3, sorted.size - 1)).any { i ->
            sorted[i].sets.maxOf { it.weightKg } < sorted[i + 1].sets.maxOf { it.weightKg } * 0.93
        }
        if (sorted.size >= 4 && !recentDeload) {
            val recent = sorted.take(3).maxOf { bestE1rm(it) }
            val before = bestE1rm(sorted[3])
            if (before > 0 && recent <= before * 1.005) {
                val w = lower(roundTo(top * 0.9, step), top, step)
                return PlannedExercise(
                    ex, sets(w, sch.repMin + 1),
                    "Estimated 1RM hasn't improved in 3 sessions (${Units.num(before)} → ${Units.w(recent)}). " +
                        "Deload ~10% to ${Units.w(w)} this session, then build back up.",
                )
            }
        }

        // ---- missed the bottom of the rep range
        if (minReps < sch.repMin) {
            val prev = sorted.getOrNull(1)
            val prevMissed = prev != null &&
                prev.sets.maxOf { it.weightKg } == top &&
                prev.sets.filter { it.weightKg == top }.minOf { it.reps } < sch.repMin
            return if (prevMissed) {
                val w = lower(roundTo(top * 0.95, step), top, step)
                PlannedExercise(
                    ex, sets(w, sch.repMin),
                    "Missed ${sch.repMin} reps at ${Units.w(top)} two sessions in a row → drop to ${Units.w(w)} and rebuild.",
                )
            } else {
                PlannedExercise(
                    ex, sets(top, sch.repMin),
                    "Fell short of ${sch.repMin} reps last time ($minReps). Same weight; aim for ${sch.repMin} clean reps per set.",
                )
            }
        }

        // ---- hit the top of the range on every set → add weight (personalised)
        if (minReps >= sch.repMax) {
            if ((personal?.confirmSessions ?: 1) >= 2) {
                val prev = sorted.getOrNull(1)
                val prevAlsoTop = prev != null &&
                    prev.sets.maxOf { it.weightKg } == top &&
                    prev.sets.filter { it.weightKg == top }.minOf { it.reps } >= sch.repMax
                if (!prevAlsoTop) {
                    return PlannedExercise(
                        ex, sets(top, sch.repMax),
                        "Hit ${sch.repMax} reps at ${Units.w(top)}. Jumps have been tough on this lift, " +
                            "so confirm it once more before the weight goes up.",
                    )
                }
            }
            val easy = rirs.isNotEmpty() && avgRir >= sch.targetRir + 2
            val learned = personal?.incrementSteps ?: 1
            val multiplier = max(learned, if (easy) 2 else 1)
            val inc = step * multiplier
            val why = when {
                learned >= 2 -> " (bigger jump: you progress fast on this lift)"
                easy -> " (double jump: it looked easy)"
                else -> ""
            }
            return PlannedExercise(
                ex, sets(top + inc, sch.repMin),
                "Hit ${sch.repMax}+ reps on every set at ${Units.w(top)}$rirTxt → +${Units.w(inc)}$why. Reps reset to ${sch.repMin}.",
            )
        }

        // ---- inside the range → add a rep (double progression)
        val tooHard = rirs.isNotEmpty() && avgRir < sch.targetRir - 1
        val reps = if (tooHard) minReps else (minReps + 1).coerceAtMost(sch.repMax)
        val reason = if (tooHard) {
            "Last session was a grind$rirTxt. Same weight and reps; own them before adding more."
        } else {
            "${Units.w(top)} × $minReps last time$rirTxt → aim for $reps reps. " +
                "Weight goes up once you hit ${sch.repMax} on all sets."
        }
        return PlannedExercise(ex, sets(top, reps), reason)
    }

    // ================================================================ helpers

    fun stepOf(ex: ExerciseInfo): Double = Units.stepKg(ex.equipType, ex.incrementKg)

    fun roundTo(value: Double, step: Double): Double =
        if (step <= 0) value else max(0.0, round(value / step) * step)

    private fun lower(candidate: Double, current: Double, step: Double): Double =
        if (candidate < current) candidate else max(0.0, current - step)

    fun fmt(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
}
