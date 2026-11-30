package io.github.kdroidfilter.seforimapp.features.home.widgets.study

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar
import io.github.kdroidfilter.seforimapp.core.study.DayOutcome
import io.github.kdroidfilter.seforimapp.core.study.DayReport
import io.github.kdroidfilter.seforimapp.core.study.HistoryFilter
import io.github.kdroidfilter.seforimapp.core.study.StudyPlanStore
import io.github.kdroidfilter.seforimapp.core.study.shownReport
import io.github.kdroidfilter.seforimapp.features.home.widgets.luach.hebrewFormatter
import io.github.kdroidfilter.seforimapp.features.home.widgets.rememberAccentColor
import io.github.santimattius.structured.annotations.StructuredScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.IconButton
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.component.TextField
import org.jetbrains.jewel.ui.icon.IconKey
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

// Pardes (the history's upgrade): the views of a plan's history (HistoryView), and what is done with the days chosen. Each shows
// the days as marks; a click chooses a day (Shift a range, Ctrl one more), and the mark of a day goes round as the card's box does.

/** What a day's row reports when its mark is shown: a day of study that is not paused. */
private fun HistoryDay.reportable() = outcome != DayOutcome.REST && outcome != DayOutcome.PAUSED

/** The days in blocks by Hebrew month, the latest first, each day on a line: its mark, its date, its part, and a sign of a note. */
@Composable
internal fun MonthBlocks(
    context: HistoryContext,
    rows: List<HistoryDay>,
) {
    val info = JewelTheme.globalColors.text.info
    val blocks = remember(rows, context.inIsrael, context.thisYear) { monthBlocks(rows, context.inIsrael, context.thisYear) }
    if (blocks.isEmpty()) {
        Text("אין ימים כאלה", fontSize = 12.sp, color = info, modifier = Modifier.padding(vertical = 8.dp))
        return
    }
    LazyColumn(Modifier.fillMaxHeight().fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(blocks, key = { it.label }) { block ->
            Column(Modifier.fillMaxWidth().block(info, PaddingValues(horizontal = 10.dp, vertical = 8.dp))) {
                val head = Modifier.padding(bottom = 4.dp)
                Text(block.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = info, modifier = head)
                block.rows.forEach { row -> DayLine(context, row) }
            }
        }
    }
}

/** A month of the history: its name by the luach (the year when it is not this one) and the days in it. */
private class MonthBlock(
    val label: String,
    val rows: List<HistoryDay>,
)

// [rows] (the latest first) grouped by the Hebrew month they are in, in the order they come
private fun monthBlocks(
    rows: List<HistoryDay>,
    inIsrael: Boolean,
    thisYear: Long,
): List<MonthBlock> =
    rows
        .groupBy { row ->
            val date = JewishCalendar(row.day.toKotlinLocalDate(), inIsrael)
            val year = if (date.jewishYear.toLong() != thisYear) " ${hebrewFormatter.formatHebrewNumber(date.jewishYear.toInt())}" else ""
            hebrewFormatter.formatMonth(date) + year
        }.map { (label, days) -> MonthBlock(label, days) }

@Composable
private fun DayLine(
    context: HistoryContext,
    row: HistoryDay,
) {
    val info = JewelTheme.globalColors.text.info
    val accent = rememberAccentColor(JewelTheme.isDark)
    val chosen = row.day in context.selection.days
    val mode = context.plan.plan.trackingOn(row.day)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (chosen) accent.copy(alpha = 0.18f) else Color.Transparent)
            .handClickable { context.onPick(row.day) }
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .testTag("study-day-${row.day}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            when {
                row.reportable() ->
                    DayMark(shownReport(row.report, mode), Modifier.testTag("study-mark-${row.day}"), onClick = { context.onMark(row) })
                row.outcome == DayOutcome.PAUSED -> Icon(AllIconsKeys.Actions.Pause, null, tint = info, modifier = Modifier.size(12.dp))
            }
        }
        val date = Modifier.padding(horizontal = 8.dp).width(52.dp)
        Text(dayLabel(row.day, context.inIsrael), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = date)
        PartText(partOfRow(context.plan, row), Modifier.weight(1f))
        if (row.day in context.plan.notes) NoteIcon(accent)
    }
}

/** A calendar a month at a time: each day a square coloured by what it was, its Hebrew day in it; a day out of the filter is faint. */
@Composable
internal fun CalendarView(
    context: HistoryContext,
    rows: List<HistoryDay>,
    filter: HistoryFilter,
) {
    val info = JewelTheme.globalColors.text.info
    val byDay = remember(rows) { rows.associateBy { it.day } }
    var month by remember(rows.isEmpty()) { mutableStateOf(YearMonth.from(rows.firstOrNull()?.day ?: LocalDate.now())) }
    val first = month.atDay(1)
    // Sunday is the first column: the Hebrew week
    val lead = first.dayOfWeek.value % 7
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Chevron(toRight = true, tint = info) { month = month.minusMonths(1) }
            Text(
                month.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("he")) + " " + month.year,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Chevron(toRight = false, tint = info) { month = month.plusMonths(1) }
        }
        Row(Modifier.fillMaxWidth()) {
            (0..6).forEach {
                Text(weekdayLetter(DayOfWeek.of(if (it == 0) 7 else it)), fontSize = 11.sp, color = info, modifier = Modifier.weight(1f))
            }
        }
        val cells = lead + month.lengthOfMonth()
        (0 until (cells + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0..6).forEach { column ->
                    val n = week * 7 + column - lead + 1
                    Box(Modifier.weight(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..month.lengthOfMonth()) CalendarCell(context, month.atDay(n), byDay[month.atDay(n)], filter)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(
    context: HistoryContext,
    day: LocalDate,
    row: HistoryDay?,
    filter: HistoryFilter,
) {
    val info = JewelTheme.globalColors.text.info
    val numeral = hebrewFormatter.formatHebrewNumber(JewishCalendar(day.toKotlinLocalDate(), context.inIsrael).jewishDayOfMonth)
    if (row == null || row.outcome == DayOutcome.REST) {
        Text(numeral, fontSize = 11.sp, color = info.copy(alpha = 0.5f))
        return
    }
    val inFilter = filter.matches(row.outcome)
    DayDot(
        outcome = row.outcome,
        size = 34.dp,
        selected = day in context.selection.days,
        onClick = { context.onPick(day) },
        modifier = Modifier.alpha(if (inFilter) 1f else 0.3f).testTag("study-cell-$day"),
    ) {
        val onFill = if (row.outcome == DayOutcome.DONE) Color.White else JewelTheme.globalColors.text.normal
        Text(numeral, fontSize = 12.sp, color = onFill)
        if (day in context.plan.notes) Box(Modifier.size(4.dp).background(onFill, RoundedCornerShape(2.dp)).align(Alignment.TopEnd))
    }
}

@Composable
private fun Chevron(
    toRight: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).handClickable(onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(12.dp)) {
            val x = if (toRight) size.width * 0.35f else size.width * 0.65f
            val tip = if (toRight) size.width * 0.7f else size.width * 0.3f
            val stroke = 1.6.dp.toPx()
            val middle = Offset(tip, size.height * 0.5f)
            drawLine(tint, Offset(x, size.height * 0.15f), middle, stroke)
            drawLine(tint, middle, Offset(x, size.height * 0.85f), stroke)
        }
    }
}

/** A block for each book of the plan: its name, how far it has come, and a square for each day that went through it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BooksView(
    context: HistoryContext,
    rows: List<HistoryDay>,
) {
    val plan = context.plan
    val info = JewelTheme.globalColors.text.info
    val accent = rememberAccentColor(JewelTheme.isDark)
    val progress = remember(plan) { bookProgress(plan.units, plan.startIndex, plan.unitsBefore, plan.plan.restart) }
    val titles = remember(plan.plan) { plan.plan.books.associate { it.id to it.title } }
    val daysByBook = remember(rows) { rows.filter { it.reportable() }.groupBy { rowUnits(plan, it).firstOrNull()?.bookId } }
    LazyColumn(Modifier.fillMaxHeight().fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(progress, key = { it.bookId }) { book ->
            Column(Modifier.fillMaxWidth().block(info)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        titles[book.bookId] ?: plan.book?.title ?: plan.plan.bookTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${book.done}/${book.total}", fontSize = 12.sp, color = info)
                }
                val share = if (book.total == 0) 0f else book.done / book.total.toFloat()
                val track = Modifier.padding(vertical = 6.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                Box(track.background(info.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(accent))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    daysByBook[book.bookId].orEmpty().asReversed().forEach { row ->
                        val chosen = row.day in context.selection.days
                        DayDot(row.outcome, size = 18.dp, selected = chosen, onClick = { context.onPick(row.day) })
                    }
                }
            }
        }
    }
}

/**
 * The one day chosen: its mark (going round), its date and part, a button to pause it or take it out of a pause, and a note, kept
 * with its button, and when the day is let go of.
 */
@Composable
internal fun DayDetail(
    context: HistoryContext,
    row: HistoryDay,
    store: StudyPlanStore,
    @StructuredScope scope: CoroutineScope,
) {
    val info = JewelTheme.globalColors.text.info
    val accent = rememberAccentColor(JewelTheme.isDark)
    val id = context.plan.plan.id
    val saved = context.plan.notes[row.day].orEmpty()
    val note = remember(row.day) { TextFieldState(saved) }
    // A note typed and not kept is kept when another day is chosen or the window closes
    DisposableEffect(row.day) {
        onDispose { if (note.text.toString().trim() != saved) scope.launch { store.setNote(id, row.day, note.text.toString()) } }
    }
    Spacer(Modifier.height(6.dp))
    Column(Modifier.fillMaxWidth().block(info), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (row.reportable()) DayMark(shownReport(row.report, context.plan.plan.trackingOn(row.day)), onClick = { context.onMark(row) })
            Text(dayLabel(row.day, context.inIsrael), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            PartText(partOfRow(context.plan, row), Modifier.weight(1f))
            if (row.outcome != DayOutcome.REST) {
                val paused = row.outcome == DayOutcome.PAUSED
                val icon = if (paused) AllIconsKeys.Actions.Execute else AllIconsKeys.Actions.Pause
                SmallIcon(icon, info, "study-pause-${row.day}") { scope.launch { store.setDaysPaused(id, listOf(row.day), !paused) } }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NoteIcon(accent)
            TextField(note, Modifier.weight(1f).testTag("study-note"), placeholder = { Text("הערה") })
            SmallIcon(AllIconsKeys.Actions.Checked, accent, "study-note-save") {
                scope.launch { store.setNote(id, row.day, note.text.toString()) }
            }
        }
    }
}

/** What can be done with the days chosen: the marks they all take, one pause or the end of it, and to let them go. */
@Composable
internal fun SelectionBar(
    count: Int,
    onReport: (DayReport?) -> Unit,
    onPause: (Boolean) -> Unit,
    onClear: () -> Unit,
) {
    val info = JewelTheme.globalColors.text.info
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier.fillMaxWidth().block(info, PaddingValues(horizontal = 10.dp, vertical = 8.dp)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$count", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("study-selected"))
        DayMark(DayReport.DONE, onClick = { onReport(DayReport.DONE) }, modifier = Modifier.testTag("study-group-done"))
        DayMark(DayReport.PARTIAL, onClick = { onReport(DayReport.PARTIAL) }, modifier = Modifier.testTag("study-group-partial"))
        DayMark(DayReport.NOT_DONE, onClick = { onReport(DayReport.NOT_DONE) }, modifier = Modifier.testTag("study-group-missed"))
        SmallIcon(AllIconsKeys.Actions.Pause, info, "study-group-pause") { onPause(true) }
        SmallIcon(AllIconsKeys.Actions.Execute, info, "study-group-resume") { onPause(false) }
        Spacer(Modifier.weight(1f))
        val cross = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).handClickable(onClear).testTag("study-group-clear")
        Box(cross, contentAlignment = Alignment.Center) { CrossIcon(info) }
    }
}

/** A soft block: rounded, a little darker than the page, with [padding] inside. */
private fun Modifier.block(
    tint: Color,
    padding: PaddingValues = PaddingValues(10.dp),
): Modifier = clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.07f)).padding(padding)

/** A small icon button of the history's bar and detail. */
@Composable
private fun SmallIcon(
    icon: IconKey,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(22.dp).testTag(tag)) { Icon(icon, null, tint = tint) }
}

/** A day's part by headings, one line, faint. */
@Composable
private fun PartText(
    part: String?,
    modifier: Modifier,
) {
    val info = JewelTheme.globalColors.text.info
    Text(part.orEmpty(), fontSize = 12.sp, color = info, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}
