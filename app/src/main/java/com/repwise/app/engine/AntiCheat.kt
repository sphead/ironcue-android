package com.repwise.app.engine

/**
 * Keeps competitions fair without accusing anyone. Same rules as iOS AntiCheat.swift.
 *  - A workout logged live has a believable length for its sets; one typed in afterwards is "added later".
 *  - Only live workouts of at least 10 minutes, with a set count that fits that time, count for boards,
 *    challenges and duels, and at most 2 a day.
 *  - A record far above your previous best (or past human limits) gets no gold tag and doesn't count until it's
 *    confirmed by doing it again. You still see it in your own history.
 */
object AntiCheat {
    const val MIN_MINUTES = 10
    const val MAX_PER_DAY = 2
    const val MAX_KG = 450.0
    const val MAX_REPS = 100
    /** A new best this much above the old one (+25 %) is checked before it counts. */
    const val JUMP = 1.25

    /** Logged as it happened (not typed in later): at least ~20 s per set and a few minutes overall. */
    fun loggedLive(minutes: Int, sets: Int): Boolean = sets <= 0 || (minutes >= 3 && sets <= minutes * 3)

    /** Counts toward boards, challenges and duels. */
    fun countsForCompetition(minutes: Int, sets: Int): Boolean =
        minutes >= MIN_MINUTES && sets in 1..(minutes * 3 / 2 + 3) && loggedLive(minutes, sets)

    data class W(val id: Long, val startedAt: Long, val minutes: Int, val sets: Int)

    /** The workouts that count, at most [MAX_PER_DAY] per local day (the first ones of the day). */
    fun competitionWorkouts(ws: List<W>, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<W> =
        ws.filter { countsForCompetition(it.minutes, it.sets) }
            .sortedBy { it.startedAt }
            .groupBy { java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .values.flatMap { it.take(MAX_PER_DAY) }

    /** A record worth a gold tag: within human limits and not a huge jump over your previous best. */
    fun plausibleRecord(weightKg: Double, reps: Int, previousBestKg: Double?): Boolean {
        if (weightKg > MAX_KG || reps > MAX_REPS || weightKg < 0 || reps < 1) return false
        val prev = previousBestKg ?: return true
        if (prev < 20.0) return true
        return weightKg <= prev * JUMP
    }
}

/**
 * Catches typos while logging: an extra zero (1500 for 150), a missing digit (15 for 150) or kg/lb mixed up.
 * Hard limits can't be saved at all. Same rules as iOS TypoCheck.swift.
 */
object TypoCheck {
    sealed class Result {
        object Ok : Result()
        /** Can't be saved (over the limits or negative). [suggestion] = the likely number, when there's a last time. */
        data class Blocked(val reason: String, val suggestion: Double? = null) : Result()
        /** Looks like a slip: [suggestion] is the most likely number (kg). */
        data class Suspicious(val suggestion: Double) : Result()
    }

    /**
     * [weightKg] as typed (in kg), [lastKg] the last time on this exercise, [bestKg] the heaviest ever.
     * [lbs] = the user enters pounds (for the kg/lb mix-up guess).
     */
    fun check(weightKg: Double, reps: Int, lastKg: Double?, bestKg: Double?, lbs: Boolean): Result {
        val ref = lastKg?.takeIf { it > 0 }
        if (weightKg < 0 || reps < 0) return Result.Blocked(tr("Numbers can't be negative."))
        if (weightKg > AntiCheat.MAX_KG) return Result.Blocked(tr("That's over {0}. Check the weight.", Units.w(AntiCheat.MAX_KG)), ref?.let { guess(weightKg, it, lbs) })
        if (reps > AntiCheat.MAX_REPS) return Result.Blocked(tr("That's over {0} reps. Check the reps.", AntiCheat.MAX_REPS))
        if (ref == null || weightKg <= 0) return Result.Ok
        val best = maxOf(bestKg ?: 0.0, ref)
        val far = weightKg > best * 2 || weightKg > ref * 3 || weightKg < ref / 3
        if (!far) return Result.Ok
        return Result.Suspicious(guess(weightKg, ref, lbs))
    }

    /** Most likely meant: whichever slip-fix lands closest to last time (or last time itself). */
    private fun guess(weightKg: Double, ref: Double, lbs: Boolean): Double {
        val lb = 0.45359237
        val candidates = listOfNotNull(
            weightKg / 10, weightKg * 10,                       // extra zero / missing digit
            if (lbs) weightKg * lb else weightKg / lb,          // kg and lb mixed up
            if (lbs) weightKg / lb else weightKg * lb,
        ).filter { it > 0 && it <= AntiCheat.MAX_KG }
        val g = candidates.minByOrNull { kotlin.math.abs(it - ref) } ?: ref
        return if (kotlin.math.abs(g - ref) <= ref * 0.35) g else ref
    }
}
