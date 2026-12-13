package com.repwise.app.engine

/**
 * Weights on posts are shown in the poster's unit for everyone (the post says "kg" or "lb").
 * Older posts have no unit: their best sets were written in kg, so they're shown in the viewer's unit.
 * Same rules as iOS (PostUnits.swift).
 */
object PostUnits {
    /** The unit a post is shown in: the poster's, or the viewer's for older posts. */
    fun lbs(postUnit: String?): Boolean = when (postUnit) { "lb" -> true; "kg" -> false; else -> Units.lbs }

    /** The unit to send with a new post: yours. */
    val mine: String get() = if (Units.lbs) "lb" else "kg"

    /** "52.5 kg × 10" / "115 lb × 10", written in the poster's unit when the post is made. */
    fun bestText(kg: Double, reps: Int, lbs: Boolean): String {
        val v = Math.round((if (lbs) kg * Units.LB_PER_KG else kg) * 10) / 10.0
        val t = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
        return "$t ${if (lbs) "lb" else "kg"} × $reps"
    }

    /** The best-set text to show: new posts as written; older (kg) ones in the viewer's unit. */
    fun best(text: String, postUnit: String?): String {
        if (postUnit == "kg" || postUnit == "lb") return text
        if (!Units.lbs || !text.contains("kg")) return text
        val b = PostRestore.parseBest(text) ?: return text
        return if (b.kg > 0) bestText(b.kg, b.reps, true) else text
    }

    /** The post's total lifted, in the post's unit. */
    fun whole(kg: Double, postUnit: String?): String = Units.whole(kg, lbs(postUnit))
}
