package io.github.kdroidfilter.seforimapp.features.home.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kdroidfilter.seforimapp.features.bookcontent.BookContentEvent
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.components.CatalogRow
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.views.HomeSearchCallbacks
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.views.UnifiedSearchBar
import io.github.kdroidfilter.seforimapp.features.search.NextSearchModeSwitch
import io.github.kdroidfilter.seforimapp.features.search.SearchHomeUiState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Text
import seforimapp.seforimapp.generated.resources.Res
import seforimapp.seforimapp.generated.resources.home_widget_name_search_bar
import seforimapp.seforimapp.generated.resources.home_widget_name_shortcuts
import java.util.WeakHashMap
import kotlin.math.ceil

// Pardes (the history's upgrade, request 9): the Home's search bar and its book shortcuts (תנ"ך, משנה…) can be placed on the
// widgets' grid, moved, resized and put back as the widgets are. While one is not on the grid, it is where it always was, above
// the widgets, so the Home as it is by default, and any layout saved before, look as they did. On the grid it is a widget of
// the layout like the others (HomeWidgetsLayout: saved, moved, resized, removed); removed, it is above the widgets again.

/** What the Home page gives the parts that are not cards: the search bar's state and its callbacks, and the shortcuts' event. */
internal class HomeParts(
    val searchUi: SearchHomeUiState,
    val searchCallbacks: HomeSearchCallbacks,
    val onEvent: (BookContentEvent) -> Unit,
)

// What each Home (a window's) gives them: Home's state is Zayit's, so it is kept here, as the study plan being edited is
private val partsOf = WeakHashMap<HomeWidgetsState, MutableState<HomeParts?>>()

internal val HomeWidgetsState.homeParts: MutableState<HomeParts?> get() = partsOf.getOrPut(this) { mutableStateOf(null) }

/** The ids of the widgets that are parts of the page, not cards: they are above the widgets until put on the grid. */
internal val HOME_PART_IDS = setOf("search_bar", "home_shortcuts")

/** The search bar, on the grid: its width as the page's, at most 600 dp, scrolling inside its area if what it holds (the scopes chosen) is taller. */
internal object SearchBarWidget : HomeWidget {
    override val id = "search_bar"
    override val title = Res.string.home_widget_name_search_bar
    override val defaultSpan = CellSpan(12, 2)
    override val minSpan = CellSpan(8, 2)
    override val maxSpan = CellSpan(HOME_GRID_COLUMNS, 3)

    @Composable
    override fun Content(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) {
        val parts = state.homeParts.value ?: return
        Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = SEARCH_MAX_WIDTH).fillMaxWidth()) {
                UnifiedSearchBar(
                    searchUi = parts.searchUi,
                    searchCallbacks = parts.searchCallbacks,
                    trailing = { NextSearchModeSwitch() },
                )
            }
        }
    }

    @Composable
    override fun Preview(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) = PartPreview(title, modifier)
}

/** The book shortcuts, on the grid: as tall as their buttons need at the width they are given (they wrap). */
internal object ShortcutsWidget : HomeWidget {
    override val id = "home_shortcuts"
    override val title = Res.string.home_widget_name_shortcuts
    override val defaultSpan = CellSpan(HOME_GRID_COLUMNS, 1)
    override val minSpan = CellSpan(8, 1)
    override val maxSpan = CellSpan(HOME_GRID_COLUMNS, 3)

    override fun heightAt(width: Dp): Dp = shortcutsHeight(width.value).dp

    @Composable
    override fun Content(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) {
        val parts = state.homeParts.value ?: return
        Box(modifier.fillMaxSize()) { CatalogRow(onEvent = parts.onEvent) }
    }

    @Composable
    override fun Preview(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) = PartPreview(title, modifier)
}

/** What a part is in the gallery: its name, as a card, not the live bar (which would take the page's focus). */
@Composable
private fun PartPreview(
    title: StringResource,
    modifier: Modifier,
) {
    PanelCard(modifier.fillMaxSize()) {
        Text(stringResource(title), modifier = Modifier.align(Alignment.Center))
    }
}

private val SEARCH_MAX_WIDTH = 600.dp

// CatalogRow: seven buttons at most 130 dp wide, 8 dp apart, in a row padded 12 dp, wrapping
private const val SHORTCUT_COUNT = 7
private const val SHORTCUT_WIDTH = 130f
private const val SHORTCUT_GAP = 8f
private const val SHORTCUT_PADDING = 12f
private const val SHORTCUT_HEIGHT = 34f

/** How many lines the shortcuts wrap to in [width] dp, counting each button as wide as it can be. */
internal fun shortcutLines(width: Float): Int {
    val perLine = ((width - 2 * SHORTCUT_PADDING + SHORTCUT_GAP) / (SHORTCUT_WIDTH + SHORTCUT_GAP)).toInt().coerceAtLeast(1)
    return ceil(SHORTCUT_COUNT / perLine.toFloat()).toInt()
}

/** The height in dp the shortcuts need at [width] dp: their lines and gaps, and the padding above and below. */
internal fun shortcutsHeight(width: Float): Float {
    val lines = shortcutLines(width)
    return 2 * SHORTCUT_PADDING + lines * SHORTCUT_HEIGHT + (lines - 1) * SHORTCUT_GAP
}

/** While the widgets are edited, a part still above them offers to go onto the grid: where the widgets are moved. */
@Composable
internal fun BoxScope.MoveToGridButton(
    state: HomeWidgetsState,
    widget: HomeWidget,
) {
    if (!state.editingWidgets) return
    val accent = rememberAccentColor(JewelTheme.isDark)
    HoverBox(
        onClick = { state.layout.add(widget) },
        modifier = Modifier.align(Alignment.TopStart).offset(y = (-12).dp).testTag("home-part-move-${widget.id}"),
    ) {
        Text("הזז ללוח הווידג'טים", fontSize = 12.sp, color = accent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}
