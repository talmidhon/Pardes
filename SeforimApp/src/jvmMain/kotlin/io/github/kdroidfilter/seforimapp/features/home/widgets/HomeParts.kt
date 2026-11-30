package io.github.kdroidfilter.seforimapp.features.home.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.kdroidfilter.seforimapp.core.settings.AppSettings
import io.github.kdroidfilter.seforimapp.features.bookcontent.BookContentEvent
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.components.CATALOG_SHORTCUTS
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.components.CatalogRow
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.views.HomeSearchCallbacks
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.views.LogoImage
import io.github.kdroidfilter.seforimapp.features.bookcontent.ui.panels.bookcontent.views.UnifiedSearchBar
import io.github.kdroidfilter.seforimapp.features.search.NextSearchModeSwitch
import io.github.kdroidfilter.seforimapp.features.search.SearchHomeUiState
import io.github.kdroidfilter.seforimapp.features.settings.display.HomeLogoSettings
import io.github.kdroidfilter.seforimapp.framework.di.LocalAppGraph
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import seforimapp.seforimapp.generated.resources.Res
import seforimapp.seforimapp.generated.resources.home_widget_name_logo
import seforimapp.seforimapp.generated.resources.home_widget_name_search_bar
import seforimapp.seforimapp.generated.resources.home_widget_name_shortcuts
import java.util.WeakHashMap
import kotlin.math.ceil

// Pardes (the history's upgrade, request 9 and its follow-up): the Home's big name, its book shortcuts (תנ"ך, משנה…) and its
// search bar are widgets of the grid like the others: placed, moved, resized, removed and added again from the gallery by the
// layout that exists (HomeWidgetsLayout). A Home with no layout saved, or one saved before they were widgets, gets them at the top
// (withHomeParts), where they always were, and the widgets below; a layout saved since says by its mark (HOME_PARTS_MARK) that what
// it holds is all there is, so one removed stays removed.

/** What the Home page gives the parts that are not cards: the search bar's state and its callbacks, and the shortcuts' event. */
internal class HomeParts(
    val searchUi: SearchHomeUiState,
    val searchCallbacks: HomeSearchCallbacks,
    val onEvent: (BookContentEvent) -> Unit,
)

// What each Home (a window's) gives them: Home's state is Zayit's, so it is kept here, as the study plan being edited is
private val partsOf = WeakHashMap<HomeWidgetsState, MutableState<HomeParts?>>()

internal val HomeWidgetsState.homeParts: MutableState<HomeParts?> get() = partsOf.getOrPut(this) { mutableStateOf(null) }

/** The ids of the widgets that are parts of the page, not cards. */
internal val HOME_PART_IDS = setOf("home_logo", "home_shortcuts", "search_bar")

/** The entry a saved layout ends with once the page's parts are widgets of it: what it holds is all there is. */
internal const val HOME_PARTS_MARK = "home_parts@2"

/**
 * [layout] under the page's parts: the shortcuts across the grid, the big name (with [logoShown]) and the search bar in the
 * middle, one row, three and one, as the page had them above the widgets; the widgets moved down by their rows.
 */
internal fun withHomeParts(
    layout: List<WidgetPlacement>,
    logoShown: Boolean,
): List<WidgetPlacement> {
    val middle = (HOME_GRID_COLUMNS - PART_MIDDLE_WIDTH) / 2
    var row = 0
    val parts = mutableListOf(WidgetPlacement(ShortcutsWidget, CellRect(0, row++, HOME_GRID_COLUMNS, 1)))
    if (logoShown) {
        parts += WidgetPlacement(LogoWidget, CellRect(middle, row, PART_MIDDLE_WIDTH, LOGO_ROWS))
        row += LOGO_ROWS
    }
    parts += WidgetPlacement(SearchBarWidget, CellRect(middle, row++, PART_MIDDLE_WIDTH, 1))
    return parts + layout.map { it.copy(cell = it.cell.at(it.cell.x, it.cell.y + row)) }
}

/** The layout saved as [raw] as the Home shows it: with the page's parts at the top unless the layout was saved with them. */
internal fun decodeHomeLayout(
    raw: String?,
    logoShown: Boolean,
): List<WidgetPlacement> {
    val layout = decodeLayout(raw)
    return if (raw != null && HOME_PARTS_MARK in raw) layout else withHomeParts(layout, logoShown)
}

private const val PART_MIDDLE_WIDTH = 12
private const val LOGO_ROWS = 3
private const val LOGO_ASPECT = 1556f / 715f
private val LOGO_MAX_WIDTH = 450.dp

/** The search bar: as wide as its area, centred in it, scrolling inside it if what it holds (the scopes chosen) is taller. */
internal object SearchBarWidget : HomeWidget {
    override val id = "search_bar"
    override val title = Res.string.home_widget_name_search_bar
    override val defaultSpan = CellSpan(12, 1)
    override val minSpan = CellSpan(6, 1)
    override val maxSpan = CellSpan(HOME_GRID_COLUMNS, 3)

    @Composable
    override fun Content(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) {
        val parts = state.homeParts.value ?: return
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.verticalScroll(rememberScrollState()).widthIn(max = SEARCH_MAX_WIDTH).fillMaxWidth()) {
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

/** The big name: as large as its area allows, in the logo's proportions, at most as wide as the page showed it. Hidden by Settings › תצוגה. */
internal object LogoWidget : HomeWidget {
    override val id = "home_logo"
    override val title = Res.string.home_widget_name_logo
    override val defaultSpan = CellSpan(12, LOGO_ROWS)
    override val minSpan = CellSpan(4, 2)
    override val maxSpan = CellSpan(HOME_GRID_COLUMNS, 4)

    @Composable
    override fun Content(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) {
        val shown by LocalAppGraph.current.appSettings.flow(HomeLogoSettings.shown).collectAsState()
        if (!shown) return
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LogoImage(modifier = Modifier.widthIn(max = LOGO_MAX_WIDTH).aspectRatio(LOGO_ASPECT))
        }
    }

    @Composable
    override fun Preview(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) = PartPreview(title, modifier)
}

/** The book shortcuts' settings: the keys (CATALOG_SHORTCUTS) of those the user left out; none by default, as before. */
internal object ShortcutsSettings : WidgetSettings("home_shortcuts") {
    val hidden by stringSet(emptySet())
}

/** The book shortcuts, on the grid: as tall as their buttons need at the width they are given (they wrap). */
internal object ShortcutsWidget : HomeWidget {
    override val id = "home_shortcuts"
    override val title = Res.string.home_widget_name_shortcuts
    override val defaultSpan = CellSpan(HOME_GRID_COLUMNS, 1)
    override val minSpan = CellSpan(8, 1)
    override val maxSpan = CellSpan(HOME_GRID_COLUMNS, 3)

    override val settings get() = ShortcutsSettings

    // The shortcuts left out, as saved: read by the grid for the card's height as well as by the card
    private var hidden by mutableStateOf(ShortcutsSettings.hidden.default)

    override fun applySettings(appSettings: AppSettings) {
        hidden = appSettings[ShortcutsSettings.hidden]
    }

    override fun heightAt(width: Dp): Dp {
        val shown = CATALOG_SHORTCUTS.count { it.first !in hidden }
        return shortcutsHeight(width.value, shown.coerceAtLeast(1)).dp
    }

    // A check mark each: the last one shown stays
    @Composable
    override fun menuItems(state: HomeWidgetsState): List<WidgetMenuItem> {
        val left = state[ShortcutsSettings.hidden]
        return listOf(
            WidgetMenuItem(
                "קיצורים",
                icon = AllIconsKeys.General.Settings,
                children =
                    CATALOG_SHORTCUTS.map { (key, name) ->
                        WidgetMenuItem(name, checked = key !in left) {
                            val now = if (key in left) left - key else left + key
                            if (now.size < CATALOG_SHORTCUTS.size) state[ShortcutsSettings.hidden] = now
                        }
                    },
            ),
        )
    }

    @Composable
    override fun Content(
        state: HomeWidgetsState,
        modifier: Modifier,
    ) {
        val parts = state.homeParts.value ?: return
        val left = state[ShortcutsSettings.hidden]
        Box(modifier.fillMaxSize()) { CatalogRow(onEvent = parts.onEvent, hidden = left) }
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
internal fun shortcutLines(
    width: Float,
    count: Int = SHORTCUT_COUNT,
): Int {
    val perLine = ((width - 2 * SHORTCUT_PADDING + SHORTCUT_GAP) / (SHORTCUT_WIDTH + SHORTCUT_GAP)).toInt().coerceAtLeast(1)
    return ceil(count / perLine.toFloat()).toInt()
}

/** The height in dp the shortcuts need at [width] dp: their lines and gaps, and the padding above and below. */
internal fun shortcutsHeight(
    width: Float,
    count: Int = SHORTCUT_COUNT,
): Float {
    val lines = shortcutLines(width, count)
    return 2 * SHORTCUT_PADDING + lines * SHORTCUT_HEIGHT + (lines - 1) * SHORTCUT_GAP
}
