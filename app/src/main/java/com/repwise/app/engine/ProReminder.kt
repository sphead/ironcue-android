package com.repwise.app.engine

import java.time.Instant
import java.time.ZoneOffset

/**
 * When to remind someone that Pro is about to renew: before free days (or the first period) end, and well before a
 * yearly plan renews. The Terms promise these days, and the website's check_legal.py compares them with this file.
 */
object ProReminder {
    const val DAY = 86_400_000L
    /** The in-app card shows from 5 days before free days end; the notification comes 3 days before. */
    const val FIRST_FROM = 5
    const val FIRST_NOTIFY = 3
    /** Yearly renewal: the card shows from 90 to 60 days before; the notification comes 75 days before. */
    const val YEARLY_FROM = 90
    const val YEARLY_TO = 60
    const val YEARLY_NOTIFY = 75
    /** The longest free period we give is 90 days: a first period longer than this is a paid one. */
    const val LONGEST_FREE = 95

    data class Plan(val endsAt: Long, val autoRenew: Boolean, val yearly: Boolean, val free: Boolean, val price: String? = null)

    /** Stable per renewal, so closing the card keeps it closed until the next one. */
    fun key(p: Plan): String = (if (p.free) "first-" else "yearly-") + p.endsAt / DAY

    /** The card on Home, or false when nothing is due (or it won't renew anyway). */
    fun due(p: Plan?, now: Long): Boolean {
        if (p == null || !p.autoRenew || p.endsAt <= now) return false
        val left = p.endsAt - now
        return if (p.free) left <= FIRST_FROM * DAY else p.yearly && left <= YEARLY_FROM * DAY && left >= YEARLY_TO * DAY
    }

    /** When to send the notification; null if that moment has passed or there's nothing to say. */
    fun notifyAt(p: Plan?, now: Long): Long? {
        if (p == null || !p.autoRenew || !(p.free || p.yearly)) return null
        return (p.endsAt - (if (p.free) FIRST_NOTIFY else YEARLY_NOTIFY) * DAY).takeIf { it > now }
    }

    /** End of the current period, from the purchase date, when the server hasn't told us (not signed in). */
    fun periodEnd(boughtAt: Long, trialDays: Int?, yearly: Boolean, now: Long): Long {
        val start = Instant.ofEpochMilli(boughtAt).atOffset(ZoneOffset.UTC).plusDays((trialDays ?: 0).toLong())
        if (trialDays != null && start.toInstant().toEpochMilli() > now) return start.toInstant().toEpochMilli()
        for (i in 1L..600L) {
            val end = (if (yearly) start.plusYears(i) else start.plusMonths(i)).toInstant().toEpochMilli()
            if (end > now) return end
        }
        return 0L
    }
}
