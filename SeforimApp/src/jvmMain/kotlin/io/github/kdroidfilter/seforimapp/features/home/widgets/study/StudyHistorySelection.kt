package io.github.kdroidfilter.seforimapp.features.home.widgets.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kdroidfilter.seforimapp.core.study.DayOutcome
import io.github.kdroidfilter.seforimapp.core.study.DayReport
import io.github.kdroidfilter.seforimapp.core.study.daysBetween
import io.github.kdroidfilter.seforimapp.features.home.widgets.HoverBox
import io.github.kdroidfilter.seforimapp.features.home.widgets.rememberAccentColor
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Text
import java.time.LocalDate

// Pardes (the history's upgrade): many days of a plan's history chosen at once, one by one or a range from one to another,
// to be reported or paused together. What the window shows of it is StudyHistory.kt's rows; the bar of actions is here.

/** The days chosen in a plan's history, and whether a range is being chosen: its first day is [anchor] until its last is picked. */
@Stable
internal class HistorySelection {
    /** Whether the rows can be chosen. */
    var active by mutableStateOf(false)
        private set

    /** The days chosen. */
    var days by mutableStateOf(emptySet<LocalDate>())
        private set

    /** Whether the next day picked ends a range that started at [anchor]. */
    var ranging by mutableStateOf(false)
        private set

    private var anchor: LocalDate? = null

    /** Starts or ends choosing; ending forgets what was chosen. */
    fun toggle() {
        active = !active
        if (!active) clear()
    }

    /** Forgets the days chosen and the range begun. */
    fun clear() {
        days = emptySet()
        ranging = false
        anchor = null
    }

    /** Starts choosing a range: the next day picked begins it, the one after ends it. */
    fun startRange() {
        ranging = !ranging
        anchor = null
    }

    /** Chooses every day of [listed]. */
    fun all(listed: List<LocalDate>) {
        days = listed.toSet()
        ranging = false
        anchor = null
    }

    /** [day] picked among the [listed] days: chosen or let go, or, while choosing a range, its first or its last. */
    fun pick(
        day: LocalDate,
        listed: List<LocalDate>,
    ) {
        val first = anchor
        when {
            !ranging -> days = if (day in days) days - day else days + day
            first == null -> {
                anchor = day
                days = days + day
            }
            else -> {
                days = days + daysBetween(listed, first, day)
                anchor = null
                ranging = false
            }
        }
    }
}

/** The days of [rows] chosen that can be reported, or paused: a day of study, not a rest day or a paused one. */
internal fun reportableDays(
    rows: List<HistoryDay>,
    chosen: Set<LocalDate>,
): List<LocalDate> = rows.filter { it.day in chosen && it.outcome != DayOutcome.REST && it.outcome != DayOutcome.PAUSED }.map { it.day }

/** The days of [rows] that are paused and can be taken out of it. */
internal fun pausedDays(
    rows: List<HistoryDay>,
    chosen: Set<LocalDate>,
): List<LocalDate> = rows.filter { it.day in chosen && it.outcome == DayOutcome.PAUSED }.map { it.day }

/** The buttons for choosing: begin or end, all of the list, a range, none. */
@Composable
internal fun SelectionTools(
    selection: HistorySelection,
    listed: List<LocalDate>,
) {
    val accent = rememberAccentColor(JewelTheme.isDark)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        ToolText(if (selection.active) "סיום בחירה" else "בחירת ימים", accent, "study-select") { selection.toggle() }
        if (selection.active) {
            ToolText("כל הרשימה", accent, "study-select-all") { selection.all(listed) }
            val range = if (selection.ranging) "בוחרים טווח: ראשון ואחרון" else "טווח"
            ToolText(range, accent, "study-select-range") { selection.startRange() }
            ToolText("נקה", accent, "study-select-clear") { selection.clear() }
        }
    }
}

/** What can be done with the days chosen: report them, take the reports back, pause them or take them out of a pause. */
@Composable
internal fun SelectionBar(
    count: Int,
    onReport: (DayReport?) -> Unit,
    onPause: (Boolean) -> Unit,
) {
    val accent = rememberAccentColor(JewelTheme.isDark)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("נבחרו $count", fontSize = 12.sp, color = JewelTheme.globalColors.text.info)
        ToolText("הושלם", accent, "study-group-done") { onReport(DayReport.DONE) }
        ToolText("חלקית", accent, "study-group-partial") { onReport(DayReport.PARTIAL) }
        ToolText("לא הושלם", accent, "study-group-missed") { onReport(DayReport.NOT_DONE) }
        ToolText("בטל דיווח", accent, "study-group-clear") { onReport(null) }
        ToolText("השהה", accent, "study-group-pause") { onPause(true) }
        ToolText("בטל השהיה", accent, "study-group-resume") { onPause(false) }
    }
}

@Composable
private fun ToolText(
    text: String,
    color: Color,
    tag: String,
    onClick: () -> Unit,
) {
    HoverBox(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Text(text, fontSize = 12.sp, color = color, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    }
}
