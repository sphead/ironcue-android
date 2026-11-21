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
        return if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
    }

    /** Large totals (volume): "12,340 kg". */
    fun whole(kg: Double): String = String.format(Locale.US, "%,d %s", Math.round(if (lbs) kg * LB_PER_KG else kg), label)

    /** "62.5 kg" / "135 lb". */
    fun w(kg: Double): String = "${num(kg)} $label"
}
