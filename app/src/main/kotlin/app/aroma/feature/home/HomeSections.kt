package app.aroma.feature.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.aroma.R
import app.aroma.core.model.CookbookCover
import app.aroma.core.model.CookbookRule
import app.aroma.core.model.MealPlanEntry
import app.aroma.core.model.PhotoSize
import app.aroma.core.model.RecipeSummary
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLook
import app.aroma.feature.shopping.ItemRow
import app.aroma.feature.shopping.ItemSize
import app.aroma.ui.components.BoxHeader
import app.aroma.ui.components.CarouselCardWidth
import app.aroma.ui.components.CarouselPhotoMiddle
import app.aroma.ui.components.CompactButtonReach
import app.aroma.ui.components.CookbookCard
import app.aroma.ui.components.EmptyState
import app.aroma.ui.components.IconButton
import app.aroma.ui.components.IconCircleMark
import app.aroma.ui.components.MetaLine
import app.aroma.ui.components.PrimaryButton
import app.aroma.ui.components.RatingStars
import app.aroma.ui.components.RecipeCard
import app.aroma.ui.components.RecipeImage
import app.aroma.ui.components.RecipeMetaLine
import app.aroma.ui.components.RecipeRow
import app.aroma.ui.components.RollingText
import app.aroma.ui.components.SecondaryButton
import app.aroma.ui.components.SectionTitle
import app.aroma.ui.components.Separator
import app.aroma.ui.components.SideArrows
import app.aroma.ui.components.Text
import app.aroma.ui.components.TextAction
import app.aroma.ui.components.TonalBox
import app.aroma.ui.components.currentLocale
import app.aroma.ui.components.figuresCentred
import app.aroma.ui.components.mealTypeLabel
import app.aroma.ui.components.pageColumn
import app.aroma.ui.components.photoSize
import app.aroma.ui.components.ratingTouchInset
import app.aroma.ui.components.recipeTime
import app.aroma.ui.components.rememberTitleLines
import app.aroma.ui.components.spokenList
import app.aroma.ui.components.todayMealLabel
import app.aroma.ui.components.weekdayShort
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.BoxPadding
import app.aroma.ui.theme.CardCaptionTop
import app.aroma.ui.theme.EyebrowGap
import app.aroma.ui.theme.Glyph
import app.aroma.ui.theme.GridColumnGap
import app.aroma.ui.theme.GridRowGap
import app.aroma.ui.theme.Motion
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.Space
import app.aroma.ui.theme.ThumbnailSize
import app.aroma.ui.theme.TouchTarget
import app.aroma.ui.theme.tabular
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** One part of Home's page as its section is set to look. */
@Composable
internal fun HomePartView(
    part: HomePart,
    state: HomeUiState,
    actions: HomeActions,
    page: HomePage,
    modifier: Modifier = Modifier,
) {
    when (part) {
        FirstRecipePart -> FirstRecipe(actions, modifier.padding(horizontal = PageMargin))
        is BlockPart -> BlockView(part, state, actions, page, modifier)
    }
}

@Composable
private fun BlockView(
    part: BlockPart,
    state: HomeUiState,
    actions: HomeActions,
    page: HomePage,
    modifier: Modifier = Modifier,
) {
    val block = part.block
    val title = block.shownTitle(state.sources)
    val boxed = modifier.padding(horizontal = PageMargin)
    when (block.kind) {
        HomeKind.Today -> {
            TodayBox(state, part.recipes, actions, page.photoMax, compact = block.look == HomeLook.Compact, modifier = boxed)
        }

        HomeKind.Week -> {
            if (block.look == HomeLook.Days) {
                DaysBox(state, title, actions.onOpenPlan, boxed)
            } else {
                WeekBox(state, title, actions.onOpenPlan, boxed)
            }
        }

        HomeKind.Shopping -> {
            val list = state.listIdOf(block)
            if (block.look == HomeLook.Items && list != null) {
                ItemsBox(title, list, state, actions, boxed)
            } else {
                ShoppingBox(title, state.openItems[list] ?: 0, { actions.onOpenShopping(list) }, boxed)
            }
        }

        HomeKind.Pantry -> {
            PantryBox(title, state.pantry, actions.onOpenPantry, boxed)
        }

        HomeKind.Rating -> {
            state.toRate?.let { RatePromptSlot(it, actions, boxed) }
        }

        HomeKind.Cookbooks -> {
            Cookbooks(title, state.covers, block.look, actions, page, modifier)
        }

        HomeKind.Random -> {
            Recipes(
                title = title,
                recipes = part.recipes,
                look = block.look,
                actions = actions,
                page = page,
                action = HeaderAction(R.drawable.ic_refresh, stringResource(R.string.home_random_another)) { actions.onAnother(block.id) },
                modifier = modifier,
            )
        }

        else -> {
            // A link to all of them only where there are more than Home shows.
            val more = block.kind == HomeKind.Ideas || state.feeds[block.id].orEmpty().size > part.recipes.size
            if (part.recipes.isEmpty()) {
                NothingChosen(block, title, state, actions, modifier)
            } else {
                val showAll = stringResource(R.string.action_show_all)
                Recipes(
                    title = title,
                    recipes = part.recipes,
                    look = block.look,
                    actions = actions,
                    page = page,
                    action = if (more) HeaderAction(SHOW_ALL, showAll) { actions.onShowAll(block, title) } else null,
                    modifier = modifier,
                )
            }
        }
    }
}

/** What a section's title offers at its end: all of its recipes, or other picks. */
private class HeaderAction(
    @DrawableRes val icon: Int,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
private fun SectionTitle(title: String, action: HeaderAction?, modifier: Modifier = Modifier) =
    SectionTitle(title, modifier, action?.icon, action?.label, action?.onClick)

/** The way to all of a section's recipes: three dots, as there are more of them than Home shows. */
private val SHOW_ALL = R.drawable.ic_more_horiz

/** A section of recipes under its title, as a row of cards, a list, a grid or one large photo. */
@Composable
private fun Recipes(
    title: String,
    recipes: List<RecipeSummary>,
    look: HomeLook,
    actions: HomeActions,
    page: HomePage,
    action: HeaderAction?,
    modifier: Modifier = Modifier,
) {
    when (look) {
        HomeLook.Row -> {
            // The title keeps to the page's column while the row runs on past it to the page's edges.
            BoxWithConstraints(modifier) {
                val inset = ((maxWidth - page.columnWidth) / 2).coerceAtLeast(0.dp) + PageMargin
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SectionTitle(title, action, Modifier.pageColumn(page.columnWidth))
                    RecipeCarousel(recipes, actions, inset)
                }
            }
        }

        HomeLook.List -> {
            Column(modifier) {
                SectionTitle(title, action)
                Column(Modifier.padding(horizontal = PageMargin), verticalArrangement = Arrangement.spacedBy(Space.s12)) {
                    recipes.forEach { recipe ->
                        RecipeRow(
                            recipe = recipe,
                            onClick = { actions.onOpenRecipe(recipe.id) },
                            onLongClick = { actions.onRecipeMenu(recipe, it) },
                        )
                    }
                }
            }
        }

        HomeLook.Grid -> {
            Column(modifier) {
                SectionTitle(title, action)
                RecipeCardGrid(recipes, actions, page.gridColumns)
            }
        }

        else -> {
            recipes.firstOrNull()?.let { recipe -> LargeRecipe(title, recipe, actions, action, modifier) }
        }
    }
}

/** New recipes, such as other picks, start the row from its beginning. */
@Composable
private fun RecipeCarousel(recipes: List<RecipeSummary>, actions: HomeActions, inset: Dp) {
    val lines = rememberTitleLines(recipes.map { it.name }, CarouselCardWidth)
    val row = rememberLazyListState()
    LaunchedEffect(recipes.firstOrNull()?.id) { if (row.canScrollBackward) row.animateScrollToItem(0) }
    SideArrows(row, CarouselPhotoMiddle) {
        LazyRow(
            state = row,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(GridColumnGap),
        ) {
            items(recipes, key = { it.id }) { recipe ->
                RecipeCard(
                    recipe = recipe,
                    onClick = { actions.onOpenRecipe(recipe.id) },
                    onLongClick = { actions.onRecipeMenu(recipe, it) },
                    titleLines = lines,
                    modifier = Modifier.width(CarouselCardWidth),
                )
            }
        }
    }
}

/** Rows of [columns] cards, as in the library; a short last row keeps the cards' width. */
@Composable
private fun RecipeCardGrid(recipes: List<RecipeSummary>, actions: HomeActions, columns: Int) {
    BoxWithConstraints(Modifier.padding(horizontal = PageMargin)) {
        val cardWidth = (maxWidth - GridColumnGap * (columns - 1)) / columns
        val lines = rememberTitleLines(recipes.map { it.name }, cardWidth)
        Column(verticalArrangement = Arrangement.spacedBy(GridRowGap)) {
            recipes.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(GridColumnGap)) {
                    row.forEach { recipe ->
                        RecipeCard(
                            recipe = recipe,
                            onClick = { actions.onOpenRecipe(recipe.id) },
                            onLongClick = { actions.onRecipeMenu(recipe, it) },
                            titleLines = lines,
                            modifier = Modifier.width(cardWidth),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One recipe with a large photo, its meta and name under it as on a card, and its description in the sans, so the
 * name stays the one serif line under the photo.
 */
@Composable
private fun LargeRecipe(
    title: String,
    recipe: RecipeSummary,
    actions: HomeActions,
    action: HeaderAction?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionTitle(title, action)
        Column(
            Modifier
                .padding(horizontal = PageMargin)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_open_recipe),
                ) { actions.onOpenRecipe(recipe.id) },
        ) {
            RecipeImage(
                image = recipe.photo,
                size = PhotoSize.Small,
                shape = AromaTheme.shapes.cardImage,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(LARGE_PHOTO),
            )
            // Meta, then name, as on a card.
            Column(Modifier.padding(top = CardCaptionTop)) {
                RecipeMetaLine(recipe, Modifier.padding(bottom = EyebrowGap))
                Text(recipe.name, style = AromaTheme.type.feature)
            }
            if (recipe.description.isNotBlank()) {
                Text(
                    text = recipe.description,
                    style = AromaTheme.type.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Space.s4),
                )
            }
        }
    }
}

/**
 * The saved recipes or a cookbook with none yet: its title and one line on how to fill it. A cookbook Aroma can file
 * into offers to add recipes; one Mealie fills by its own rules says so.
 */
@Composable
private fun NothingChosen(
    block: HomeBlock,
    title: String,
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val cookbook = state.sources.cookbook(block)
    Column(modifier) {
        SectionTitle(title)
        when {
            block.kind == HomeKind.Saved -> {
                EmptyState(
                    stringResource(R.string.home_saved_empty),
                    actionLabel = stringResource(R.string.home_to_recipes),
                    onAction = actions.onOpenRecipes,
                )
            }

            block.kind == HomeKind.Pinned -> {
                EmptyState(
                    stringResource(R.string.home_list_empty),
                    actionLabel = stringResource(R.string.cookbook_add_recipes),
                    onAction = { actions.onPickRecipes(block) },
                )
            }

            cookbook != null && cookbook.rule is CookbookRule.Filed -> {
                EmptyState(
                    stringResource(R.string.home_cookbook_empty),
                    actionLabel = stringResource(R.string.cookbook_add_recipes),
                    onAction = { actions.onAddRecipes(cookbook) },
                )
            }

            else -> {
                EmptyState(stringResource(R.string.cookbook_by_rule))
            }
        }
    }
}

/** The cookbooks by their covers, in a row that runs to the page's edges or in a grid. */
@Composable
private fun Cookbooks(
    title: String,
    covers: List<CookbookCover>,
    look: HomeLook,
    actions: HomeActions,
    page: HomePage,
    modifier: Modifier = Modifier,
) {
    val showAll = HeaderAction(SHOW_ALL, stringResource(R.string.action_show_all), actions.onOpenCookbooks)
    if (look == HomeLook.Grid) {
        Column(modifier) {
            SectionTitle(title, showAll)
            BoxWithConstraints(Modifier.padding(horizontal = PageMargin)) {
                val columns = page.gridColumns
                val cardWidth = (maxWidth - GridColumnGap * (columns - 1)) / columns
                val lines = rememberTitleLines(covers.map { it.cookbook.name }, cardWidth)
                Column(verticalArrangement = Arrangement.spacedBy(GridRowGap)) {
                    covers.take(columns * COOKBOOK_ROWS).chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(GridColumnGap)) {
                            row.forEach { cover ->
                                CookbookCard(
                                    cover,
                                    { actions.onOpenCookbook(cover.cookbook) },
                                    Modifier.width(cardWidth),
                                    titleLines = lines,
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }
    BoxWithConstraints(modifier) {
        val inset = ((maxWidth - page.columnWidth) / 2).coerceAtLeast(0.dp) + PageMargin
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SectionTitle(title, showAll, Modifier.pageColumn(page.columnWidth))
            val lines = rememberTitleLines(covers.map { it.cookbook.name }, CarouselCardWidth)
            val row = rememberLazyListState()
            SideArrows(row, CarouselPhotoMiddle) {
                LazyRow(
                    state = row,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = inset),
                    horizontalArrangement = Arrangement.spacedBy(GridColumnGap),
                ) {
                    items(covers, key = { it.cookbook.id }) { cover ->
                        CookbookCard(
                            cover,
                            { actions.onOpenCookbook(cover.cookbook) },
                            Modifier.width(CarouselCardWidth),
                            titleLines = lines,
                        )
                    }
                }
            }
        }
    }
}

private const val COOKBOOK_ROWS = 2

/** Today's next planned meal and the rest of the day, or suggestions when nothing is planned. */
@Composable
private fun TodayBox(
    state: HomeUiState,
    suggestions: List<RecipeSummary>,
    actions: HomeActions,
    photoMax: Dp,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val todays = state.todays
    val next = todays.firstOrNull { it.type.hour >= state.meal.mealType.hour } ?: todays.lastOrNull()
    AnimatedContent(
        // Pass the whole state so the outgoing box keeps its content.
        targetState = Today(next, if (next == null) emptyList() else todays - next, suggestions),
        contentKey = { it.next?.id },
        transitionSpec = { fadeIn(Motion.after()) togetherWith fadeOut(Motion.edge()) using roomAtOnce() },
        modifier = modifier,
        label = "today",
    ) { today ->
        val meal = today.next
        when {
            meal == null -> NothingPlanned(today.suggestions, actions)
            compact -> PlannedRows(listOf(meal) + today.others, actions)
            else -> PlannedToday(meal, today.others, actions, photoMax)
        }
    }
}

private data class Today(val next: MealPlanEntry?, val others: List<MealPlanEntry>, val suggestions: List<RecipeSummary>)

@Composable
private fun PlannedToday(next: MealPlanEntry, others: List<MealPlanEntry>, actions: HomeActions, photoMax: Dp) {
    val recipe = next.recipe
    TonalBox(contentPadding = PaddingValues()) {
        if (recipe != null) {
            RecipeImage(
                image = recipe.photo,
                size = PhotoSize.Small,
                modifier =
                    Modifier
                        .photoSize(TODAY_PHOTO, photoMax)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.home_open_recipe),
                        ) { actions.onOpenRecipe(recipe.id) }
                        // The photo is a button: TalkBack names it by its recipe.
                        .semantics { contentDescription = recipe.name },
            )
        }
        // The buttons stand as far from the box's foot as from its side, measured from their pills.
        val foot = if (recipe != null) BoxPadding - CompactButtonReach else BoxPadding
        Column(Modifier.padding(start = BoxPadding, end = BoxPadding, top = BoxPadding, bottom = foot)) {
            // A small line above the name, as on a card.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = LocalResources.current.todayMealLabel(next.type),
                    style = AromaTheme.type.meta,
                    modifier = Modifier.weight(1f),
                )
                if (recipe != null) recipeTime(recipe)?.let { MetaLine(listOf(it), icon = R.drawable.ic_clock) }
            }
            Text(
                text = recipe?.name ?: next.title,
                style = AromaTheme.type.feature,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .padding(top = EyebrowGap)
                        .semantics { heading() },
            )
            if (recipe == null && next.note.isNotBlank()) {
                Text(next.note, style = AromaTheme.type.bodySmall, modifier = Modifier.padding(top = Space.s4))
            }
            if (recipe != null) {
                // With large text the second button moves under the first instead of being cut short.
                FlowRow(
                    Modifier.padding(top = Space.s16 - CompactButtonReach),
                    horizontalArrangement = Arrangement.spacedBy(Space.s8),
                    verticalArrangement = Arrangement.spacedBy(Space.s8),
                ) {
                    PrimaryButton(
                        stringResource(R.string.recipe_start_cooking),
                        { actions.onCook(recipe.id) },
                        compact = true,
                        icon = R.drawable.ic_cooking,
                    )
                    SecondaryButton(stringResource(R.string.home_recipe), { actions.onOpenRecipe(recipe.id) }, compact = true)
                }
            }
        }
        if (others.isNotEmpty()) {
            Column(
                Modifier.padding(start = BoxPadding, end = BoxPadding, bottom = BoxPadding),
                verticalArrangement = Arrangement.spacedBy(Space.s12),
            ) {
                others.forEach { entry -> PlannedRow(entry, actions) }
            }
        }
    }
}

/** Today's meals as rows under the day's name, without the photo; the next one to cook has its button. */
@Composable
private fun PlannedRows(meals: List<MealPlanEntry>, actions: HomeActions) {
    TonalBox {
        BoxHeader(stringResource(R.string.home_today))
        Column(Modifier.padding(top = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s12)) {
            meals.forEachIndexed { index, entry ->
                val recipe = entry.recipe
                PlannedRow(
                    entry = entry,
                    actions = actions,
                    trailing =
                        if (index == 0 && recipe != null) {
                            { TextAction(stringResource(R.string.home_cook), { actions.onCook(recipe.id) }) }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
private fun PlannedRow(entry: MealPlanEntry, actions: HomeActions, trailing: (@Composable () -> Unit)? = null) {
    val recipe = entry.recipe
    RecipeRow(
        title = recipe?.name ?: entry.title,
        image = recipe?.photo,
        onClick = { if (recipe != null) actions.onOpenRecipe(recipe.id) else actions.onOpenPlan(entry.date) },
        meta = listOfNotNull(mealTypeLabel(entry.type), recipe?.let { recipeTime(it) }),
        fallbackIcon = if (recipe == null) R.drawable.ic_notes else R.drawable.ic_plate,
        trailing = trailing,
    )
}

/**
 * Before the first recipe, in the Today box's place: where recipes come from, the page's one ink button, and for
 * someone who has recipes already, the ways to bring them back.
 */
@Composable
private fun FirstRecipe(actions: HomeActions, modifier: Modifier = Modifier) {
    TonalBox(modifier) {
        Text(stringResource(R.string.first_recipe_title), style = AromaTheme.type.section, modifier = Modifier.semantics { heading() })
        Text(
            stringResource(R.string.home_first_sources),
            style = AromaTheme.type.bodySmall,
            modifier = Modifier.padding(top = Space.s4),
        )
        PrimaryButton(
            stringResource(R.string.recipes_add),
            actions.onAddRecipe,
            compact = true,
            icon = R.drawable.ic_add,
            modifier = Modifier.padding(top = Space.s16 - CompactButtonReach),
        )
        Text(
            stringResource(R.string.home_first_returning),
            style = AromaTheme.type.meta,
            modifier = Modifier.padding(top = Space.s24 - CompactButtonReach),
        )
        // With large text the second way moves under the first instead of being cut short.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s16)) {
            TextAction(stringResource(R.string.home_first_restore), actions.onRestoreBackup)
            TextAction(stringResource(R.string.home_first_mealie), actions.onConnectMealie)
        }
    }
}

@Composable
private fun NothingPlanned(suggestions: List<RecipeSummary>, actions: HomeActions) {
    val haptics = LocalHapticFeedback.current
    TonalBox {
        BoxHeader(stringResource(R.string.home_today_empty))
        if (suggestions.isEmpty()) {
            TextAction(stringResource(R.string.home_today_plan), { actions.onOpenPlan(null) }, icon = R.drawable.ic_add)
        } else {
            Column(Modifier.padding(top = Space.s12), verticalArrangement = Arrangement.spacedBy(Space.s12)) {
                suggestions.forEach { recipe ->
                    RecipeRow(
                        recipe = recipe,
                        onClick = { actions.onOpenRecipe(recipe.id) },
                        onLongClick = { actions.onRecipeMenu(recipe, it) },
                        trailing = {
                            TextAction(stringResource(R.string.recipe_action_plan), {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                actions.onPlanToday(recipe)
                            })
                        },
                    )
                }
            }
        }
    }
}

/** Tapping a day opens the plan there; tapping the header opens it at today. */
@Composable
private fun WeekBox(state: HomeUiState, title: String, onOpenPlan: (LocalDate?) -> Unit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    val planned = remember(state.week) { state.week.map { it.date }.toSet() }
    val days = remember(state.weekStart) { DayOfWeek.entries.map { state.weekStart.with(it) } }
    // A week with nothing planned has no row of marks, so no empty row stands under its dates.
    val marked = days.any { it in planned }
    TonalBox(modifier, contentPadding = PaddingValues(start = BoxPadding, end = BoxPadding, bottom = Space.s12)) {
        BoxHeader(
            title = title,
            // No count of nothing: an empty week shows as much in its strip.
            meta =
                days.count { it in planned }.takeIf { it > 0 }?.let { count ->
                    pluralStringResource(R.plurals.home_week_planned, count, count, days.size)
                },
            chevron = true,
            modifier =
                Modifier
                    .heightIn(min = TouchTarget)
                    .clickable(role = Role.Button) { onOpenPlan(null) },
        )
        Row(
            Modifier
                .padding(top = Space.s4)
                .balancedBelow(),
        ) {
            days.forEach { day ->
                WeekDay(
                    day = day,
                    today = state.date,
                    planned = day in planned,
                    marked = marked,
                    locale = locale,
                    onClick = { onOpenPlan(day) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Centred in their columns, the days stand in from the box's sides by more than its padding. The strip leaves as
 * much again below itself, so it sits as far from the box's foot as from its sides.
 */
private fun Modifier.balancedBelow(): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        // Rounded as the circle's place in its column is, so the two match to the pixel.
        val inset = ((placeable.width / DayOfWeek.entries.size.toFloat() - TodayCircle.toPx()) / 2).roundToInt().coerceAtLeast(0)
        layout(placeable.width, placeable.height + inset) { placeable.place(0, 0) }
    }

@Composable
private fun WeekDay(
    day: LocalDate,
    today: LocalDate,
    planned: Boolean,
    marked: Boolean,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AromaTheme.colors
    val past = day.isBefore(today)
    val isToday = day == today
    val name = remember(day, locale) { weekdayShort(day, locale) }
    val described = stringResource(if (planned) R.string.home_week_day_planned else R.string.home_week_day_free, name, day.dayOfMonth)
    Column(
        modifier
            .clip(AromaTheme.shapes.box)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Space.s4)
            .semantics(mergeDescendants = true) {
                contentDescription = described
                selected = isToday
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, style = AromaTheme.type.meta, color = if (past) colors.inkTertiary else colors.inkSecondary)
        Box(
            Modifier
                .padding(top = Space.s4)
                .size(TodayCircle)
                .then(if (isToday) Modifier.background(colors.ink, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val figureStyle = AromaTheme.type.cardTitle.tabular()
            Text(
                text = day.dayOfMonth.toString(),
                style = figureStyle,
                color =
                    when {
                        isToday -> colors.onInk
                        past -> colors.inkTertiary
                        else -> colors.ink
                    },
                textAlign = TextAlign.Center,
                modifier = Modifier.figuresCentred(figureStyle.fontSize),
            )
        }
        if (marked) {
            Box(
                Modifier
                    .padding(top = Space.s4)
                    .size(PlannedDot)
                    .then(if (planned) Modifier.background(colors.accent, CircleShape) else Modifier),
            )
        }
    }
}

private val TodayCircle = 32.dp
private val PlannedDot = 4.dp

/** The coming days that have something planned, each with its dishes; a day opens the plan there. */
@Composable
private fun DaysBox(state: HomeUiState, title: String, onOpenPlan: (LocalDate?) -> Unit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    val days =
        remember(state.week, state.date) {
            state.week
                .filter { !it.date.isBefore(state.date) && it.date.isBefore(state.date.plusDays(DAYS_AHEAD)) }
                .groupBy { it.date }
                .toSortedMap()
                .entries
                .take(DAYS_SHOWN)
                .map { (day, meals) -> day to meals.sortedBy { it.type.hour } }
        }
    TonalBox(modifier, contentPadding = PaddingValues(bottom = if (days.isEmpty()) BoxPadding else Space.s4)) {
        BoxHeader(
            title = title,
            chevron = true,
            modifier =
                Modifier
                    .heightIn(min = TouchTarget)
                    .clickable(role = Role.Button) { onOpenPlan(null) }
                    .padding(horizontal = BoxPadding),
        )
        if (days.isEmpty()) {
            Text(
                stringResource(R.string.home_days_empty),
                style = AromaTheme.type.bodySmall,
                modifier = Modifier.padding(horizontal = BoxPadding),
            )
        }
        days.forEachIndexed { index, (day, meals) ->
            if (index > 0) Separator()
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpenPlan(day) }
                    .padding(horizontal = BoxPadding, vertical = Space.s12),
            ) {
                Text(dayName(day, state.date, locale), style = AromaTheme.type.meta)
                Text(
                    text = meals.joinToString(", ") { it.recipe?.name ?: it.title },
                    style = AromaTheme.type.body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Space.s4),
                )
            }
        }
    }
}

/** "Heute", "Morgen", else the weekday and date, such as "Do., 26.". */
@Composable
private fun dayName(day: LocalDate, today: LocalDate, locale: Locale): String =
    when (day) {
        today -> stringResource(R.string.home_today)
        today.plusDays(1) -> stringResource(R.string.home_tomorrow)
        else -> stringResource(R.string.home_week_day_free, weekdayShort(day, locale), day.dayOfMonth)
    }

/** Today and the six days after it. */
private const val DAYS_AHEAD = 7L
private const val DAYS_SHOWN = 5

@Composable
private fun ShoppingBox(title: String, open: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    LinkBox(R.drawable.ic_basket, title, onOpen, modifier) {
        RollingText(pluralStringResource(R.plurals.home_shopping_open, open, open), style = AromaTheme.type.meta)
    }
}

/** The list's first open items to tick off where they stand; its header opens the whole list. */
@Composable
private fun ItemsBox(
    title: String,
    listId: String,
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val items = state.items[listId].orEmpty()
    val open = items.count { !it.checked }
    TonalBox(modifier, contentPadding = PaddingValues(bottom = Space.s4)) {
        BoxHeader(
            title = title,
            meta = pluralStringResource(R.plurals.home_shopping_open, open, open),
            chevron = true,
            modifier =
                Modifier
                    .heightIn(min = TouchTarget)
                    .clickable(role = Role.Button) { actions.onOpenShopping(listId) }
                    .padding(horizontal = BoxPadding),
        )
        items.take(ITEMS_SHOWN).forEachIndexed { index, item ->
            if (index > 0) Separator(start = ItemSize.Regular.textEdge)
            ItemRow(item = item, checked = item.checked, onToggle = { actions.onToggleItem(listId, item) })
        }
    }
}

private const val ITEMS_SHOWN = 5

/** Lists today's ingredients at hand, e.g. "Mit Zucchini, Feta und Reis", or a hint when there are none. */
@Composable
private fun PantryBox(title: String, have: List<String>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    LinkBox(R.drawable.ic_pantry, title, onOpen, modifier) {
        Text(
            text = if (have.isEmpty()) stringResource(R.string.pantry_hint) else stringResource(R.string.pantry_with, spokenList(have)),
            style = AromaTheme.type.meta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A box that opens a page of its own: the [icon]'s mark, the [title] over its [meta] line, and a chevron. */
@Composable
private fun LinkBox(
    @DrawableRes icon: Int,
    title: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    meta: @Composable () -> Unit,
) {
    TonalBox(modifier, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircleMark(icon)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = Space.s12),
            ) {
                Text(title, style = AromaTheme.type.label)
                meta()
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = AromaTheme.colors.inkSecondary,
                modifier = Modifier.size(Glyph.control),
            )
        }
    }
}

/**
 * Twice as wide as tall: on a phone the week still shows under today's dish, and the photo grows with its box on
 * larger windows.
 */
internal const val TODAY_PHOTO = 2f
private const val LARGE_PHOTO = 4f / 3f

/** Cross-fades the rate prompt from one recipe to the next without animating its size; [roomAtOnce] times that. */
@Composable
private fun RatePromptSlot(toRate: RateReminder, actions: HomeActions, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = toRate,
        contentKey = { it.recipeId },
        transitionSpec = { fadeIn(Motion.state()) togetherWith fadeOut(Motion.edge()) using roomAtOnce() },
        modifier = modifier,
        label = "ratePrompt",
    ) { reminder -> RatePrompt(reminder, actions) }
}

/**
 * Snaps to the new size: at once when growing, and halfway into the fade-out when shrinking,
 * so the list closes up only over a box that has nearly faded.
 */
private fun roomAtOnce(): SizeTransform =
    SizeTransform(clip = false) { initial, target -> if (target.height < initial.height) snap(Motion.EDGE / 2) else snap() }

/** In-app rating prompt for the last cooked recipe, instead of a notification. */
@Composable
private fun RatePrompt(toRate: RateReminder, actions: HomeActions, modifier: Modifier = Modifier) {
    TonalBox(modifier, contentPadding = PaddingValues()) {
        Box {
            // Bottom gap matches the top once the stars' touch padding is subtracted.
            Row(Modifier.padding(start = BoxPadding, top = Space.s12, bottom = Space.s16 - ratingTouchInset(RateStarSize))) {
                RecipeImage(
                    image = toRate.photo,
                    size = PhotoSize.Small,
                    shape = AromaTheme.shapes.thumbnail,
                    fallbackIconSize = Glyph.control,
                    modifier =
                        Modifier
                            .padding(top = Space.s4)
                            .size(ThumbnailSize)
                            .clip(AromaTheme.shapes.thumbnail)
                            .clickable(onClickLabel = stringResource(R.string.home_open_recipe)) { actions.onOpenRecipe(toRate.recipeId) }
                            .semantics { contentDescription = toRate.name },
                )
                Spacer(Modifier.width(Space.s16))
                // Text clears the close button, but the stars may pass under it so five fit on small phones.
                Column(Modifier.weight(1f)) {
                    // A small line above the name, as in today's box.
                    Text(
                        text = stringResource(R.string.cook_rate_question),
                        style = AromaTheme.type.meta,
                        modifier = Modifier.padding(end = TouchTarget, bottom = EyebrowGap),
                    )
                    Text(
                        text = toRate.name,
                        style = AromaTheme.type.cardTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = TouchTarget),
                    )
                    RatingStars(
                        rating = toRate.stars?.toDouble(),
                        starSize = RateStarSize,
                        onRate = actions.onRateCooked,
                        // Aligns the first star's glyph, not its touch area, with the text.
                        modifier = Modifier.offset(x = -ratingTouchInset(RateStarSize)),
                    )
                }
            }
            IconButton(
                R.drawable.ic_close,
                stringResource(R.string.home_rate_dismiss),
                actions.onDismissReminder,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = Space.s4, end = Space.s4),
            )
        }
    }
}

private val RateStarSize = 28.dp
