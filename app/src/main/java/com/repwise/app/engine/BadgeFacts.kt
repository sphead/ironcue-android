package com.repwise.app.engine

/**
 * Things a badge needs that your logged sets don't say: warm-ups done, sessions trained together, lighter weeks and
 * programs finished, duels finished, and weeks your crew hit its goal. Only counts and dates, kept with your training
 * settings. Same as iOS BadgeFacts.
 */
data class BadgeFacts(val counts: Map<BadgeKind, Int> = emptyMap(), val reachedAt: Map<BadgeKind, Long> = emptyMap(), val seen: Set<String> = emptySet()) {
    fun count(k: BadgeKind): Int = counts[k] ?: 0

    /** One more. [id] counts the same thing only once (a duel you open twice). */
    fun plus(k: BadgeKind, now: Long, id: String? = null): BadgeFacts {
        val key = id?.let { "${k.name}:${it.take(64)}" }
        if (key != null && key in seen) return this
        return set(k, count(k) + 1, now).let { if (key == null) it else it.copy(seen = (it.seen + key).toList().takeLast(200).toSet()) }
    }

    /** Raises a count (never lowers it), for things measured elsewhere, like the crew's weeks in a row. */
    fun atLeast(k: BadgeKind, n: Int, now: Long): BadgeFacts = if (n <= count(k)) this else set(k, n, now)

    private fun set(k: BadgeKind, n: Int, now: Long): BadgeFacts {
        val need = Achievements.all.firstOrNull { it.kind == k }?.threshold ?: return this
        return copy(counts = counts + (k to minOf(n, 100_000)), reachedAt = if (n >= need && k !in reachedAt) reachedAt + (k to now) else reachedAt)
    }

    /** Both phones' facts, for restoring a backup: the higher count and the earlier date. */
    fun merge(o: BadgeFacts): BadgeFacts = BadgeFacts(
        (counts.keys + o.counts.keys).associateWith { maxOf(count(it), o.count(it)) },
        (reachedAt.keys + o.reachedAt.keys).associateWith { k -> listOfNotNull(reachedAt[k], o.reachedAt[k]).min() },
        (seen + o.seen).toList().takeLast(200).toSet(),
    )

    companion object {
        val KINDS = setOf(BadgeKind.WARMED_UP, BadgeKind.EASY_WEEK, BadgeKind.GYM_PARTNER, BadgeKind.CREW_GOAL, BadgeKind.GOOD_SPORT, BadgeKind.FINISHER)
        private fun kind(s: String) = BadgeKind.entries.firstOrNull { it.name.lowercase() == s && it in KINDS }

        /** "warmed_up=3@0;good_sport=5@1766400000000|GOOD_SPORT:id,…" Anything that doesn't fit is dropped. */
        fun decode(s: String?): BadgeFacts {
            val (a, b) = (s ?: "").split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            val counts = HashMap<BadgeKind, Int>(); val at = HashMap<BadgeKind, Long>()
            a.split(';').forEach { part ->
                val m = Regex("^([a-z_]+)=(\\d{1,6})@(\\d{1,14})$").find(part) ?: return@forEach
                val k = kind(m.groupValues[1]) ?: return@forEach
                counts[k] = m.groupValues[2].toInt(); m.groupValues[3].toLong().takeIf { it > 0 }?.let { at[k] = it }
            }
            return BadgeFacts(counts, at, b.split(',').filter { it.matches(Regex("^[A-Z_]+:[0-9A-Za-z-]{1,64}$")) }.take(200).toSet())
        }
    }

    fun encode(): String = KINDS.filter { count(it) > 0 }.joinToString(";") { "${it.name.lowercase()}=${count(it)}@${reachedAt[it] ?: 0}" } + "|" + seen.joinToString(",")
}

/** True once every warm-up set of an exercise was ticked in the workout that's open. Read and cleared when it's finished. */
object WarmupsDone { @Volatile var now = false }
