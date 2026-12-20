package app.aroma.feature.home

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.aroma.R
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLayout
import app.aroma.feature.shopping.moved
import app.aroma.ui.components.BalancedText
import app.aroma.ui.components.CompactButtonPadding
import app.aroma.ui.components.HeaderState
import app.aroma.ui.components.IconButton
import app.aroma.ui.components.IconButtonReach
import app.aroma.ui.components.LargeHeader
import app.aroma.ui.components.ListReorder
import app.aroma.ui.components.LocalBottomBarInset
import app.aroma.ui.components.PrimaryButton
import app.aroma.ui.components.RaiseTabBarOver
import app.aroma.ui.components.SEPARATOR
import app.aroma.ui.components.ScrollToTopFromTab
import app.aroma.ui.components.SectionTitle
import app.aroma.ui.components.Text
import app.aroma.ui.components.TextAction
import app.aroma.ui.components.TonalBox
import app.aroma.ui.components.TopBar
import app.aroma.ui.components.TopBarHeight
import app.aroma.ui.components.animateRow
import app.aroma.ui.components.gridColumns
import app.aroma.ui.components.pageColumn
import app.aroma.ui.components.pageTop
import app.aroma.ui.components.rememberHeaderState
import app.aroma.ui.components.rememberListReorder
import app.aroma.ui.components.scrolledBeneath
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.BoxGap
import app.aroma.ui.theme.EndSpace
import app.aroma.ui.theme.Glyph
import app.aroma.ui.theme.HeaderGap
import app.aroma.ui.theme.LocalTonalFill
import app.aroma.ui.theme.Motion
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.ReadingWidth
import app.aroma.ui.theme.SectionGap
import app.aroma.ui.theme.Space
import app.aroma.ui.theme.TouchTarget
import app.aroma.ui.theme.layeredShadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What Home's edit mode does with its sections; each change is kept at once. */
data class HomeEditActions(
    val onDone: () -> Unit = {},
    /** The sections in their new order, by id, once one is dropped in its place. */
    val onOrder: (List<String>) -> Unit = {},
    val onOpen: (HomeBlock) -> Unit = {},
    val onRemove: (HomeBlock) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onReset: () -> Unit = {},
)

/**
 * Home arranged where it stands: each section as it looks, a size smaller, on a card with a handle and a way to take
 * it off. Holding a card or dragging its handle moves it, a tap opens what can be changed about it, and every change
 * shows at once. [focus] is the section brought into view as the mode opens; a section added or put back is brought
 * into view and marked for a moment.
 */
@Composable
internal fun HomeEditMode(
    state: HomeUiState,
    actions: HomeEditActions,
    focus: String?,
    photoMax: Dp,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val header = rememberHeaderState()
    ScrollToTopFromTab(list)
    RaiseTabBarOver(list)
    BackHandler(onBack = actions.onDone)
    val shown = remember(state.blocks, state.sources) { state.blocks.filter(state.sources::has) }
    // The order while a section is dragged, kept until Home has it.
    var dragged by remember { mutableStateOf<List<String>?>(null) }
    val blocks = remember(shown, dragged) { shown.inOrder(dragged) }
    val haptics = LocalHapticFeedback.current
    val reorder =
        rememberListReorder(
            list = list,
            onMove = { from, to ->
                val ids = blocks.map { it.id }
                val start = ids.indexOf(from)
                val end = ids.indexOf(to)
                if (start >= 0 && end >= 0) {
                    dragged = ids.moved(start, end)
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            },
            canMove = { _, to -> blocks.any { it.id == to } },
            startEdge = WindowInsets.pageTop.asPaddingValues().calculateTopPadding(),
            endEdge = LocalBottomBarInset.current,
        )
    LaunchedEffect(state.blocks) { if (reorder.held == null) dragged = null }
    val marked = rememberMarked(list, shown, state.isLoading)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // Where the bar ends once the head has scrolled away, with a little room under it.
    val barBottom = with(density) { (WindowInsets.pageTop.getTop(density).toDp() + TopBarHeight + Space.s12).roundToPx() }
    // The same for every card and every order, so a card whose section is unchanged is not composed again while
    // another one is dragged past it.
    val latestBlocks by rememberUpdatedState(blocks)
    val latestShown by rememberUpdatedState(shown)
    val latestActions by rememberUpdatedState(actions)
    val cardActions =
        remember(list, scope, barBottom) {
            CardActions(
                onOpen = { block ->
                    // After the head, the card's own place.
                    val index = latestBlocks.indexOfFirst { it.id == block.id } + 1
                    scope.launch { list.bringUnder(index, barBottom) }
                    latestActions.onOpen(block)
                },
                onRemove = { block -> latestActions.onRemove(block) },
                onMove = { block, by ->
                    val ids = latestBlocks.map { it.id }
                    val from = ids.indexOf(block.id)
                    if (from >= 0 && from + by in ids.indices) latestActions.onOrder(ids.moved(from, from + by))
                },
                onDrop = {
                    val order = dragged
                    if (order != null && order != latestShown.map { it.id }) latestActions.onOrder(order)
                },
            )
        }
    LaunchedEffect(Unit) {
        val index = shown.indexOfFirst { it.id == focus }
        // The card before it peeks in above, so it is clear where the section stands.
        if (index > 0) list.scrollToItem(index)
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Each section is laid out as wide as on a phone's Home, or the page's column on a larger window.
        val wide = minOf(maxWidth, ReadingWidth)
        val page = HomePage(wide, gridColumns(wide - PageMargin * 2), photoMax)
        val parts =
            remember(state, page.gridColumns) {
                if (state.isLoading) emptyMap() else state.arrange(page.gridColumns).filterIsInstance<BlockPart>().associateBy { it.key }
            }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalBottomBarInset.current + EndSpace),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "head") { EditHead(actions.onDone, header, Modifier.pageColumn()) }
            if (blocks.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.home_edit_empty),
                        style = AromaTheme.type.bodySmall,
                        modifier =
                            Modifier
                                .animateRow(this)
                                .pageColumn()
                                .padding(start = PageMargin, end = PageMargin, bottom = BoxGap),
                    )
                }
            }
            itemsIndexed(blocks, key = { _, block -> block.id }, contentType = { _, _ -> "card" }) { index, block ->
                val id = block.id
                // Each card follows only its own lift, so lifting one composes no other.
                val held by remember(reorder, id) { derivedStateOf { reorder.held == id } }
                val lifted by remember(reorder, id) { derivedStateOf { reorder.isLifted(id) } }
                val lift = animateFloatAsState(if (held) 1f else 0f, Motion.state(), label = "cardLift")
                val flash = animateFloatAsState(if (marked == id) 1f else 0f, Motion.state(), label = "cardMark")
                SectionCard(
                    block = block,
                    part = parts[id],
                    state = state,
                    page = page,
                    reorder = reorder,
                    lift = { lift.value },
                    flash = { flash.value },
                    first = index == 0,
                    last = index == blocks.lastIndex,
                    actions = cardActions,
                    modifier =
                        Modifier
                            .animateRow(this, glides = !lifted)
                            .zIndex(if (lifted) 1f else 0f)
                            .pageColumn()
                            .padding(start = PageMargin, end = PageMargin, bottom = BoxGap),
                )
            }
            item(key = "add") {
                AddCard(
                    actions.onAdd,
                    Modifier
                        .animateRow(this)
                        .pageColumn()
                        .padding(horizontal = PageMargin),
                )
            }
            // Only once there is something to set back.
            if (state.blocks != HomeLayout.DEFAULT) {
                item(key = "reset") {
                    Box(
                        Modifier
                            .animateRow(this)
                            .pageColumn()
                            .padding(start = PageMargin, end = PageMargin, top = SectionGap),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextAction(stringResource(R.string.home_edit_reset), actions.onReset, icon = R.drawable.ic_refresh)
                    }
                }
            }
        }
        // Once the head scrolls away, its bar keeps the way out in reach, also after a jump past it.
        val away by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 } }
        TopBar(
            title = stringResource(R.string.home_customize),
            collapsed = header.collapsed || away,
            raised = list.canScrollBackward,
            scrolled = list::scrolledBeneath,
        ) {
            DoneButton(actions.onDone)
        }
    }
}

/** Scrolls the item at [index] up until it stands [top] pixels below the list's top, as far as the list goes. */
private suspend fun LazyListState.bringUnder(index: Int, top: Int) {
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) scrollToItem(index)
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    animateScrollBy((item.offset - top).toFloat(), Motion.state())
}

/**
 * The section that just came to Home, added or put back, for a moment after it is brought into view; null otherwise.
 * Moving, renaming or taking sections off marks none, nor does setting Home back, which changes many at once.
 */
@Composable
private fun rememberMarked(list: LazyListState, shown: List<HomeBlock>, loading: Boolean): String? {
    val ids = shown.map { it.id }
    var known by remember { mutableStateOf(ids.toSet()) }
    var marked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ids, loading) {
        val fresh = ids.toSet() - known
        known = ids.toSet()
        if (loading) return@LaunchedEffect
        val id = fresh.singleOrNull() ?: return@LaunchedEffect
        marked = id
        // After the head, the card's own place.
        list.animateScrollToItem(ids.indexOf(id) + 1)
        delay(MARK_MILLIS)
        marked = null
    }
    return marked
}

/**
 * "Customize Home" and how it works beside the button that ends the mode. As with Home's greeting, both keep to the
 * width beside the button, and the title is set as large as it fits there in the fewest lines.
 */
@Composable
private fun EditHead(onDone: () -> Unit, state: HeaderState, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.home_customize)
    val done = stringResource(R.string.action_done)
    BoxWithConstraints(modifier.padding(bottom = HeaderGap)) {
        val measurer = rememberTextMeasurer()
        val type = AromaTheme.type
        val density = LocalDensity.current
        val style =
            remember(title, done, type, maxWidth, density) {
                val button = measurer.measure(done, type.label).size.width + with(density) { (CompactButtonPadding * 2).roundToPx() }
                val beside = with(density) { (maxWidth - PageMargin * 2 - DoneGap).roundToPx() } - button
                fittedTitleStyle(measurer, title, listOf(type.display, type.recipeTitle), beside)
            }
        LargeHeader(
            title = title,
            titleStyle = style,
            state = state,
            // Lines of even length, so no word is left on a line of its own.
            subtitle = { BalancedText(stringResource(R.string.home_edit_hint), AromaTheme.type.subtitle) },
            subtitleBeside = true,
        ) {
            DoneButton(onDone, Modifier.padding(start = DoneGap - Space.s8))
        }
    }
}

/** Ends the mode; it stands on the page's edge in the head and in the bar alike. */
@Composable
private fun DoneButton(onDone: () -> Unit, modifier: Modifier = Modifier) {
    PrimaryButton(stringResource(R.string.action_done), onDone, modifier.padding(end = IconButtonReach), compact = true)
}

/** Between the head's title and the button beside it. */
private val DoneGap = Space.s16

/** What the cards do, the same for every card and every order. */
private class CardActions(
    val onOpen: (HomeBlock) -> Unit,
    val onRemove: (HomeBlock) -> Unit,
    /** Moves the section [by] places, as a drag would. */
    val onMove: (HomeBlock, by: Int) -> Unit,
    /** Keeps the order a drag left, once the card is let go. */
    val onDrop: () -> Unit,
)

/**
 * One section on its card: as it looks on Home, a size smaller and not to be tapped into, or, while it has nothing
 * to show, its name and when it will show. Beside it stand its handle and the button that takes it off Home.
 * [lift] and [flash] are read only while drawing, so neither composes the section again on every frame.
 */
@Composable
private fun SectionCard(
    block: HomeBlock,
    part: BlockPart?,
    state: HomeUiState,
    page: HomePage,
    reorder: ListReorder,
    lift: () -> Float,
    flash: () -> Float,
    first: Boolean,
    last: Boolean,
    actions: CardActions,
    modifier: Modifier = Modifier,
) {
    val colors = AromaTheme.colors
    val shape = AromaTheme.shapes.box
    val haptics = LocalHapticFeedback.current
    val start = {
        if (reorder.lift(block.id)) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val letGo = {
        reorder.drop()
        actions.onDrop()
    }
    val fill = { lerp(colors.surface, colors.accentSoft, flash()) }
    val title = block.shownTitle(state.sources)
    val described = listOf(title, summaryOf(block, state.sources)).joinToString(SEPARATOR)
    val removeLabel = stringResource(R.string.home_remove)
    val up = stringResource(R.string.shopping_move_up)
    val down = stringResource(R.string.shopping_move_down)
    // Moving one place as a drag would, for TalkBack.
    val spoken =
        remember(block, first, last, up, down, removeLabel, actions) {
            buildList {
                if (!first) add(CustomAccessibilityAction(up) { actions.onMove(block, -1).let { true } })
                if (!last) add(CustomAccessibilityAction(down) { actions.onMove(block, 1).let { true } })
                add(CustomAccessibilityAction(removeLabel) { actions.onRemove(block).let { true } })
            }
        }
    Row(
        modifier =
            modifier
                .graphicsLayer {
                    translationY = reorder.shift(block.id)
                    val grown = 1f + LIFT_GROWTH * lift()
                    scaleX = grown
                    scaleY = grown
                }
                // Draws nothing while the card rests.
                .layeredShadow(AromaTheme.shadows.menu, shape, top = { 0f }, alpha = lift)
                .clip(shape)
                .drawBehind { drawRect(fill()) }
                .pointerInput(block.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { start() },
                        onDrag = { change, amount ->
                            change.consume()
                            reorder.drag(amount.y)
                        },
                        onDragEnd = { letGo() },
                        onDragCancel = { letGo() },
                    )
                }.clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_edit_change)) { actions.onOpen(block) }
                .semantics {
                    contentDescription = described
                    customActions = spoken
                }.padding(top = Space.s8, bottom = Space.s12, end = Space.s4),
    ) {
        // Boxes inside, and the remove button's circle, stand out from the card as they do from a box.
        CompositionLocalProvider(LocalTonalFill provides colors.surfaceInBox) {
            // A section shorter than its handle and button stands in the middle beside them.
            Box(Modifier.weight(1f).align(Alignment.CenterVertically)) {
                Miniature(page.columnWidth, fadeTo = fill, modifier = Modifier.clearAndSetSemantics {}) {
                    if (part != null) HomePartView(part, state, Inert, page) else Waiting(block, title)
                }
                // Over the section, so a tap on any of it opens the card's sheet rather than what the section shows.
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
                )
            }
            Column {
                Handle(block.id, reorder, onStart = start, onEnd = letGo)
                IconButton(R.drawable.ic_remove, removeLabel, { actions.onRemove(block) })
            }
        }
    }
}

/** Drags its card at once, without the hold a card needs. */
@Composable
private fun Handle(key: String, reorder: ListReorder, onStart: () -> Unit, onEnd: () -> Unit) {
    Box(
        Modifier
            .size(TouchTarget)
            .pointerInput(key) {
                detectDragGestures(
                    onDragStart = { onStart() },
                    onDrag = { change, amount ->
                        change.consume()
                        reorder.drag(amount.y)
                    },
                    onDragEnd = { onEnd() },
                    onDragCancel = { onEnd() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_drag_handle),
            contentDescription = null,
            tint = AromaTheme.colors.inkSecondary,
            modifier = Modifier.size(Glyph.control),
        )
    }
}

/** A section with nothing to show yet: its title as on Home and one line on when it shows. */
@Composable
private fun Waiting(block: HomeBlock, title: String) {
    Column {
        SectionTitle(title)
        Text(
            stringResource(block.kind.waitsRes()),
            style = AromaTheme.type.bodySmall,
            modifier = Modifier.padding(horizontal = PageMargin),
        )
    }
}

/** Opens the sections there are to add, at the end of the cards. */
@Composable
private fun AddCard(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val accent = AromaTheme.colors.accent
    TonalBox(modifier, onClick = onAdd) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = accent, modifier = Modifier.size(Glyph.control))
            Spacer(Modifier.width(Space.s12))
            Text(stringResource(R.string.home_edit_add), style = AromaTheme.type.label, color = accent)
        }
    }
}

/**
 * [content] laid out [width] wide, as on Home, and drawn scaled down to the width there is, so a section keeps its
 * look, its lines and its number of cards in a row. Past [MiniatureMost] it is cut off and fades into [fadeTo].
 */
@Composable
private fun Miniature(width: Dp, fadeTo: () -> Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val fade: @Composable () -> Unit = {
        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val color = fadeTo()
                    drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0f), color)))
                },
        )
    }
    Layout(listOf(content, fade), modifier.clipToBounds()) { (sections, fades), constraints ->
        val full = width.roundToPx().coerceAtLeast(1)
        val scale = constraints.maxWidth / full.toFloat()
        val placeables = sections.map { it.measure(Constraints(minWidth = full, maxWidth = full)) }
        val natural = ((placeables.maxOfOrNull { it.height } ?: 0) * scale).roundToInt()
        val most = MiniatureMost.roundToPx()
        val height = minOf(natural, most)
        val faded =
            if (natural >
                most
            ) {
                fades.map { it.measure(Constraints.fixed(constraints.maxWidth, FadeHeight.roundToPx())) }
            } else {
                emptyList()
            }
        layout(constraints.maxWidth, height) {
            placeables.forEach { placeable ->
                placeable.placeWithLayer(0, 0) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
            faded.forEach { it.place(0, height - it.height) }
        }
    }
}

/** A card shows at most this much of its section, so several stand in view at once and a drag stays short. */
private val MiniatureMost = 240.dp
private val FadeHeight = 48.dp

/** What a card says beside its name for TalkBack: how the section looks, or what it shows where it has one look. */
@Composable
private fun summaryOf(block: HomeBlock, sources: HomeSources): String {
    val what = if (block.title != null) block.defaultTitle(sources) else null
    val look =
        block.look
            .labelRes()
            ?.takeIf { block.kind.looks.size > 1 }
            ?.let { stringResource(it) }
    return listOfNotNull(what, look).joinToString(SEPARATOR).ifEmpty { stringResource(block.kind.aboutRes()) }
}

/** The sections in the order of [ids] while one is dragged; any not named keep theirs after them. */
internal fun List<HomeBlock>.inOrder(ids: List<String>?): List<HomeBlock> {
    if (ids == null) return this
    val byId = associateBy { it.id }
    return ids.mapNotNull(byId::get) + filter { it.id !in ids }
}

/** When a section that shows nothing yet will show. */
@StringRes
private fun HomeKind.waitsRes(): Int =
    when (this) {
        HomeKind.Shopping -> R.string.home_waits_shopping

        HomeKind.Pantry -> R.string.home_waits_pantry

        HomeKind.Rating -> R.string.home_waits_rating

        HomeKind.Category, HomeKind.Tag -> R.string.home_waits_filed

        HomeKind.Cookbooks -> R.string.home_waits_cookbooks

        HomeKind.Today, HomeKind.Week, HomeKind.Saved, HomeKind.Cookbook, HomeKind.Pinned -> R.string.home_waits_first

        HomeKind.Ideas, HomeKind.Quick, HomeKind.Newest, HomeKind.Random, HomeKind.NotCooked, HomeKind.LongAgo,
        HomeKind.CookedLately, HomeKind.CookedOften, HomeKind.TopRated,
        -> R.string.home_waits_recipes
    }

/** The sections on the cards are not to be tapped into, so they do nothing. */
private val Inert = HomeActions()

/** A lifted card grows by this share, as if picked up. */
private const val LIFT_GROWTH = 0.02f

/** How long a section that came to Home stays marked. */
private const val MARK_MILLIS = 1_200L
