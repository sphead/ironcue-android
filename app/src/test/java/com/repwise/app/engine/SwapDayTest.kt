package com.repwise.app.engine

import org.junit.Assert.assertTrue
import org.junit.Test

class SwapDayTest {
    private val program = ProgramCatalog.all.first { p -> p.dayOptions.any { p.rotation(it).distinct().size >= 3 } }
    private val perWeek = program.dayOptions.first { program.rotation(it).distinct().size >= 3 }
    private fun active(done: Int) = ProgramCatalog.start(program, perWeek, 0).copy(completed = done)
    private fun title(a: ActiveProgram) = ProgramCatalog.progress(program, a).day.title

    @Test fun swapDoesTheLaterDayToday_andMovesTodayLater() {
        val a = active(0)
        val days = ProgramCatalog.weekDays(program, a)
        assertTrue(days[0].state == WeekDayEntry.State.TODAY && days[1].state == WeekDayEntry.State.LATER)
        val target = days.first { it.position > 0 && it.day.title != days[0].day.title }
        val s = ProgramCatalog.swapToday(program, a, target.position)!!
        assertTrue("today is the picked day", title(s) == target.day.title)
        val after = ProgramCatalog.weekDays(program, s)
        assertTrue("skipped day moved to the picked slot", after[target.position].day.title == days[0].day.title)
        // Nothing lost: the week has the same days.
        assertTrue(after.map { it.day.title }.sorted() == days.map { it.day.title }.sorted())
    }

    @Test fun swapBackUndoes() {
        val a = active(0)
        val s = ProgramCatalog.swapToday(program, a, 1)!!
        val back = ProgramCatalog.swapToday(program, s, 1)!!
        assertTrue(ProgramCatalog.weekDays(program, back).map { it.day.title } == ProgramCatalog.weekDays(program, a).map { it.day.title })
    }

    @Test fun onlyLaterDaysThisWeek() {
        val a = active(1)
        assertTrue(ProgramCatalog.swapToday(program, a, 0) == null)
        assertTrue(ProgramCatalog.swapToday(program, a, 1) == null)
        assertTrue(ProgramCatalog.swapToday(program, a, perWeek) == null)
        assertTrue(ProgramCatalog.swapToday(program, a, -3) == null)
        assertTrue(ProgramCatalog.weekDays(program, a)[0].state == WeekDayEntry.State.DONE)
    }

    @Test fun swapOnlyAppliesToItsWeek() {
        val a = active(0)
        val s = ProgramCatalog.swapToday(program, a, 1)!!
        val nextWeek = s.copy(completed = perWeek)
        assertTrue(title(nextWeek) == title(active(perWeek)))
    }

    @Test fun brokenSavedOrderIsIgnored() {
        val a = active(0).copy(swapWeek = 0, swapOrder = listOf(0, 0, 5))
        assertTrue(title(a) == title(active(0)))
    }

    @Test fun suggestsFresherDayWhenTodaysMusclesAreTired() {
        val recent = mapOf("chest" to 14, "back" to 2, "legs" to 0)
        val s = ProgramCatalog.suggestSwap(setOf("chest", "shoulders"), listOf(1 to setOf("back"), 2 to setOf("legs")), recent)
        assertTrue(s != null && s.position == 2 && s.group == "chest" && s.sets == 14)
        assertTrue(ProgramCatalog.suggestSwap(setOf("chest"), listOf(1 to setOf("back")), mapOf("chest" to 6)) == null)
        assertTrue(ProgramCatalog.suggestSwap(setOf("chest"), listOf(1 to setOf("chest")), recent) == null)
        assertTrue(ProgramCatalog.suggestSwap(setOf("chest"), emptyList<Pair<Int, Set<String>>>(), recent) == null)
    }
}
