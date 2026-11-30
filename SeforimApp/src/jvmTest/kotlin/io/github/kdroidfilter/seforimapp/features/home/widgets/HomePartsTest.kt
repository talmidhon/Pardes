package io.github.kdroidfilter.seforimapp.features.home.widgets

import io.github.kdroidfilter.seforimapp.testAppSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Home's search bar and book shortcuts: above the widgets as they were, or on the grid like a widget. */
class HomePartsTest {
    @Test
    fun `the default layout and a layout saved before have neither part, so they stay above the widgets`() {
        assertTrue(decodeLayout(null).none { it.widget.id in HOME_PART_IDS })
        val saved = decodeLayout(encodeLayout(homeWidgets))
        assertEquals(homeWidgets, saved)
        assertTrue(saved.none { it.widget.id in HOME_PART_IDS })
    }

    @Test
    fun `a part on the grid is saved and read back with its area`() {
        val layout = homeWidgets.map { it.copy(cell = it.cell.at(it.cell.x, it.cell.y + 3)) } +
            WidgetPlacement(ShortcutsWidget, CellRect(0, 0, 20, 1)) +
            WidgetPlacement(SearchBarWidget, CellRect(4, 1, 12, 2))
        val read = decodeLayout(encodeLayout(layout))
        assertEquals(CellRect(0, 0, 20, 1), read.first { it.widget.id == "home_shortcuts" }.cell)
        assertEquals(CellRect(4, 1, 12, 2), read.first { it.widget.id == "search_bar" }.cell)
    }

    @Test
    fun `a part is added to the grid as a widget is, and removed back above the widgets`() {
        val appSettings = testAppSettings()
        val layout = HomeWidgetsLayout(appSettings)
        appSettings.setHomeWidgetsLayout(encodeLayout(homeWidgets))
        layout.add(SearchBarWidget)
        assertTrue(layout.current().any { it.widget.id == "search_bar" })
        assertTrue(layout.current().none { it.widget.id == "home_shortcuts" })
        layout.remove(SearchBarWidget)
        assertTrue(layout.current().none { it.widget.id in HOME_PART_IDS })
    }

    @Test
    fun `the parts' areas are within their limits on the grid, whatever the width`() {
        val pitch = CellPitch(MAX_GRID_WIDTH)
        for (part in listOf(SearchBarWidget, ShortcutsWidget)) {
            val area = part.clamp(CellRect(0, 0, part.defaultSpan.w, part.defaultSpan.h), pitch)
            assertTrue(area.w >= part.minSpan.w && area.right <= HOME_GRID_COLUMNS, part.id)
            assertTrue(area.h >= part.minRows(area.w, pitch), part.id)
        }
    }

    @Test
    fun `the shortcuts wrap to as many lines as the width asks, and are one row tall across the full grid`() {
        // Seven buttons of at most 130 dp, 8 dp apart, in a row padded 12 dp each side
        assertEquals(1, shortcutLines(1000f))
        assertEquals(2, shortcutLines(600f))
        assertEquals(7, shortcutLines(100f))
        assertEquals(58f, shortcutsHeight(1000f))
        assertTrue(shortcutsHeight(500f) > shortcutsHeight(1000f))
        // A full-width default is a single row, as the row above the widgets is
        assertEquals(1, ShortcutsWidget.minRows(HOME_GRID_COLUMNS, CellPitch(MAX_GRID_WIDTH)))
        assertFalse(ShortcutsWidget.minRows(8, CellPitch(MAX_GRID_WIDTH)) < 2)
    }
}
