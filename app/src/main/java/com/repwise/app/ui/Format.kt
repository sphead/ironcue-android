package com.repwise.app.ui

import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import com.repwise.app.engine.PlannedSet
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun fmtKg(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

fun parseKg(text: String): Double = text.replace(',', '.').toDoubleOrNull() ?: 0.0

/** "Dec 23" in English, "23 déc." in French and Spanish. */
fun dayPattern(): String = if (com.repwise.app.engine.I18n.lang == "en") "MMM d" else "d MMM"
private val dateFmt get() = DateTimeFormatter.ofPattern(if (com.repwise.app.engine.I18n.lang == "en") "EEE, MMM d · HH:mm" else "EEE d MMM · HH:mm", Locale(com.repwise.app.engine.I18n.lang))
    .withZone(ZoneId.systemDefault())

fun fmtDate(ts: Long): String = dateFmt.format(Instant.ofEpochMilli(ts))

fun fmtDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

fun describeSet(s: PlannedSet): String {
    val load = when {
        s.weightKg == null -> tr("your pick")
        s.weightKg == 0.0 -> tr("bodyweight")
        else -> Units.w(s.weightKg)
    }
    return tr("{0} reps · {1} · RIR {2}", s.reps, load, s.rir)
}

/** "3 × 8 @ 60 kg · RIR 2" when all sets match, otherwise one line per set. */
fun describeSets(sets: List<PlannedSet>): List<String> =
    if (sets.isNotEmpty() && sets.all { it == sets.first() }) {
        val s = sets.first()
        val load = when {
            s.weightKg == null -> tr("your pick")
            s.weightKg == 0.0 -> tr("bodyweight")
            else -> Units.w(s.weightKg)
        }
        listOf(tr("{0} × {1} @ {2} · RIR {3}", sets.size, s.reps, load, s.rir))
    } else {
        sets.mapIndexed { i, s -> tr("Set {0}: {1}", i + 1, describeSet(s)) }
    }
