package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import com.repwise.app.model.allows
import com.repwise.app.model.allowsGear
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

        val program = options.programDay
        val day = program?.day?.dayType ?: options.forcedDay ?: dayOptions(profile.daysPerWeek)
            .maxBy { d -> d.muscles.map { freshness(it, lastTrained, now) }.average() }
        val readiness = (day.muscles.map { freshness(it, lastTrained, now) }.average() * 100).roundToInt()

        // ---- exercise selection (equipment + areas to avoid today)
        val equipmentOk = exercises.filter { profile.equipment.allows(it.equipType) && profile.equipment.allowsGear(it.gear) }
        val available = equipmentOk.filter { !SessionPlanner.loadsAvoided(it, avoid) }
        // What the coach may pick on its own: the original library, plus any extra exercise you've already logged.
        val autoPool = available.filter { !it.extra || !history[it.id].isNullOrEmpty() }
        val picks = mutableListOf<Pair<ExerciseInfo, Boolean>>() // exercise, isPrimary
        val slotFor = mutableMapOf<Long, ProgramSlot>()
        if (program != null) {
            for (slot in program.slots) {
                val taken = picks.map { it.first.id }.toSet()
                val free = available.filter { it.id !in taken }
                val ex = slot.names.firstNotNullOfOrNull { n -> free.firstOrNull { it.name.equals(n, ignoreCase = true) } }
                    ?: (ExerciseCatalog.byName[slot.names.first()] ?: ExerciseCatalog.byName[I18n.english(slot.names.first())])?.pattern?.let { pat ->
                        free.filter { it.pattern == pat && it in autoPool }.takeIf { it.isNotEmpty() }?.let { pickPrimary(it, history) }
                    }
                    ?: continue
                picks += ex to slot.primary
                slotFor[ex.id] = slot
            }
        } else for (m in day.muscles) {
            if (picks.size >= MAX_EXERCISES) break
            val taken = picks.map { it.first.id }.toSet()
            val candidates = autoPool.filter { it.muscle == m && it.id !in taken }
            if (candidates.isEmpty()) continue
            val first = pickPrimary(candidates, history)
            // Main lifts = the first pick for each large muscle (kept longest when time is short).
            picks += first to (m.large || picks.isEmpty())
            if (m in day.doubled && picks.size < MAX_EXERCISES) {
                pickAccessory(candidates.filter { it.id != first.id }, history)?.let { picks += it to false }
            }
        }

        // ---- user swaps ("equipment taken" / preference)
        val inPlan = picks.map { it.first.id }.toMutableSet()
        val chosen = picks.map { (ex, primary) ->
            val toId = options.swaps[ex.id]
            // Never the same exercise twice: a swap to one that's already in today's plan is left out.
            val to = toId?.takeIf { it !in inPlan }?.let { id -> available.firstOrNull { it.id == id } }?.also { inPlan += it.id }
            if (to != null) slotFor[ex.id]?.let { slotFor[to.id] = it }
            Triple(to ?: ex, primary, if (to != null) ex else null)
        }

        // ---- prescriptions
        val target = weeklyTarget(profile.goal)
        val bumped = mutableSetOf<Muscle>()
        var items = chosen.map { (ex, primary, swappedFrom) ->
            val sch = slotFor[ex.id]?.let { sl ->
                if (sl.repMin == 0) scheme(profile.goal, profile.experience, ex.isCompound).copy(sets = sl.sets)
                else Scheme(sl.repMin, sl.repMax, sl.sets, sl.rir)
            } ?: scheme(profile.goal, profile.experience, ex.isCompound)
            var planned = if (swappedFrom != null && history[ex.id].isNullOrEmpty()) {
                swappedPrescription(swappedFrom, ex, profile, history, personal, options.starting)
            } else {
                val p = prescribe(ex, sch, history[ex.id].orEmpty(), personal[ex.id], options.starting)
                if (swappedFrom != null) p.copy(reason = tr("Swapped in for {0}. {1}", swappedFrom.name, p.reason)) else p
            }
            planned = planned.copy(primary = primary, details = explain(ex, sch, history[ex.id].orEmpty(), personal[ex.id]))

            val done = weeklySets[ex.muscle] ?: 0
            if (program == null && hasAnyHistory && ex.muscle !in bumped && done < target / 2 && planned.sets.isNotEmpty()) {
                bumped += ex.muscle
                planned = planned.copy(
                    sets = planned.sets + planned.sets.last(),
                    reason = planned.reason +
                        tr(" {0} volume is low this week ({1} hard sets vs ~{2}) → +1 set.", ex.muscle.label, done, target),
                )
            }
            planned
        }

        // ---- comeback mode: back after a break from training. Weights restart at a share of what you lifted
        // before the break and rise over the next few sessions (longer break = lighter start, slower return).
        val comeback = Comeback.status(history.values.flatten().map { it.timestamp }, now)
        items = items.map { p ->
            val step = stepOf(p.exercise)
            val sessions = history[p.exercise.id].orEmpty()
            if (comeback != null) {
                val ref = Comeback.referenceKg(sessions, comeback.lastBefore) ?: return@map p
                val target = max(step, roundTo(ref * comeback.factor, step))
                val lastTop = sessions.filter { it.sets.isNotEmpty() }.maxByOrNull { it.timestamp }?.sets?.maxOf { it.weightKg } ?: 0.0
                p.copy(
                    sets = p.sets.map { s ->
                        // Never above today's comeback weight; if the usual rule came out lower, rise at most 2 steps, and
                        // like every jump not more than about 10% above last time.
                        s.copy(weightKg = s.weightKg?.let { w -> if (w > 0) minOf(target, maxOf(w, minOf(w + 2 * step, lastTop + maxJump(lastTop, step)))) else w })
                    },
                    reason = p.reason + tr(" Comeback: {0}% of your pre-break weight ({1}).", (comeback.factor * 100).roundToInt(), Units.w(ref)),
                )
            } else {
                // Back on one lift after weeks away from it (while training others): one lighter session.
                val days = Comeback.daysSince(sessions, now) ?: return@map p
                val f = Comeback.factor(days)
                if (f >= 1.0) return@map p
                p.copy(
                    sets = p.sets.map { s ->
                        s.copy(weightKg = s.weightKg?.let { w -> if (w > 0) max(step, roundTo(w * f, step)) else w })
                    },
                    reason = p.reason + tr(" Back after {0} weeks off this lift: {1}% lighter today to ease back in.", days / 7, ((1 - f) * 100).roundToInt()),
                )
            }
        }
        val sinceAny = history.values.flatten().maxOfOrNull { it.timestamp }?.let { (now - it) / (24 * HOUR_MS) }
        if (comeback == null && sinceAny != null && sinceAny >= 14) {
            notes += tr("Welcome back! It's been {0} weeks, so weights start lighter today and return to normal next session.", sinceAny / 7)
        }
        if (comeback != null) {
            notes += if (comeback.sessionsDone == 0) {
                tr("Welcome back! {0} days off, so comeback mode is on: weights start at {1}% of what you lifted before and rise over your next {2} sessions.", comeback.breakDays, (comeback.factor * 100).roundToInt(), comeback.sessionsTotal)
            } else {
                tr("Comeback mode: session {0} of {1} back after {2} days off. Weights at {3}% today, back to full after session {1}.", comeback.sessionsDone + 1, comeback.sessionsTotal, comeback.breakDays, (comeback.factor * 100).roundToInt())
            }
        }

        // ---- "too heavy" / "too light" taps for today
        items = items.map { p ->
            val steps = options.loadAdjust[p.exercise.id] ?: 0
            if (steps == 0) p else {
                val step = stepOf(p.exercise)
                val delta = steps * step
                p.copy(
                    sets = p.sets.map { s -> s.weightKg?.takeIf { it > 0 }?.let { s.copy(weightKg = max(step, it + delta)) } ?: s },
                    reason = p.reason + tr(" Adjusted {0}{1} from your feedback.", if (delta < 0) "−" else "+", Units.w(kotlin.math.abs(delta))),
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
            notes += tr("Feeling off: loads −10%, one set fewer, stopping 1 rep further from failure. Showing up still counts.")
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
                    // No heavy test after a break, or on a lift you said was too heavy today: the lighter weight stands.
                    val away = Comeback.daysSince(history[p.exercise.id].orEmpty(), now)?.let { Comeback.factor(it) < 1.0 } ?: true
                    if (comeback != null || away || (options.loadAdjust[p.exercise.id] ?: 0) < 0) return@map p
                    val top = Programs.topSetKg(p.exercise, history[p.exercise.id].orEmpty()) ?: return@map p
                    p.copy(
                        sets = listOf(PlannedSet(top, 3, 1)) + p.sets.drop(1),
                        reason = p.reason + tr(" Test week: first set is a heavy 3 at {0} (stop with 1 rep left), then your normal sets.", Units.w(top)),
                    )
                }
            }
            notes += Programs.note(b)
        }

        // ---- program lighter week: same as a block's lighter week
        if (program?.deload == true && !options.feelingOff) {
            items = items.map { p ->
                val step = stepOf(p.exercise)
                p.copy(sets = p.sets.take(max(2, p.sets.size - 1)).map { s ->
                    s.copy(weightKg = s.weightKg?.let { w -> if (w > 0) max(step, roundTo(w * 0.9, step)) else w })
                })
            }
            notes += tr("Lighter week: about 10% lighter and one set fewer, so you recover and come back stronger.")
        }

        // ---- areas to avoid today: no scores, no history, no diagnosis; just skip and point to a professional
        if (avoid.isNotEmpty()) {
            val areas = avoid.joinToString(tr(" and ")) { it.label.lowercase() }
            notes += tr("Avoiding your {0} today: exercises that load it are left out. ", areas) +
                tr("Pain that is sharp, sudden, spreading or doesn't go away should be checked by a health professional.")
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
            if (timeNotes.isNotEmpty()) notes += tr("Your {0} min: {1}.", budget, timeNotes.joinToString("; "))
        }

        val minutes = SessionPlanner.estimateMinutes(items).roundToInt()
        notes.add(
            0,
            if (!hasAnyHistory) {
                if (options.starting != null) {
                    tr("First session: weights are estimated from people with your build and experience, set light on purpose. Ironcue calibrates from what you log.")
                } else {
                    tr("First session: choose weights that leave 2–3 reps in the tank. Ironcue calibrates from what you log.")
                }
            } else if (program != null) {
                programNote(program)
            } else {
                options.syncedWith?.let { tr("{0} day for you and {1}: your programs are synced. Weights are your own.", day.label, it) }
                    ?: tr("{0} day picked because those muscles are the most recovered ({1}% fresh).", day.label, readiness)
            },
        )
        if (!hasAnyHistory) options.syncedWith?.let { notes.add(1, tr("{0} day for you and {1}: your programs are synced. Weights are your own.", day.label, it)) }
        if (hasAnyHistory && readiness < 60) notes += tr("Recovery is still low. Consider a lighter session or a rest day.")
        if (items.isEmpty()) notes += tr("No exercises fit your equipment and the areas you're avoiding today. Consider a rest day.")
        if (!hasAnyHistory && program != null) notes.add(1, programNote(program))
        return WorkoutPlan(day, readiness, items, notes, minutes, program)
    }

    /** "Push Pull Legs, week 3 of 12: Pull. The plan sets the exercises; I set the weights." */
    fun programNote(p: ProgramDayPlan): String {
        if (p.joined) return tr("{0}. Same exercises, your own weights. It's an extra session; your program waits.", p.programName)
        val bonus = if (p.bonusCount > 0) tr(" Bonus block: {0} extra exercises at the end for you.", p.bonusCount) else ""
        val where = if (p.weeks != null) tr("{0}, week {1} of {2}: {3}.", p.programName, p.week, p.weeks, p.day.title)
        else tr("{0}: {1}.", p.programName, p.day.title)
        val phase = p.phaseName?.let { " $it." } ?: ""
        return where + phase + tr(" The program sets the exercises; I suggest your weights.") + bonus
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
        if (to.timed || from.timed) {
            // Seconds and reps don't convert: start the new exercise fresh.
            val p = prescribe(to, toScheme, history[to.id].orEmpty(), personal[to.id], starting)
            return p.copy(reason = tr("Swapped in for {0}. {1}", from.name, p.reason))
        }
        if (history[from.id].isNullOrEmpty() && starting != null) {
            // Neither lift has history: estimate the new exercise directly.
            val est = StartingWeights.forExercise(to, starting, toScheme.repMax, toScheme.targetRir)
            if (est != null) {
                return PlannedExercise(
                    to, List(toScheme.sets) { PlannedSet(est, toScheme.repMax, toScheme.targetRir) },
                    tr("Swapped in for {0}. First time: about {1}, estimated on the light side. Ironcue calibrates after this session.", from.name, Units.w(est)),
                )
            }
        }
        val base = prescribe(from, fromScheme, history[from.id].orEmpty(), personal[from.id], starting)
        val baseWeight = base.sets.firstOrNull()?.weightKg
        val converted = SessionPlanner.convertLoad(from, to, baseWeight)
        val reps = if (to.isCompound == from.isCompound) base.sets.first().reps else toScheme.repMax
        val sets = List(toScheme.sets) { PlannedSet(converted, reps, toScheme.targetRir) }
        val reason = when {
            converted == null -> tr("Swapped in for {0}. New exercise, so pick a weight for {1} reps ", from.name, reps) +
                tr("with ~{0} left in the tank.", toScheme.targetRir)
            converted == 0.0 -> tr("Swapped in for {0}. Bodyweight: aim for {1} clean reps.", from.name, reps)
            else -> tr("Swapped in for {0}: {1} converts to about {2}", from.name, Units.w(baseWeight ?: 0.0), Units.w(converted)) +
                (if (to.equipType == EquipType.DUMBBELL) tr(" per dumbbell") else "") +
                tr(". Rounded down to be safe; the coach recalibrates after this session.")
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
        if (ex.timed) return explainTimed(sessions)
        val lines = mutableListOf<String>()
        lines += tr("Target: {0}–{1} reps, {2} sets, stop ~{3} reps before failure.", sch.repMin, sch.repMax, sch.sets, sch.targetRir)
        val last = sessions.filter { it.sets.isNotEmpty() }.maxByOrNull { it.timestamp }
        if (last != null) {
            val setsTxt = last.sets.joinToString(", ") { s ->
                (if (s.weightKg > 0) "${Units.num(s.weightKg)}×${s.reps}" else "${s.reps}") + (s.rir?.let { " @$it" } ?: "")
            }
            lines += tr("Last time: {0}", setsTxt)
            val best = sessions.maxOf { bestE1rm(it) }
            if (best > 0) lines += tr("Best estimated 1RM: {0}", Units.w(best))
        }
        lines += personal?.summary ?: tr("Still learning how you respond to this lift.")
        lines += tr("Progression: hit {0} reps on every set → weight goes up; miss {1} twice → weight comes down.", sch.repMax, sch.repMin)
        return lines
    }

    // ================================================================ holds and carries (logged in seconds)

    /** Seconds per set for timed exercises: start at the bottom, add 5 s a session, settle at the top. */
    const val TIMED_START = 20
    const val TIMED_STEP = 5
    const val TIMED_CAP = 90

    private fun explainTimed(sessions: List<ExerciseSession>): List<String> {
        val lines = mutableListOf(tr("Target: hold each set for the time shown, with good form."))
        sessions.filter { it.sets.isNotEmpty() }.maxByOrNull { it.timestamp }?.let { last ->
            lines += tr("Last time: {0}", last.sets.joinToString(", ") { tr("{0} s", it.reps) })
        }
        lines += tr("Progression: about {0} seconds more each session, up to {1} seconds.", TIMED_STEP, TIMED_CAP)
        return lines
    }

    private fun prescribeTimed(ex: ExerciseInfo, sch: Scheme, sessions: List<ExerciseSession>): PlannedExercise {
        val n = sch.sets.coerceIn(2, 4)
        fun sets(sec: Int) = List(n) { PlannedSet(0.0, sec, sch.targetRir) }
        val last = sessions.filter { it.sets.isNotEmpty() }.maxByOrNull { it.timestamp }
            ?: return PlannedExercise(
                ex, sets(TIMED_START),
                tr("New exercise: hold for about {0} seconds per set, and stop early if your form slips.", TIMED_START),
            )
        val shortest = last.sets.minOf { it.reps }.coerceAtLeast(0)
        if (shortest >= TIMED_CAP) {
            return PlannedExercise(ex, sets(TIMED_CAP), tr("You held {0} seconds or more. Keep it there, or try a harder variation.", TIMED_CAP))
        }
        val target = if (shortest < TIMED_START) TIMED_START else minOf(TIMED_CAP, shortest + TIMED_STEP)
        return PlannedExercise(
            ex, sets(target),
            tr("Last time your shortest set was {0} seconds → aim for {1} seconds on every set.", shortest, target),
        )
    }

    // ================================================================ per-exercise progression

    fun prescribe(
        ex: ExerciseInfo,
        sch: Scheme,
        sessions: List<ExerciseSession>,
        personal: PersonalStats? = null,
        starting: StartingEstimates? = null,
    ): PlannedExercise {
        if (ex.timed) return prescribeTimed(ex, sch, sessions)
        val raw = prescribeRaw(ex, sch, sessions, personal, starting)
        val p = safetyLine(ex)?.let { raw.copy(reason = raw.reason + " " + it) } ?: raw
        if (!Units.lbs) return p
        // In lb mode, land every prescribed weight on a loadable 5 lb step.
        val step = stepOf(ex)
        return p.copy(sets = p.sets.map { s -> s.weightKg?.takeIf { it > 0 }?.let { s.copy(weightKg = roundTo(it, step)) } ?: s })
    }

    /** Barbell squats, bench presses and deadlifts carry a short safety line. */
    fun safetyLine(ex: ExerciseInfo): String? {
        if (ex.equipType != EquipType.BARBELL) return null
        return when (ex.pattern) {
            Pattern.SQUAT, Pattern.HORIZONTAL_PUSH -> tr("Use safety bars or a spotter, and don't add weight if your form breaks.")
            Pattern.HINGE -> tr("Don't add weight if your form breaks (a rounding back is the sign to stop).")
            else -> null
        }
    }

    /** The biggest jump from [top]: about 10%, landing on a loadable step, but always at least one step. */
    fun maxJump(top: Double, step: Double): Double =
        if (step <= 0) top * 0.10 else max(step, kotlin.math.floor(top * MAX_JUMP / step) * step)

    const val MAX_JUMP = 0.10

    /** Bar weight in kg (20 kg, or 45 lb in lb mode). */
    fun emptyBar(): Double = if (Units.lbs) 45 * Units.KG_PER_LB else 20.0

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
                    tr("New exercise: do clean reps up to {0}, stopping ~{1} reps short of failure.", sch.repMax, sch.targetRir),
                )
            } else {
                val est = StartingWeights.forExercise(ex, starting, sch.repMax, sch.targetRir)
                if (est != null) {
                    return PlannedExercise(
                        ex, sets(est, sch.repMax),
                        tr("First time: about {0}", planned(est, stepOf(ex))) + (if (ex.equipType == EquipType.DUMBBELL) tr(" per dumbbell") else "") +
                            tr(", estimated from people with your build and experience, and set on the light side on purpose. ") +
                            tr("If {0} reps feel easy, go up a step. Ironcue calibrates after this session.", sch.repMax),
                    )
                }
                if (ex.equipType == EquipType.BARBELL) {
                    // Careful first weights: the empty bar, then more only while every rep looks the same.
                    return PlannedExercise(
                        ex, sets(emptyBar(), sch.repMax),
                        tr("First time: start with the empty bar ({0}) to learn the movement. ", Units.w(emptyBar())) +
                            tr("Add weight only if every rep looks the same. Next time Ironcue sets the weight for you."),
                    )
                }
                PlannedExercise(
                    ex, sets(null, sch.repMax),
                    tr("New exercise: start light. Pick a weight you could lift for {0} reps with ~{1} left in the tank. ", sch.repMax, sch.targetRir) +
                        tr("Next time Ironcue sets the weight for you."),
                )
            }
        }

        // Reps-only exercises ignore any weight typed in the past (there's no weight box for them now).
        val top = if (ex.repsOnly) 0.0 else last.sets.maxOf { it.weightKg }
        val topSets = if (ex.repsOnly) last.sets else last.sets.filter { it.weightKg == top }
        val minReps = topSets.minOf { it.reps }
        val rirs = last.sets.mapNotNull { it.rir }
        val avgRir = if (rirs.isEmpty()) sch.targetRir.toDouble() else rirs.average()
        val rirTxt = if (rirs.isEmpty()) "" else tr(" at ~{0} RIR", fmt1(avgRir))
        val step = stepOf(ex)

        // ---- pure bodyweight: progress reps
        if (bodyweight && top == 0.0) {
            val tooHard = rirs.isNotEmpty() && avgRir < sch.targetRir - 1
            val reps = (if (tooHard) minReps else minReps + 1).coerceAtLeast(1)
            var reason = if (tooHard) {
                tr("Last time was a grind ({0} reps{1}). Match it today with better form.", minReps, rirTxt)
            } else {
                tr("Last time your weakest set was {0} reps{1} → aim for {2} on every set.", minReps, rirTxt, reps)
            }
            if (minReps >= sch.repMax + 5) {
                reason += if (ex.repsOnly) tr(" You're past {0} reps; try a harder variation.", sch.repMax + 5)
                else tr(" You're past {0} reps; move to a harder variation or add weight.", sch.repMax + 5)
            }
            return PlannedExercise(ex, sets(0.0, reps), reason)
        }

        // ---- coming back from a deload: return to the previous working weight
        val prevTop = sorted.getOrNull(1)?.sets?.maxOf { it.weightKg }
        if (prevTop != null && top < prevTop * 0.93) {
            val back = minOf(prevTop, top + maxJump(top, step))
            return PlannedExercise(
                ex, sets(back, sch.repMin),
                if (back >= prevTop) tr("Deload done. Back to {0} for {1} reps; you should feel fresher.", planned(prevTop, step), sch.repMin)
                else tr("Deload done. Heading back to {0}: {1} today for {2} reps (at most about 10% more than last time).", Units.w(prevTop), planned(back, step), sch.repMin),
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
                    tr("Estimated 1RM hasn't improved in 3 sessions ({0} → {1}). ", Units.num(before), Units.w(recent)) +
                        tr("Deload ~10% to {0} this session, then build back up.", planned(w, step)),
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
                    tr("Missed {0} reps at {1} two sessions in a row → drop to {2} and rebuild.", sch.repMin, Units.w(top), planned(w, step)),
                )
            } else {
                PlannedExercise(
                    ex, sets(top, sch.repMin),
                    tr("Fell short of {0} reps last time ({1}). Same weight; aim for {2} clean reps per set.", sch.repMin, minReps, sch.repMin),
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
                        tr("Hit {0} reps at {1}. Jumps have been tough on this lift, ", sch.repMax, Units.w(top)) +
                            tr("so confirm it once more before the weight goes up."),
                    )
                }
            }
            val easy = rirs.isNotEmpty() && avgRir >= sch.targetRir + 2
            val learned = personal?.incrementSteps ?: 1
            val multiplier = max(learned, if (easy) 2 else 1)
            val cap = maxJump(top, step)
            val capped = step * multiplier > cap
            val inc = if (capped) cap else step * multiplier
            val why = when {
                capped -> tr(" (kept to about 10% so the jump stays safe)")
                learned >= 2 -> tr(" (bigger jump: you progress fast on this lift)")
                easy -> tr(" (double jump: it looked easy)")
                else -> ""
            }
            return PlannedExercise(
                ex, sets(top + inc, sch.repMin),
                tr("Hit {0}+ reps on every set at {1}{2} → +{3}{4}. Reps reset to {5}.", sch.repMax, Units.w(top), rirTxt, Units.w(inc), why, sch.repMin),
            )
        }

        // ---- inside the range → add a rep (double progression)
        val tooHard = rirs.isNotEmpty() && avgRir < sch.targetRir - 1
        val reps = if (tooHard) minReps else (minReps + 1).coerceAtMost(sch.repMax)
        val reason = if (tooHard) {
            tr("Last session was a grind{0}. Same weight and reps; own them before adding more.", rirTxt)
        } else {
            tr("{0} × {1} last time{2} → aim for {3} reps. ", Units.w(top), minReps, rirTxt, reps) +
                tr("Weight goes up once you hit {0} on all sets.", sch.repMax)
        }
        return PlannedExercise(ex, sets(top, reps), reason)
    }

    // ================================================================ helpers

    fun stepOf(ex: ExerciseInfo): Double = Units.stepKg(ex.equipType, ex.incrementKg)

    /** "Too heavy today": about 5% lighter, at least one step, landing on a loadable step, never below one step. */
    fun lighterToday(current: Double, step: Double): Double {
        if (step <= 0 || current <= step) return current
        val target = kotlin.math.floor(current * 0.95 / step) * step
        val next = if (target >= current) current - step else minOf(target, current - step)
        return max(step, next)
    }

    /** The weight as [prescribe] will plan it, so the coach's words and the plan show the same number. */
    private fun planned(kg: Double, step: Double): String = Units.w(if (Units.lbs && kg > 0) roundTo(kg, step) else kg)

    fun roundTo(value: Double, step: Double): Double =
        if (step <= 0) value else max(0.0, round(value / step) * step)

    private fun lower(candidate: Double, current: Double, step: Double): Double =
        if (candidate < current) candidate else max(0.0, current - step)

    fun fmt(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v).let { if (I18n.decimalComma) it.replace('.', ',') else it }
}
