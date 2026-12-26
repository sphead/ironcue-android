package com.repwise.app.engine

import com.repwise.app.model.Equipment
import com.repwise.app.model.allows
import com.repwise.app.model.allowsGear
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Joint
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.util.Random

/** Thousands of made-up lifters, some with impossible logs: rules that must hold for every plan, whatever the history. */
class RandomLiftersTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L
    private val before = Units.lbs
    @After fun restore() { Units.lbs = before }

    private val library = ExerciseCatalogMore.all.mapIndexed { i, m ->
        ExerciseInfo(i + 1L, m.name, m.muscle, m.equipType, m.compound, m.incrementKg, m.entry.pattern, m.entry.loadFactor, m.entry.stress, m.gear, extra = i % 3 == 0, timed = i % 17 == 0, repsOnly = i % 23 == 0)
    }

    private fun Random.history(wild: Boolean): Map<Long, List<ExerciseSession>> {
        val workouts = nextInt(14)
        var t = now - nextInt(if (nextBoolean()) 3 else 120) * day
        val out = mutableMapOf<Long, MutableList<ExerciseSession>>()
        repeat(workouts) {
            repeat(1 + nextInt(6)) {
                val ex = library[nextInt(library.size)]
                val base = if (wild && nextInt(5) == 0) listOf(0.0, 0.5, 999.0, 1000.0)[nextInt(4)] else 5 + nextInt(60) * 2.5
                val sets = List(if (wild) nextInt(5) else 1 + nextInt(4)) {
                    SetLog(base * listOf(1.0, 1.0, 0.9, 0.5)[nextInt(4)], if (wild && nextInt(6) == 0) listOf(0, 1, 100, 300)[nextInt(4)] else 1 + nextInt(20), if (nextInt(3) == 0) null else nextInt(6))
                }
                out.getOrPut(ex.id) { mutableListOf() } += ExerciseSession(ex.id, t, sets)
            }
            t -= (1 + nextInt(if (nextInt(6) == 0) 60 else 5)) * day
        }
        return out
    }

    private fun Random.options(): SessionOptions {
        val swaps = if (nextInt(3) == 0) List(3) { library[nextInt(library.size)].id to library[nextInt(library.size)].id }.toMap() else emptyMap()
        return SessionOptions(
            minutes = if (nextBoolean()) null else listOf(10, 20, 45, 90)[nextInt(4)],
            feelingOff = nextInt(4) == 0,
            avoid = if (nextInt(3) == 0) setOf(Joint.entries[nextInt(Joint.entries.size)]) else emptySet(),
            swaps = swaps,
            starting = if (nextBoolean()) null else StartingEstimates(BaseLift.entries.associateWith { 30.0 + nextInt(200) }),
            block = if (nextBoolean()) null else BlockStatus(1 + nextInt(6), 6, BlockPhase.entries[nextInt(3)]),
        )
    }

    private fun <T> Random.of(l: List<T>) = l[nextInt(l.size)]

    @Test fun everyPlanIsSafe() {
        val r = Random(2512)
        repeat(12_000) { n ->
            Units.lbs = n % 2 == 1
            val profile = CoachProfile(r.of(Goal.entries), r.of(Experience.entries), 1 + r.nextInt(7), r.of(Equipment.entries))
            val history = r.history(wild = n % 3 == 0)
            val o = r.options()
            val plan = ProgressionEngine.generate(profile, library, history, options = o, now = now)
            val where = "lifter $n: $profile $o"
            assertTrue(where, plan.readinessPct in 0..100 && plan.estimatedMinutes in 0..400)
            assertEquals("$where the same exercise twice: ${plan.items.map { it.exercise.name }}", plan.items.size, plan.items.map { it.exercise.id }.toSet().size)
            for (p in plan.items) {
                val ex = p.exercise
                val at = "$where\n${ex.name}: ${p.sets}\n${history[ex.id]}\n${p.reason}"
                assertTrue("equipment $at", profile.equipment.allows(ex.equipType) && profile.equipment.allowsGear(ex.gear))
                assertTrue("avoided $at", ex.stress.none { it in o.avoid })
                assertTrue("sets $at", p.sets.size in 1..8)
                val step = ProgressionEngine.stepOf(ex)
                val past = history[ex.id].orEmpty().filter { it.sets.isNotEmpty() }.sortedByDescending { it.timestamp }
                val top = past.firstOrNull()?.sets?.maxOf { it.weightKg } ?: 0.0
                for (s in p.sets) {
                    assertTrue("reps $at", s.reps in 1..(if (ex.timed) 90 else maxOf(25, (past.firstOrNull()?.sets?.maxOf { it.reps } ?: 0) + 1)))
                    assertTrue("rir $at", s.rir in 0..6)
                    val w = s.weightKg ?: continue
                    assertTrue("number $at", w.isFinite() && w >= 0.0)
                    if (top > 0 && !ex.timed) {
                        // Never a big jump: about 10%, or one step for light weights; a planned test week's one heavy set may reach 20%.
                        val best = past.take(3).maxOf { x -> x.sets.maxOf { it.weightKg } }
                        val limit = if (o.block?.phase == BlockPhase.TEST && s.reps == 3) maxOf(best * 1.2, best + step) + step / 2 else top + ProgressionEngine.maxJump(top, step) + step / 2
                        assertTrue("jump to $w from $top (limit $limit) $at", w <= limit + 1e-6)
                    }
                }
            }
        }
    }

    @Test fun afterALongBreak_nothingIsHeavierThanBefore() {
        val r = Random(99)
        repeat(3_000) { n ->
            Units.lbs = n % 2 == 1
            val gap = 28 + r.nextInt(200)
            val history = r.history(wild = false).mapValues { (_, l) -> l.map { it.copy(timestamp = it.timestamp - gap * day) } }
            if (history.values.flatten().map { it.timestamp }.distinct().size < 3) return@repeat
            for (phase in BlockPhase.entries) {
                val plan = ProgressionEngine.generate(CoachProfile(Goal.STRENGTH, Experience.ADVANCED, 3, Equipment.FULL_GYM), library, history, options = SessionOptions(block = BlockStatus(6, 6, phase)), now = now)
                for (p in plan.items) {
                    val top = history[p.exercise.id]?.maxByOrNull { it.timestamp }?.sets?.maxOf { it.weightKg } ?: continue
                    val step = ProgressionEngine.stepOf(p.exercise)
                    for (s in p.sets) assertTrue("$phase after $gap days: ${p.exercise.name} $top -> ${s.weightKg} ${p.reason}", (s.weightKg ?: 0.0) <= maxOf(top, step) + (if (Units.lbs) step / 2 else 0.0) + 1e-6)
                }
            }
        }
    }

    @Test fun nextSetSuggestion_staysNearWhatWasLifted() {
        val r = Random(5)
        repeat(60_000) {
            val step = r.of(listOf(1.0, 2.0, 2.5, 5 * Units.KG_PER_LB))
            val lifted = r.nextInt(120) * step
            val finding = r.nextBoolean()
            val w = InSession.nextWeight(lifted, r.nextInt(40) - 1, if (r.nextBoolean()) null else r.nextInt(12), r.nextInt(25), r.nextInt(5), r.nextInt(120) * step, step, finding) ?: return@repeat
            assertTrue("$lifted -> $w", w.isFinite() && w >= 0 && w <= lifted * (if (finding) 1.3 else 1.1) + 0.01)
        }
    }

    @Test fun junkFiles_neverCrashTheImport() {
        val r = Random(31)
        val good = "title,start_time,end_time,exercise_title,set_index,weight_kg,reps,rpe\nPush,\"1 Dec 2026, 10:00\",\"1 Dec 2026, 11:00\",Bench Press (Barbell),0,80,8,8\n"
        val bits = listOf(",", "\"", "\n", "\r", "\u0000", "=1+1", "-1", "1e999", "NaN", "Infinity", "99999999999999999999", "\u202E", "\uD83D", "😀", "2026-13-45 99:99", "'; DROP TABLE", "\t", ";", "")
        repeat(20_000) {
            val b = StringBuilder(if (r.nextInt(4) == 0) "" else good)
            repeat(r.nextInt(30)) { val at = if (b.isEmpty()) 0 else r.nextInt(b.length); if (r.nextBoolean() || b.isEmpty()) b.insert(at, r.of(bits)) else b.deleteCharAt(at) }
            if (it % 2 == 0) {
                // A well-formed file with one or two impossible values in it.
                val cells = mutableListOf("Push", "\"1 Dec 2026, 10:00\"", "\"1 Dec 2026, 11:00\"", "Bench Press (Barbell)", "0", "80", "8", "8", "1h 5m")
                repeat(1 + r.nextInt(2)) { cells[r.nextInt(cells.size)] = r.of(listOf("1e999", "-1e999", "NaN", "-5", "1e18", "9223372036854775807", "99999999999999999999h", "9223372036854775807m", "2147483648", "0x10", "", "٣", "1/1/0001 00:00")) }
                b.setLength(0); b.append("title,start_time,end_time,exercise_title,set_index,weight_kg,reps,rpe,duration\n").append(cells.joinToString(",")).append("\n")
            }
            try {
                for (w in CsvImport.parse(b.toString(), ZoneOffset.UTC).workouts) for (s in w.sets) assertTrue(b.toString(), s.weight.isFinite() && s.weight >= 0 && s.reps >= 0)
            } catch (_: CsvImport.ImportError) { /* the app says the file isn't right */ }
        }
    }
}
