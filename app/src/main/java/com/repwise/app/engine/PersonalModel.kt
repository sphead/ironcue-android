package com.repwise.app.engine

import com.repwise.app.model.FeedbackKind
import kotlin.math.roundToInt

/**
 * On-device personal learning (no dataset or server needed).
 *
 * For each lift it looks at the last few coached sessions and your feedback:
 *  - hit rate: how often you hit the prescribed reps
 *  - RIR surplus: how many more reps in reserve you had than the coach targeted
 *  - "too heavy" / "too light" taps in the last 30 days
 *
 * It then tunes two knobs the progression engine uses:
 *  - incrementSteps: 2 = bigger jumps for lifts you progress on fast
 *  - confirmSessions: 2 = hold the top of the range one more session before adding weight
 */
object PersonalModel {

    private const val DAY_MS = 24 * 3_600_000L
    private const val WINDOW = 6

    fun compute(
        history: Map<Long, List<ExerciseSession>>,
        feedback: List<Feedback>,
        now: Long = System.currentTimeMillis(),
    ): Map<Long, PersonalStats> {
        val recentFeedback = feedback.filter { now - it.at <= 30 * DAY_MS }.groupBy { it.exerciseId }
        val ids = history.keys + recentFeedback.keys
        return ids.associateWith { id ->
            statsFor(id, history[id].orEmpty(), recentFeedback[id].orEmpty())
        }
    }

    fun statsFor(exerciseId: Long, sessions: List<ExerciseSession>, feedback: List<Feedback>): PersonalStats {
        val coached = sessions
            .filter { s -> s.sets.any { it.targetReps != null } }
            .sortedByDescending { it.timestamp }
            .take(WINDOW)
        val n = coached.size
        val hitRate = if (n == 0) null else coached.count { s ->
            s.sets.filter { it.targetReps != null }.all { it.reps >= (it.targetReps ?: 0) }
        }.toDouble() / n
        val surplusValues = coached.flatMap { s ->
            s.sets.mapNotNull { set -> if (set.rir != null && set.targetRir != null) (set.rir - set.targetRir).toDouble() else null }
        }
        val surplus = if (surplusValues.isEmpty()) null else surplusValues.average()
        val tooHeavy = feedback.count { it.kind == FeedbackKind.TOO_HEAVY }
        val tooLight = feedback.count { it.kind == FeedbackKind.TOO_LIGHT }

        val fast = (n >= 3 && (hitRate ?: 0.0) >= 0.85 && (surplus ?: 0.0) >= 1.0) || tooLight >= 2
        val cautious = (n >= 3 && (hitRate ?: 1.0) < 0.6) || tooHeavy >= 2
        val confirm = if (cautious) 2 else 1
        val steps = if (fast && !cautious) 2 else 1

        val summary = buildString {
            if (n == 0 && tooHeavy == 0 && tooLight == 0) {
                append(tr("Still learning how you respond to this lift."))
                return@buildString
            }
            if (hitRate != null) {
                append(tr("You hit your targets {0}% of the time here (last {1} coached sessions)", (hitRate * 100).roundToInt(), n))
                if (surplus != null) {
                    val s = String.format(java.util.Locale.US, "%+.1f", surplus)
                    append(tr(", with {0} reps in reserve vs target", s))
                }
                append(". ")
            }
            if (tooHeavy > 0 || tooLight > 0) {
                append(tr("Feedback (30 days): {0}× too heavy, {1}× too light. ", tooHeavy, tooLight))
            }
            when {
                steps == 2 -> append(tr("You progress fast on this lift, so weight jumps are doubled."))
                confirm == 2 -> append(tr("Jumps have been tough, so the coach confirms the top of the range twice before adding weight."))
                else -> append(tr("Progressing at the standard rate."))
            }
        }.trim()

        return PersonalStats(exerciseId, n, hitRate, surplus, tooHeavy, tooLight, steps, confirm, summary)
    }
}
