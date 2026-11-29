package io.github.kdroidfilter.seforimapp.features.home.widgets.study

import io.github.kdroidfilter.seforimapp.core.study.DayOutcome
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The days chosen in a plan's history, and which of them can be reported or paused. */
class StudyHistorySelectionTest {
    private val first = LocalDate.of(2026, 11, 1)
    private val listed = (0L..5L).map { first.plusDays(it) }

    @Test
    fun `a day picked is chosen and picked again let go`() {
        val selection = HistorySelection()
        selection.pick(listed[2], listed)
        selection.pick(listed[4], listed)
        assertEquals(setOf(listed[2], listed[4]), selection.days)
        selection.pick(listed[2], listed)
        assertEquals(setOf(listed[4]), selection.days)
    }

    @Test
    fun `a range runs from the first day picked to the last, whichever comes first`() {
        val selection = HistorySelection()
        selection.startRange()
        assertTrue(selection.ranging)
        selection.pick(listed[3], listed)
        selection.pick(listed[1], listed)
        assertEquals(listed.subList(1, 4).toSet(), selection.days)
        assertFalse(selection.ranging)
    }

    @Test
    fun `all of the list is chosen at once, and ending the choice forgets it`() {
        val selection = HistorySelection()
        selection.toggle()
        selection.all(listed)
        assertEquals(listed.toSet(), selection.days)
        selection.toggle()
        assertEquals(emptySet(), selection.days)
        assertFalse(selection.active)
    }

    @Test
    fun `only the days of study can be reported or paused, and the paused ones taken out`() {
        fun day(
            index: Int,
            outcome: DayOutcome,
        ) = HistoryDay(CalendarDay(listed[index], true, outcome == DayOutcome.PAUSED, 1, 0, 0), null, outcome)
        val rows = listOf(day(0, DayOutcome.DONE), day(1, DayOutcome.REST), day(2, DayOutcome.PAUSED), day(3, DayOutcome.MISSED))
        val chosen = listed.take(4).toSet()
        assertEquals(listOf(listed[0], listed[3]), reportableDays(rows, chosen))
        assertEquals(listOf(listed[2]), pausedDays(rows, chosen))
        assertEquals(listOf(listed[3]), reportableDays(rows, setOf(listed[3], listed[5])))
    }
}
