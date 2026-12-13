package com.repwise.app.engine

import com.repwise.app.model.EquipType
import java.util.Locale
import kotlin.math.round

/**
 * Weight units. Everything is STORED in kg; only display, input and rounding steps change.
 *
 * In lb mode the coach rounds to 5 lb steps (2.268 kg), so prescriptions land on numbers you can
 * actually load in a US/Canadian gym (135, 140, 145 lb…), and they display as whole pounds.
 * The current unit is app-wide state set by the ViewModel from the profile.
 */
object Units {
    const val KG_PER_LB = 0.45359237
    const val LB_PER_KG = 1 / KG_PER_LB

    @Volatile
    var lbs: Boolean = false

    val label: String get() = if (lbs) "lb" else "kg"

    /** Rounding step in kg for an equipment type, in the current unit. */
    fun stepKg(type: EquipType, kgIncrement: Double): Double =
        if (lbs) 5 * KG_PER_LB else if (kgIncrement > 0) kgIncrement else 2.5

    /** kg → number in the current unit (rounded to 0.1). */
    fun toDisplay(kg: Double): Double = if (lbs) round(kg * LB_PER_KG * 10) / 10 else kg

    /** Number typed in the current unit → kg. */
    fun fromDisplay(value: Double): Double = if (lbs) value * KG_PER_LB else value

    /** "62.5" / "135" — number only. */
    fun num(kg: Double): String {
        val v = toDisplay(kg)
        val s = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
        return if (I18n.decimalComma) s.replace('.', ',') else s
    }

    /** Large totals (volume): "12,340 kg". */
    fun whole(kg: Double): String = whole(kg, lbs)

    /** Large totals in a given unit (a post is shown in the poster's unit). */
    fun whole(kg: Double, useLbs: Boolean): String {
        val s = String.format(Locale.US, "%,d", Math.round(if (useLbs) kg * LB_PER_KG else kg))
        val grouped = when (I18n.lang) {
            "fr" -> s.replace(',', '\u202F')
            "es" -> s.replace(',', '.')
            else -> s
        }
        return "$grouped ${if (useLbs) "lb" else "kg"}"
    }

    /** A big total as a short number, no unit: "840", "8.4k", "12k", "1.2M" (current unit). */
    fun short(kg: Double): String {
        val v = kotlin.math.abs(if (lbs) kg * LB_PER_KG else kg)
        val t = when {
            v < 1_000 -> Math.round(v).toString()
            v < 10_000 -> String.format(Locale.US, "%.1fk", Math.floor(v / 100) / 10).replace(".0k", "k")
            v < 1_000_000 -> "${(v / 1_000).toLong()}k"
            else -> String.format(Locale.US, "%.1fM", Math.floor(v / 100_000) / 10).replace(".0M", "M")
        }
        return if (I18n.decimalComma) t.replace('.', ',') else t
    }

    /** "62.5 kg" / "135 lb". */
    fun w(kg: Double): String = "${num(kg)} $label"

    /** A run or ride distance: miles in lb mode, else km (one decimal). */
    fun distance(km: Double): String {
        val v = if (lbs) km * 0.621371 else km
        val t = String.format(java.util.Locale.US, "%.1f", v).let { if (I18n.decimalComma) it.replace('.', ',') else it }
        return if (lbs) tr("{0} mi", t) else tr("{0} km", t)
    }
}
