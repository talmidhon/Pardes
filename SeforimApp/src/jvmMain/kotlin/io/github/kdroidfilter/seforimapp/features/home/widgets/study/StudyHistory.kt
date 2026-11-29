package io.github.kdroidfilter.seforimapp.features.home.widgets.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar
import io.github.kdroidfilter.seforimapp.core.coroutines.runSuspendCatching
import io.github.kdroidfilter.seforimapp.core.study.DayOutcome
import io.github.kdroidfilter.seforimapp.core.study.DayReport
import io.github.kdroidfilter.seforimapp.core.study.HistoryFilter
import io.github.kdroidfilter.seforimapp.core.study.StudyPlan
import io.github.kdroidfilter.seforimapp.core.study.StudyStats
import io.github.kdroidfilter.seforimapp.core.study.TrackingMode
import io.github.kdroidfilter.seforimapp.features.home.widgets.HomeWidgetsState
import io.github.kdroidfilter.seforimapp.features.home.widgets.luach.hebrewFormatter
import io.github.kdroidfilter.seforimapp.features.home.widgets.rememberAccentColor
import io.github.kdroidfilter.seforimapp.framework.di.LocalAppGraph
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.Orientation
import org.jetbrains.jewel.ui.component.Checkbox
import org.jetbrains.jewel.ui.component.Divider
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.IconButton
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import java.time.LocalDate

// Pardes (the daily portion's upgrade): a plan's history, day by day, with what was reported for each day, which can be
// corrected, and the statistics the days add up to. In the window the editor's is (EditorWindow). The days are dated as
// the luach dates them, and listed one to a line, all of them or those of one kind (HistoryFilter).

/** [plan]'s history in a window of its own, [onClose] closing it. The plan is read again as it is now, as it changes. */
@Composable
internal fun StudyHistoryWindow(
    plan: StudyPlan,
    state: HomeWidgetsState,
    onClose: () -> Unit,
) {
    val graph = LocalAppGraph.current
    val store = graph.studyPlanStore
    val revision by store.revision.collectAsState()
    val inIsrael = state.inIsrael
    // Up each time the day changes for a plan that changes it at sunset or first light
    val tick = rememberStudyTick(state)
    val shown by produceState<ShownPlan?>(null, revision, plan.id, inIsrael, tick) {
        value =
            runSuspendCatching {
                store.plans().firstOrNull { it.id == plan.id }?.let {
                    val now = state.studyNow(it.dayChange)
                    val clock = state.studyClock(it.dayChange)
                    graph.repository.shownPlan(it, now.toLocalDate(), inIsrael, store.reportsOf(it.id), now, clock, store.stopsOf(it.id))
                }
            }.getOrNull()
    }
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    val selection = remember { HistorySelection() }
    EditorWindow(onClose, title = "היסטוריית ביצוע") {
        val current = shown
        if (current == null) {
            Text("אין עוד מה להציג", color = JewelTheme.globalColors.text.info)
            return@EditorWindow
        }
        Text(current.plan.name.ifEmpty { current.plan.bookTitle }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        val changed = if (current.plan.trackingChanges.isNotEmpty()) " (שונתה במהלך התוכנית)" else ""
        Text(trackingLabel(current.plan.tracking) + changed, fontSize = 12.sp, color = JewelTheme.globalColors.text.info)
        Spacer(Modifier.height(4.dp))
        current.stats?.let { StatsBox(it, current) }
        Spacer(Modifier.height(6.dp))
        // What is listed changes with the filter: the days chosen are forgotten, so none is reported unseen
        FilterChips(filter) {
            filter = it
            selection.clear()
        }
        val rows = historyRows(current, filter)
        val listed = rows.map { it.day }
        SelectionTools(selection, listed)
        if (selection.days.isNotEmpty()) {
            val id = current.plan.id
            SelectionBar(
                count = selection.days.size,
                onReport = { report -> scope.launch { store.setReports(id, reportableDays(rows, selection.days), report) } },
                onPause = { paused ->
                    val days = if (paused) reportableDays(rows, selection.days) else pausedDays(rows, selection.days)
                    scope.launch { store.setDaysPaused(id, days, paused) }
                },
            )
        }
        Spacer(Modifier.height(4.dp))
        Divider(orientation = Orientation.Horizontal)
        if (rows.isEmpty()) {
            Text("אין ימים כאלה", fontSize = 12.sp, color = JewelTheme.globalColors.text.info, modifier = Modifier.padding(vertical = 8.dp))
        }
        val thisYear = JewishCalendar(LocalDate.now().toKotlinLocalDate(), state.inIsrael).jewishYear.toLong()
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(rows, key = { it.day.toEpochDay() }) { row ->
                HistoryRow(
                    plan = current,
                    row = row,
                    date = hebrewDateLabel(row.day, state.inIsrael, thisYear),
                    selection = selection,
                    onPick = { selection.pick(row.day, listed) },
                    onPause = { paused -> scope.launch { store.setDaysPaused(current.plan.id, listOf(row.day), paused) } },
                    onReport = { report -> scope.launch { store.setReport(current.plan.id, markDay(current.plan, row.day), report) } },
                )
            }
        }
    }
}

/**
 * The days the history lists, the latest first: those the plan counted or paused, a part of several days once, on its
 * first day; with a [filter] only those it matches.
 */
internal fun historyRows(
    plan: ShownPlan,
    filter: HistoryFilter = HistoryFilter.ALL,
): List<HistoryDay> {
    val period = plan.plan.periodDays
    return plan.history
        .filter { it.outcome != DayOutcome.NOT_YET && filter.matches(it.outcome) }
        .filter { period <= 1 || it.day == maxOf(periodStart(plan.plan.firstDay, it.day, period), plan.plan.firstDay) }
        .asReversed()
}

/** How the days are reported, in a few words. */
internal fun trackingLabel(mode: TrackingMode): String =
    when (mode) {
        TrackingMode.POSITIVE -> "שיטת מעקב: מסמנים רק ימים שהושלמו"
        TrackingMode.NEGATIVE -> "שיטת מעקב: מסמנים רק ימים שלא הושלמו"
        TrackingMode.FULL -> "שיטת מעקב: מדווחים בכל יום"
    }

/** The statistics: the days by outcome, the share of the goal kept, the runs, and how far into its content the plan is. */
@Composable
private fun StatsBox(
    stats: StudyStats,
    plan: ShownPlan,
) {
    val info = JewelTheme.globalColors.text.info
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        val unreported = if (stats.unreported > 0) " · לא דווחו ${stats.unreported}" else ""
        Text("הושלמו ${stats.done} · חלקית ${stats.partial} · לא הושלמו ${stats.missed}$unreported", fontSize = 13.sp)
        val rate = stats.ratePercent?.let { "$it%" } ?: "אין עוד נתונים"
        val progress = ((plan.part as? DayPart.Part)?.progress ?: plan.held?.progress)?.let { " · התקדמות בתוכן ${(it * 100).toInt()}%" }
        Text("עמידה ביעד $rate · רצף ${stats.currentStreak} · שיא ${stats.bestStreak}${progress.orEmpty()}", fontSize = 12.sp, color = info)
    }
}

/**
 * One day on one line: its box while days are being chosen, its date, its part, what it was, the buttons to report it
 * again and the one to pause it, or take it out of a pause.
 */
@Suppress("LongParameterList") // the row's data and its three actions
@Composable
private fun HistoryRow(
    plan: ShownPlan,
    row: HistoryDay,
    date: String,
    selection: HistorySelection,
    onPick: () -> Unit,
    onPause: (Boolean) -> Unit,
    onReport: (DayReport?) -> Unit,
) {
    val accent = rememberAccentColor(JewelTheme.isDark)
    val info = JewelTheme.globalColors.text.info
    val reportable = row.outcome != DayOutcome.REST && row.outcome != DayOutcome.PAUSED
    val chosen = row.day in selection.days
    val rowModifier = if (selection.active) Modifier.clickable(onClick = onPick) else Modifier
    Row(rowModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selection.active) {
            Checkbox(
                checked = chosen,
                onCheckedChange = { onPick() },
                modifier = Modifier.padding(end = 6.dp).testTag("study-pick-${row.day}"),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(date, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val goal = if (plan.plan.goalChanges.isNotEmpty()) " · יעד ${row.calendar.goal}" else ""
            val part = partOfRow(plan, row)?.let { "$it · " }.orEmpty()
            Text(part + outcomeLabel(row.outcome) + goal, fontSize = 11.sp, color = info, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("✓" to DayReport.DONE, "½" to DayReport.PARTIAL, "✗" to DayReport.NOT_DONE).forEach { (label, report) ->
                ReportChip(label, row.report == report, accent, reportable, "study-history-${row.day}-${report.code}") {
                    onReport(if (row.report == report) null else report)
                }
            }
            // A pause of this day alone, apart from the plan's own pause
            if (row.outcome != DayOutcome.REST) {
                val paused = row.outcome == DayOutcome.PAUSED
                IconButton(onClick = { onPause(!paused) }, modifier = Modifier.size(22.dp).testTag("study-pause-${row.day}")) {
                    Icon(
                        if (paused) AllIconsKeys.Actions.Execute else AllIconsKeys.Actions.Pause,
                        contentDescription = if (paused) "בטל השהיית היום" else "השהה את היום",
                        tint = info,
                    )
                }
            }
        }
    }
}

/** The filters of the history, one to choose. */
@Composable
private fun FilterChips(
    chosen: HistoryFilter,
    onChoose: (HistoryFilter) -> Unit,
) {
    val accent = rememberAccentColor(JewelTheme.isDark)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        HistoryFilter.entries.forEach { filter ->
            val on = filter == chosen
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) accent else Color.Transparent)
                    .border(1.dp, if (on) accent else JewelTheme.globalColors.borders.normal, RoundedCornerShape(10.dp))
                    .clickable { onChoose(filter) }
                    .testTag("study-filter-${filter.name}"),
            ) {
                Text(
                    filterLabel(filter),
                    fontSize = 12.sp,
                    color = if (on) Color.White else JewelTheme.globalColors.text.normal,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** What a filter lists, in a word or two. */
internal fun filterLabel(filter: HistoryFilter): String =
    when (filter) {
        HistoryFilter.ALL -> "הכול"
        HistoryFilter.DONE -> "הושלמו"
        HistoryFilter.PARTIAL -> "חלקית"
        HistoryFilter.NOT_DONE -> "לא הושלמו"
        HistoryFilter.MISSING -> "חסרים"
    }

/**
 * [day] as the luach dates it, with its weekday: "ג׳ כ״ה חשוון", and the year when it is not [thisYear] (the Hebrew
 * year of today); the civil date follows, short, "29.11".
 */
internal fun hebrewDateLabel(
    day: LocalDate,
    inIsrael: Boolean,
    thisYear: Long,
): String {
    val date = JewishCalendar(day.toKotlinLocalDate(), inIsrael)
    val year = if (date.jewishYear.toLong() != thisYear) " ${hebrewFormatter.formatHebrewNumber(date.jewishYear.toInt())}" else ""
    val hebrew = "${hebrewFormatter.formatHebrewNumber(date.jewishDayOfMonth)} ${hebrewFormatter.formatMonth(date)}$year"
    return "${weekdayLetter(day.dayOfWeek)}׳ $hebrew · ${day.dayOfMonth}.${day.monthValue}"
}

// The part of the day by headings, for a day that had one
private fun partOfRow(
    plan: ShownPlan,
    row: HistoryDay,
): String? {
    val day = row.calendar
    val part = dayPartFrom(plan.startIndex, plan.units.size, day.goal, plan.plan.restart, day.unitsBefore, day.partsBefore + 1, true)
    val label = (part as? DayPart.Part)?.let { partLabel(it.indexes.map { index -> plan.units[index] }) }?.takeIf { row.calendar.studyDay }
    if (!plan.plan.evolving || label == null) return label
    // An evolving plan's day goes on from a unit, as far as the user marked where they stopped
    val stop = plan.stops[row.day]?.let { stopIndex(it, plan.units.size, plan.startIndex, plan.plan.restart) }?.let { plan.units[it] }
    return "מ־$label" + (stop?.let { " עד ${partLabel(listOf(it))}" } ?: "")
}

/** What a day was, in a word. */
internal fun outcomeLabel(outcome: DayOutcome): String =
    when (outcome) {
        DayOutcome.DONE -> "הושלם"
        DayOutcome.PARTIAL -> "הושלם חלקית"
        DayOutcome.MISSED -> "לא הושלם"
        DayOutcome.UNREPORTED -> "לא דווח"
        DayOutcome.PENDING -> "עוד אפשר לדווח"
        DayOutcome.REST -> "אין לימוד"
        DayOutcome.PAUSED -> "התוכנית הייתה מושהית"
        DayOutcome.NOT_YET -> ""
    }
