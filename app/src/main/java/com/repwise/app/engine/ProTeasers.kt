package com.repwise.app.engine

/**
 * Personal "unlock" lines for free users, built from their own training data.
 * They name what's waiting (which lift, which milestone, how many workouts) but not the answer itself.
 * Same rules as iOS ProTeasers.swift.
 */
object ProTeasers {
    /** "Your Back Squat forecast is ready: unlock to see when you'll hit 100 kg." */
    fun forecast(stats: StatsState): String? {
        val ex = stats.tracked.firstOrNull { e ->
            stats.forecasts[e.id]?.let { it.milestone != null && it.etaMillis != null && !it.flat } == true
        } ?: return null
        val f = stats.forecasts.getValue(ex.id)
        return tr("Your {0} forecast is ready: unlock to see when you'll hit {1}.", ex.name, Units.w(f.milestone!!))
    }

    /** "Your November recap is ready: 9 workouts so far. Unlock to see your records and biggest gains." */
    fun recap(recap: MonthlyRecap?, month: String): String? {
        if (recap == null || recap.workouts == 0) return null
        return tr("Your {0} recap is ready: {1} workouts so far. Unlock to see your records and biggest gains.", month, recap.workouts)
    }
}
