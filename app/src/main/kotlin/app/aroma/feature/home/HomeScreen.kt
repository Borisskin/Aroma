package app.aroma.feature.home

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import app.aroma.R
import app.aroma.core.model.Cookbook
import app.aroma.core.model.CookbookCover
import app.aroma.core.model.Meal
import app.aroma.core.model.MealPlanEntry
import app.aroma.core.model.MealType
import app.aroma.core.model.Photo
import app.aroma.core.model.RecipeSummary
import app.aroma.core.model.ShoppingItem
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeLayout
import app.aroma.data.settings.HomeLook
import app.aroma.ui.components.IconButton
import app.aroma.ui.components.IconButtonPlace
import app.aroma.ui.components.IconButtonReach
import app.aroma.ui.components.LargeHeader
import app.aroma.ui.components.LocalBottomBarInset
import app.aroma.ui.components.Panes
import app.aroma.ui.components.ProfileButton
import app.aroma.ui.components.RaiseTabBarOver
import app.aroma.ui.components.ScrollToTopFromTab
import app.aroma.ui.components.Skeleton
import app.aroma.ui.components.SkeletonLine
import app.aroma.ui.components.StatusBarEdge
import app.aroma.ui.components.Subtitle
import app.aroma.ui.components.TextAction
import app.aroma.ui.components.animateRow
import app.aroma.ui.components.breakable
import app.aroma.ui.components.currentLocale
import app.aroma.ui.components.gridColumns
import app.aroma.ui.components.longestWord
import app.aroma.ui.components.pageColumn
import app.aroma.ui.components.photoSize
import app.aroma.ui.components.scrolledBeneath
import app.aroma.ui.components.skeletonRow
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.BoxGap
import app.aroma.ui.theme.EndSpace
import app.aroma.ui.theme.HeaderGap
import app.aroma.ui.theme.LocalWindowLayout
import app.aroma.ui.theme.Motion
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.ReadingWidth
import app.aroma.ui.theme.SectionGap
import app.aroma.ui.theme.Space
import app.aroma.ui.theme.TouchTarget
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Time of day for the greeting; [asks] is the meal a greeting may ask about unless today's plan has it. */
enum class Greeting(val asks: MealType?) {
    Morning(MealType.Breakfast),
    Midday(MealType.Lunch),
    Afternoon(MealType.Dinner),
    Evening(MealType.Dinner),
    Night(null),
}

/** A recently cooked recipe awaiting a rating; [stars] is set once tapped. */
data class RateReminder(
    val recipeId: String,
    val name: String,
    val photo: Photo?,
    val stars: Int? = null,
)

/**
 * [week] is the plan from this week's Monday for two weeks. [suggestions] match [meal], or are any recipes when no
 * organizer names it, and stay the same all day.
 */
data class HomeUiState(
    val greeting: Greeting = Greeting.Afternoon,
    /** Greeted by name; its initial marks the settings button. */
    val name: String? = null,
    val date: LocalDate = LocalDate.now(),
    val week: List<MealPlanEntry> = emptyList(),
    val meal: Meal = Meal.Dinner,
    val suggestions: List<RecipeSummary> = emptyList(),
    val suggestionsForMeal: Boolean = false,
    /** Home's sections in their order. */
    val blocks: List<HomeBlock> = HomeLayout.DEFAULT,
    /** The recipes of each section that shows its own, by section id. */
    val feeds: Map<String, List<RecipeSummary>> = emptyMap(),
    /** How often another pick was asked for, by section id. */
    val rolls: Map<String, Int> = emptyMap(),
    val sources: HomeSources = HomeSources(),
    /** For the section of cookbooks. */
    val covers: List<CookbookCover> = emptyList(),
    /** The list a shopping section shows when it names none: the one last used, else the first. */
    val currentList: String? = null,
    /** Unchecked items, by list id. */
    val openItems: Map<String, Int> = emptyMap(),
    /** The items of the lists a section shows one by one, by list id. */
    val items: Map<String, List<ShoppingItem>> = emptyMap(),
    /** Ingredients marked at hand today, for the what-can-I-cook box. */
    val pantry: List<String> = emptyList(),
    val toRate: RateReminder? = null,
    /** None shows the box that invites the first recipe. */
    val recipeCount: Int = 0,
    val isLoading: Boolean = true,
) {
    val weekStart: LocalDate get() = date.with(DayOfWeek.MONDAY)

    /** Assumed while loading, so Home never welcomes someone who has recipes. */
    val hasRecipes: Boolean get() = isLoading || recipeCount > 0

    /** Today's meals in day order. */
    val todays: List<MealPlanEntry> get() = week.filter { it.date == date }.sortedBy { it.type.hour }

    /** The greeting may ask about a meal only once the plan has loaded and lacks it, and there are recipes to answer with. */
    val mayAsk: Boolean
        get() {
            val meal = greeting.asks ?: return false
            return hasRecipes && (!isLoading || week.isNotEmpty()) && todays.none { it.type == meal }
        }
}

/**
 * Picks by date, so the greeting changes daily but stays the same within a day.
 * A question the plan already answers falls back to a plain greeting.
 */
internal fun greetingOf(plain: List<String>, asking: List<String>, date: LocalDate, mayAsk: Boolean): String {
    val day = date.toEpochDay()
    val pick = Math.floorMod(day, (plain.size + asking.size).toLong()).toInt()
    return when {
        pick < plain.size -> plain[pick]
        mayAsk -> asking[pick - plain.size]
        else -> plain[Math.floorMod(day, plain.size.toLong()).toInt()]
    }
}

/** Puts [name] before the closing punctuation: "Was gibt's heute Abend, Lena?". */
internal fun addressed(greeting: String, name: String?): String {
    val who = name?.trim()?.takeIf { it.isNotEmpty() } ?: return greeting
    val end = greeting.takeLastWhile { it in CLOSING }
    return greeting.dropLast(end.length) + ", " + who + end
}

/** Closing punctuation that moves after the name. */
private const val CLOSING = "?!.…"

data class HomeActions(
    val onSearch: () -> Unit = {},
    val onOpenRecipe: (String) -> Unit = {},
    val onCook: (String) -> Unit = {},
    val onRecipeMenu: (RecipeSummary, IntRect?) -> Unit = { _, _ -> },
    val onOpenSettings: () -> Unit = {},
    /** Opens all of a section's recipes under its title. */
    val onShowAll: (HomeBlock, String) -> Unit = { _, _ -> },
    val onOpenRecipes: () -> Unit = {},
    /** Opens the plan at a day, or at today when null. */
    val onOpenPlan: (LocalDate?) -> Unit = {},
    val onPlanToday: (RecipeSummary) -> Unit = {},
    /** Opens a shopping list by id, or the current one for null. */
    val onOpenShopping: (String?) -> Unit = {},
    val onToggleItem: (String, ShoppingItem) -> Unit = { _, _ -> },
    /** Opens what-can-I-cook for the ingredients at hand. */
    val onOpenPantry: () -> Unit = {},
    val onAddRecipe: () -> Unit = {},
    /** Before the first recipe: the ways to bring recipes back. */
    val onRestoreBackup: () -> Unit = {},
    val onConnectMealie: () -> Unit = {},
    val onRateCooked: (Int) -> Unit = {},
    val onDismissReminder: () -> Unit = {},
    /** Shows another pick in a random section, by its id. */
    val onAnother: (String) -> Unit = {},
    val onOpenCookbook: (Cookbook) -> Unit = {},
    val onOpenCookbooks: () -> Unit = {},
    /** Files recipes into a cookbook from a list of them all. */
    val onAddRecipes: (Cookbook) -> Unit = {},
    /** Opens Home's edit mode, at the section of the id given or at the top. */
    val onCustomize: (String?) -> Unit = {},
)

/** Order within the day, used to find today's next meal. */
internal val MealType.hour: Int
    get() =
        when (this) {
            MealType.Breakfast -> 0
            MealType.Lunch -> 1
            MealType.Snack -> 2
            MealType.Dinner, MealType.Side -> 3
            MealType.Dessert, MealType.Drink -> 4
        }

/**
 * Home's sections in the order set, each as it is set to look; none repeats a recipe another shows. From 840 dp
 * rows and grids run across the page while the sections between them share two columns. While [editing], the same
 * sections stand on cards to arrange, with [focus] brought into view.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
    focus: String? = null,
    editActions: HomeEditActions = HomeEditActions(),
) {
    val listState = rememberLazyListState()
    // On a short window today's photo leaves room for its name and buttons.
    val photoMax = LocalWindowInfo.current.containerDpSize.height * TODAY_PHOTO_MAX_SHARE
    Crossfade(editing, modifier.fillMaxSize(), animationSpec = Motion.state(), label = "homeEditing") { edit ->
        if (edit) {
            HomeEditMode(state, editActions, focus, photoMax)
        } else {
            HomeContent(state, actions, listState, photoMax)
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    actions: HomeActions,
    listState: LazyListState,
    photoMax: Dp,
    modifier: Modifier = Modifier,
) {
    ScrollToTopFromTab(listState)
    RaiseTabBarOver(listState)
    val twoPanes = LocalWindowLayout.current.twoPanes
    val haptics = LocalHapticFeedback.current
    // As on a phone's home screen, holding Home where nothing else takes the hold arranges it.
    val customize by rememberUpdatedState(actions.onCustomize)
    val hold = { id: String? ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        customize(id)
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val panes = if (twoPanes) Panes.even(maxWidth) else null
        val columnWidth = panes?.total ?: ReadingWidth
        val page = HomePage(columnWidth, gridColumns(minOf(maxWidth, columnWidth) - PageMargin * 2), photoMax)
        val parts = remember(state, page.gridColumns) { if (state.isLoading) emptyList() else state.arrange(page.gridColumns) }
        // Two columns only where a run of sections has more than one to share them.
        val runs = remember(parts, panes != null) { if (panes != null) runsOf(parts) else parts.map { listOf(it) } }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalBottomBarInset.current + EndSpace),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "header") {
                HomeHeader(
                    state,
                    actions,
                    Modifier
                        .then(if (state.hasRecipes) Modifier.holdToCustomize(null, hold) else Modifier)
                        .pageColumn(columnWidth),
                )
            }
            if (state.isLoading) {
                item(key = "loading") { HomeLoading(panes, photoMax, Modifier.skeletonRow(this).pageColumn(columnWidth)) }
            } else {
                runs.forEachIndexed { index, run ->
                    val top = gapBetween(runs.getOrNull(index - 1)?.last(), run.first())
                    val single = run.singleOrNull()
                    if (panes == null || single != null) {
                        val part = single ?: run.first()
                        item(key = part.key, contentType = part.type) {
                            HomePartView(
                                part = part,
                                state = state,
                                actions = actions,
                                page = page,
                                modifier =
                                    Modifier
                                        .animateRow(this)
                                        .holdToCustomize(part, hold)
                                        .padding(top = top)
                                        .then(if (part.runsToEdges) Modifier.fillMaxWidth() else Modifier.pageColumn(columnWidth)),
                            )
                        }
                    } else {
                        item(key = "band-${run.first().key}", contentType = "band") {
                            Band(
                                parts = run,
                                panes = panes,
                                modifier =
                                    Modifier
                                        .animateRow(this)
                                        .padding(top = top),
                            ) { part ->
                                HomePartView(
                                    part,
                                    state,
                                    actions,
                                    page.copy(columnWidth = panes.start),
                                    Modifier.holdToCustomize(part, hold),
                                )
                            }
                        }
                    }
                }
                if (state.hasRecipes) {
                    item(key = "customize") {
                        Customize(
                            { actions.onCustomize(null) },
                            Modifier
                                .animateRow(this)
                                .pageColumn(columnWidth)
                                .padding(top = if (parts.isEmpty()) 0.dp else SectionGap),
                        )
                    }
                }
            }
        }
        StatusBarEdge(scrolled = listState::scrolledBeneath)
    }
}

/** A long press that no part of the section takes for itself, such as on its title, calls [onHold] with the section. */
private fun Modifier.holdToCustomize(part: HomePart, onHold: (String?) -> Unit): Modifier =
    if (part is BlockPart) holdToCustomize(part.key, onHold) else this

private fun Modifier.holdToCustomize(key: String?, onHold: (String?) -> Unit): Modifier =
    pointerInput(key) { detectTapGestures(onLongPress = { onHold(key) }) }

/** How wide the page's column is, how many cards a row of the grid holds, and how tall today's photo may be. */
internal data class HomePage(val columnWidth: Dp, val gridColumns: Int, val photoMax: Dp)

/** Sections in runs: one across the page for each wide one, and the narrow ones between them together. */
internal fun runsOf(parts: List<HomePart>): List<List<HomePart>> {
    val runs = mutableListOf<MutableList<HomePart>>()
    for (part in parts) {
        val last = runs.lastOrNull()
        if (part.wide || last == null || last.first().wide) runs += mutableListOf(part) else last += part
    }
    return runs
}

/** [BoxGap] between two boxes, [SectionGap] otherwise, nothing above the first. */
internal fun gapBetween(above: HomePart?, part: HomePart): Dp =
    when {
        above == null -> 0.dp
        above.box && part.box -> BoxGap
        else -> SectionGap
    }

/** Rows of cards, and the section of cookbooks in one, run on to the page's edges. */
private val HomePart.runsToEdges: Boolean get() = this is BlockPart && wide && block.look != HomeLook.Grid

private val HomePart.type: String get() = if (this is BlockPart) "${block.kind}-${block.look}" else key

/**
 * Narrow sections side by side in two columns of the [panes]' widths, each in the column that is shorter so far, so
 * the two stay level; in each column they keep their gaps.
 */
@Composable
private fun Band(parts: List<HomePart>, panes: Panes, modifier: Modifier = Modifier, content: @Composable (HomePart) -> Unit) {
    val density = LocalDensity.current
    Layout(
        content = { parts.forEach { part -> Box { content(part) } } },
        modifier = modifier.width(panes.total),
    ) { measurables, _ ->
        val widths = listOf(panes.start.roundToPx(), panes.end.roundToPx())
        val heights = IntArray(2)
        val lasts = arrayOfNulls<HomePart>(2)
        val places =
            measurables.mapIndexed { index, measurable ->
                val column = if (heights[0] <= heights[1]) 0 else 1
                val placeable = measurable.measure(Constraints.fixedWidth(widths[column]))
                val gap = with(density) { gapBetween(lasts[column], parts[index]).roundToPx() }
                val y = heights[column] + gap
                heights[column] = y + placeable.height
                lasts[column] = parts[index]
                Triple(placeable, if (column == 0) 0 else widths[0], y)
            }
        layout(widths.sum(), heights.max()) { places.forEach { (placeable, x, y) -> placeable.place(x, y) } }
    }
}

/** The way to change Home, at its foot. */
@Composable
private fun Customize(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = PageMargin)) {
        TextAction(stringResource(R.string.home_customize), onClick, icon = R.drawable.ic_sliders)
    }
}

/** Greeting and date beside search and settings; [greetingOf] picks the greeting. */
@Composable
private fun HomeHeader(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    val (plain, asking) =
        when (state.greeting) {
            Greeting.Morning -> R.array.greeting_morning to R.array.greeting_morning_ask
            Greeting.Midday -> R.array.greeting_midday to R.array.greeting_midday_ask
            Greeting.Afternoon -> R.array.greeting_afternoon to R.array.greeting_afternoon_ask
            Greeting.Evening -> R.array.greeting_evening to R.array.greeting_evening_ask
            Greeting.Night -> R.array.greeting_night to null
        }
    // Before the first recipe Home welcomes; its usual greetings would ask about meals it cannot help with yet.
    val greeting =
        addressed(
            if (!state.hasRecipes) {
                stringResource(R.string.home_welcome)
            } else {
                greetingOf(
                    plain = stringArrayResource(plain).toList(),
                    asking = asking?.let { stringArrayResource(it).toList() }.orEmpty(),
                    date = state.date,
                    mayAsk = state.mayAsk,
                )
            },
            state.name,
        )
    val locale = currentLocale()
    val date = remember(state.date, locale) { longDate(state.date, locale) }
    // Search comes with the first recipe to find.
    val withSearch = state.hasRecipes
    val buttons: @Composable () -> Unit = {
        if (withSearch) {
            IconButton(R.drawable.ic_search, stringResource(R.string.search_recipes_hint), actions.onSearch, place = IconButtonPlace.Header)
        }
        ProfileButton(state.name, stringResource(R.string.settings_title), actions.onOpenSettings)
    }
    Column(modifier.padding(bottom = HeaderGap)) {
        // The greeting stays beside the buttons, as large as it can be in as few lines as it can take there.
        BoxWithConstraints {
            val measurer = rememberTextMeasurer()
            val type = AromaTheme.type
            val sizes = remember(type) { listOf(type.display, type.recipeTitle) }
            val beside = maxWidth - PageMargin - (PageMargin - IconButtonReach) - Space.s8 - TouchTarget * (if (withSearch) 2 else 1)
            val style =
                with(LocalDensity.current) {
                    remember(greeting, sizes, beside) { greetingStyle(measurer, greeting, sizes, beside.roundToPx()) }
                }
            LargeHeader(title = greeting, titleStyle = style, subtitle = { Subtitle(date) }) { buttons() }
        }
    }
}

/**
 * Of [sizes], the page title's and the next on the scale, the largest at which [greeting] takes the fewest lines in
 * [width] with every word whole, as titles are set without hyphens; the smallest if a word is too wide even there.
 */
internal fun greetingStyle(measurer: TextMeasurer, greeting: String, sizes: List<TextStyle>, width: Int): TextStyle {
    val whole = sizes.map { it.copy(hyphens = Hyphens.None) }.filter { measurer.longestWord(greeting, it) <= width }
    if (whole.isEmpty()) return sizes.last()
    val lines = whole.map { it to measurer.measure(greeting.breakable(), it, constraints = Constraints(maxWidth = width)).lineCount }
    val fewest = lines.minOf { it.second }
    return lines.first { it.second == fewest }.first
}

/** "Dienstag, 24. November" in German, "Tuesday, November 24" in English. */
private fun longDate(date: LocalDate, locale: Locale): String =
    date.format(DateTimeFormatter.ofPattern(if (locale.language == "de") "EEEE, d. MMMM" else "EEEE, MMMM d", locale))

/** Today's box and the week, in one column or side by side as the page will set them. */
@Composable
private fun HomeLoading(columns: Panes?, photoMax: Dp, modifier: Modifier = Modifier) {
    if (columns == null) {
        Column(modifier.padding(horizontal = PageMargin)) {
            TodaySkeleton(photoMax)
            WeekSkeleton(Modifier.padding(top = BoxGap))
        }
    } else {
        Row(modifier) {
            TodaySkeleton(
                photoMax,
                Modifier
                    .width(columns.start)
                    .padding(horizontal = PageMargin),
            )
            WeekSkeleton(
                Modifier
                    .width(columns.end)
                    .padding(horizontal = PageMargin),
            )
        }
    }
}

@Composable
private fun TodaySkeleton(photoMax: Dp, modifier: Modifier = Modifier) {
    Column(modifier) {
        Skeleton(Modifier.photoSize(TODAY_PHOTO, photoMax), shape = AromaTheme.shapes.box)
        SkeletonLine(
            Modifier
                .padding(top = Space.s16)
                .fillMaxWidth(TITLE_SHARE),
        )
    }
}

@Composable
private fun WeekSkeleton(modifier: Modifier = Modifier) {
    Skeleton(
        modifier
            .fillMaxWidth()
            .height(WeekSkeletonHeight),
        shape = AromaTheme.shapes.box,
    )
}

/** Today's photo takes at most this share of the window's height. */
private const val TODAY_PHOTO_MAX_SHARE = 0.45f
private const val TITLE_SHARE = 0.6f
private val WeekSkeletonHeight = 120.dp
