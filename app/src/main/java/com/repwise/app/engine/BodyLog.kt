package com.repwise.app.engine

import kotlin.math.abs
import kotlin.math.round

/** What can be logged on the Body screen. Stored in kg, cm or %; shown in the user's units. */
enum class BodyMetric(private val labelEn: String, val kind: Kind) {
    WEIGHT("Bodyweight", Kind.MASS),
    BODY_FAT("Body fat", Kind.PERCENT),
    WAIST("Waist", Kind.LENGTH),
    CHEST("Chest", Kind.LENGTH),
    HIPS("Hips", Kind.LENGTH),
    ARMS("Arms", Kind.LENGTH),
    THIGHS("Thighs", Kind.LENGTH);

    enum class Kind { MASS, LENGTH, PERCENT }

    val label: String get() = tr(labelEn)

    /** Unit shown next to values: kg/lb, cm/in or %. Pound users get inches. */
    fun unit(lbs: Boolean = Units.lbs): String = when (kind) {
        Kind.MASS -> if (lbs) "lb" else "kg"
        Kind.LENGTH -> if (lbs) "in" else "cm"
        Kind.PERCENT -> "%"
    }

    fun toDisplay(stored: Double, lbs: Boolean = Units.lbs): Double = when (kind) {
        Kind.MASS -> if (lbs) stored * Units.LB_PER_KG else stored
        Kind.LENGTH -> if (lbs) stored / BodyLog.CM_PER_IN else stored
        Kind.PERCENT -> stored
    }

    fun fromDisplay(shown: Double, lbs: Boolean = Units.lbs): Double = when (kind) {
        Kind.MASS -> if (lbs) shown * Units.KG_PER_LB else shown
        Kind.LENGTH -> if (lbs) shown * BodyLog.CM_PER_IN else shown
        Kind.PERCENT -> shown
    }

    /** Sensible range for what someone types (in stored units), to catch typos. */
    val validStored: ClosedFloatingPointRange<Double> get() = when (this) {
        WEIGHT -> 25.0..350.0
        BODY_FAT -> 2.0..70.0
        else -> 10.0..250.0
    }
}

data class BodyEntry(val id: Long = 0, val metric: BodyMetric, val value: Double, val takenAt: Long)

object BodyLog {
    const val CM_PER_IN = 2.54
    private const val DAY = 86_400_000L

    fun format(metric: BodyMetric, stored: Double, lbs: Boolean = Units.lbs): String {
        val v = round(metric.toDisplay(stored, lbs) * 10) / 10
        val n = if (v == Math.floor(v)) v.toLong().toString() else v.toString()
        return if (metric.kind == BodyMetric.Kind.PERCENT) "$n%" else "$n ${metric.unit(lbs)}"
    }

    fun series(entries: List<BodyEntry>, metric: BodyMetric): List<BodyEntry> =
        entries.filter { it.metric == metric }.sortedBy { it.takenAt }

    fun latest(entries: List<BodyEntry>, metric: BodyMetric): BodyEntry? =
        entries.filter { it.metric == metric }.maxByOrNull { it.takenAt }

    /** Change from the entry closest to [days] ago up to the latest one (stored units), or null with too little data. */
    fun change(entries: List<BodyEntry>, metric: BodyMetric, days: Int, now: Long): Double? {
        val s = series(entries, metric)
        if (s.size < 2) return null
        val last = s.last()
        val target = now - days * DAY
        val past = s.dropLast(1).minByOrNull { abs(it.takenAt - target) } ?: return null
        if (last.takenAt - past.takenAt < DAY) return null
        return last.value - past.value
    }

    /** The metrics the user has logged, in the order of [BodyMetric]. */
    fun used(entries: List<BodyEntry>): List<BodyMetric> = BodyMetric.entries.filter { m -> entries.any { it.metric == m } }
}
