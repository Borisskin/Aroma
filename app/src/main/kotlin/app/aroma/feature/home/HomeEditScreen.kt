package app.aroma.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.aroma.R
import app.aroma.data.settings.HomeBlock
import app.aroma.feature.shopping.moved
import app.aroma.ui.components.BackButton
import app.aroma.ui.components.BoxPart
import app.aroma.ui.components.EmptyState
import app.aroma.ui.components.LargeHeader
import app.aroma.ui.components.ListReorder
import app.aroma.ui.components.SEPARATOR
import app.aroma.ui.components.Separator
import app.aroma.ui.components.SettingsRow
import app.aroma.ui.components.SettingsTextEdge
import app.aroma.ui.components.Subtitle
import app.aroma.ui.components.Text
import app.aroma.ui.components.TextAction
import app.aroma.ui.components.TonalBoxPart
import app.aroma.ui.components.TopBar
import app.aroma.ui.components.TopBarHeight
import app.aroma.ui.components.animateRow
import app.aroma.ui.components.liftedShape
import app.aroma.ui.components.pageColumn
import app.aroma.ui.components.pageTop
import app.aroma.ui.components.rememberHeaderState
import app.aroma.ui.components.rememberListReorder
import app.aroma.ui.components.scrolledBeneath
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.BoxPadding
import app.aroma.ui.theme.EndSpace
import app.aroma.ui.theme.Glyph
import app.aroma.ui.theme.HeaderGap
import app.aroma.ui.theme.Motion
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.SectionGap
import app.aroma.ui.theme.Space
import app.aroma.ui.theme.TouchTarget
import app.aroma.ui.theme.layeredShadow

data class HomeEditActions(
    val onBack: () -> Unit = {},
    /** The sections in their new order, by id, once one is dropped in its place. */
    val onOrder: (List<String>) -> Unit = {},
    val onOpen: (HomeBlock) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onReset: () -> Unit = {},
)

/**
 * Home's sections in one box, in their order on Home. Holding a section and dragging moves it, its handle moves it at
 * once, and a tap opens what can be changed about it.
 */
@Composable
fun HomeEditScreen(state: HomeEditUiState, actions: HomeEditActions, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val header = rememberHeaderState()
    val title = stringResource(R.string.settings_home)
    val back: @Composable () -> Unit = { BackButton(actions.onBack) }
    // The order while a section is dragged, kept until Home has it.
    var dragged by remember { mutableStateOf<List<String>?>(null) }
    val blocks = remember(state.blocks, dragged) { state.blocks.inOrder(dragged) }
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
            startEdge = WindowInsets.pageTop.asPaddingValues().calculateTopPadding() + TopBarHeight,
        )
    LaunchedEffect(state.blocks) { if (reorder.held == null) dragged = null }
    val onDrop = {
        val order = dragged
        if (order != null && order != state.blocks.map { it.id }) actions.onOrder(order)
    }
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(bottom = EndSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                val count = state.blocks.size
                LargeHeader(
                    title = title,
                    state = header,
                    navigation = back,
                    subtitle =
                        if (state.isLoading) {
                            null
                        } else {
                            { Subtitle(pluralStringResource(R.plurals.settings_home_sections, count, count)) }
                        },
                    modifier =
                        Modifier
                            .pageColumn()
                            .padding(bottom = HeaderGap),
                )
            }
            if (!state.isLoading) {
                if (blocks.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            text = stringResource(R.string.home_edit_empty),
                            actionLabel = stringResource(R.string.home_edit_add),
                            onAction = actions.onAdd,
                            modifier = Modifier.animateRow(this).pageColumn(),
                        )
                    }
                } else {
                    itemsIndexed(blocks, key = { _, block -> block.id }, contentType = { _, _ -> "section" }) { index, block ->
                        val lifted = reorder.isLifted(block.id)
                        val lift by animateFloatAsState(if (reorder.held == block.id) 1f else 0f, Motion.state(), label = "sectionLift")
                        val part = BoxPart.of(index, blocks.size + 1)
                        val besideHeld =
                            reorder.held?.let { held -> held == block.id || (index > 0 && held == blocks[index - 1].id) } == true
                        TonalBoxPart(
                            part = part,
                            clip = !lifted,
                            modifier =
                                Modifier
                                    .animateRow(this, glides = !lifted)
                                    .zIndex(if (lifted) 1f else 0f)
                                    .pageColumn()
                                    .padding(horizontal = PageMargin),
                        ) {
                            if (index > 0) {
                                Separator(
                                    start = SettingsTextEdge,
                                    modifier = Modifier.graphicsLayer { alpha = if (besideHeld) 0f else 1f },
                                )
                            }
                            val shape = part.liftedShape(lift)
                            Box(
                                Modifier
                                    .graphicsLayer { translationY = reorder.shift(block.id) }
                                    .then(
                                        if (lifted) {
                                            Modifier
                                                .layeredShadow(
                                                    AromaTheme.shadows.menu,
                                                    shape,
                                                ) { lift }
                                                .clip(shape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                SectionRow(
                                    block = block,
                                    sources = state.sources,
                                    reorder = reorder,
                                    onOpen = { actions.onOpen(block) },
                                    onDrop = onDrop,
                                    moves = movesOf(blocks, index, actions.onOrder),
                                    // Opaque, so the row hides what it passes over; lifted, it turns a step lighter than the box.
                                    modifier = Modifier.background(lerp(AromaTheme.colors.surface, AromaTheme.colors.surfaceInBox, lift)),
                                )
                            }
                        }
                    }
                    item(key = "add") {
                        TonalBoxPart(
                            part = BoxPart.Bottom,
                            modifier =
                                Modifier
                                    .animateRow(this)
                                    .pageColumn()
                                    .padding(horizontal = PageMargin),
                        ) {
                            Separator(start = SettingsTextEdge)
                            SettingsRow(
                                title = stringResource(R.string.home_edit_add),
                                icon = R.drawable.ic_add,
                                onClick = actions.onAdd,
                                chevron = false,
                                titleColor = AromaTheme.colors.accent,
                            )
                        }
                    }
                    item(key = "hint") {
                        Text(
                            text = stringResource(R.string.home_edit_hint),
                            style = AromaTheme.type.bodySmall,
                            modifier =
                                Modifier
                                    .animateRow(this)
                                    .pageColumn()
                                    .padding(start = PageMargin + Space.s4, end = PageMargin + Space.s4, top = Space.s12),
                        )
                    }
                }
                item(key = "reset") {
                    Row(
                        Modifier
                            .animateRow(this)
                            .pageColumn()
                            .padding(start = PageMargin, end = PageMargin, top = SectionGap),
                    ) {
                        TextAction(stringResource(R.string.home_edit_reset), actions.onReset, icon = R.drawable.ic_refresh)
                    }
                }
            }
        }
        TopBar(
            title = title,
            collapsed = header.collapsed,
            raised = list.canScrollBackward,
            scrolled = list::scrolledBeneath,
            navigation = back,
        )
    }
}

/**
 * A section by its name, with what it is when it has a name of its own and how it looks, else what it shows. Holding
 * it drags it through [reorder]; its handle drags at once.
 */
@Composable
private fun SectionRow(
    block: HomeBlock,
    sources: HomeSources,
    reorder: ListReorder,
    onOpen: () -> Unit,
    onDrop: () -> Unit,
    moves: List<CustomAccessibilityAction>,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val drop by rememberUpdatedState(onDrop)
    val lift = {
        if (reorder.lift(block.id)) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val letGo = {
        reorder.drop()
        drop()
    }
    val what =
        when {
            block.title != null -> block.defaultTitle(sources)
            block.source != null && sources.name(block) != null -> stringResource(block.kind.nameRes())
            else -> null
        }
    val look = block.look.labelRes()?.let { stringResource(it) }
    val description = listOfNotNull(what, look).joinToString(SEPARATOR).ifEmpty { stringResource(block.kind.aboutRes()) }
    val handle = stringResource(R.string.shopping_drag_hint)
    Row(
        modifier =
            modifier
                .pointerInput(block.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { lift() },
                        onDrag = { change, amount ->
                            change.consume()
                            reorder.drag(amount.y)
                        },
                        onDragEnd = { letGo() },
                        onDragCancel = { letGo() },
                    )
                }.clickable(role = Role.Button, onClick = onOpen)
                .semantics { customActions = moves }
                .fillMaxWidth()
                .heightIn(min = SectionRowHeight)
                .padding(start = BoxPadding, top = Space.s12, bottom = Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(block.kind.icon()),
            contentDescription = null,
            tint = AromaTheme.colors.inkSecondary,
            modifier = Modifier.size(Glyph.control),
        )
        Spacer(Modifier.width(Space.s16))
        Column(Modifier.weight(1f)) {
            Text(block.shownTitle(sources), style = AromaTheme.type.body)
            Text(description, style = AromaTheme.type.bodySmall)
        }
        Box(
            Modifier
                .size(TouchTarget)
                .semantics { contentDescription = handle }
                .pointerInput(block.id) {
                    detectDragGestures(
                        onDragStart = { lift() },
                        onDrag = { change, amount ->
                            change.consume()
                            reorder.drag(amount.y)
                        },
                        onDragEnd = { letGo() },
                        onDragCancel = { letGo() },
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
}

/** Accessibility actions that move the section at [index] one place, as a drag would. */
@Composable
private fun movesOf(blocks: List<HomeBlock>, index: Int, onOrder: (List<String>) -> Unit): List<CustomAccessibilityAction> {
    val up = stringResource(R.string.shopping_move_up)
    val down = stringResource(R.string.shopping_move_down)
    return remember(blocks, index, up, down, onOrder) {
        val ids = blocks.map { it.id }
        buildList {
            if (index > 0) add(CustomAccessibilityAction(up) { onOrder(ids.moved(index, index - 1)).let { true } })
            if (index < ids.lastIndex) add(CustomAccessibilityAction(down) { onOrder(ids.moved(index, index + 1)).let { true } })
        }
    }
}

/** The sections in the order of [ids] while one is dragged; any not named keep theirs after them. */
internal fun List<HomeBlock>.inOrder(ids: List<String>?): List<HomeBlock> {
    if (ids == null) return this
    val byId = associateBy { it.id }
    return ids.mapNotNull(byId::get) + filter { it.id !in ids }
}

/** Two lines, as tall as a settings row with a description. */
private val SectionRowHeight = 64.dp
