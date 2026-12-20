package app.aroma.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.aroma.R
import app.aroma.core.model.RecipeSummary
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLayout
import app.aroma.data.settings.HomeOrder
import app.aroma.data.settings.has
import app.aroma.ui.components.AromaBottomSheet
import app.aroma.ui.components.ChoicePills
import app.aroma.ui.components.GroupHead
import app.aroma.ui.components.IconButton
import app.aroma.ui.components.LabeledTextField
import app.aroma.ui.components.NameDialog
import app.aroma.ui.components.PrimaryButton
import app.aroma.ui.components.RecipeRow
import app.aroma.ui.components.SettingsRow
import app.aroma.ui.components.SheetFooter
import app.aroma.ui.components.SheetGroup
import app.aroma.ui.components.SheetGroups
import app.aroma.ui.components.Text
import app.aroma.ui.components.animateRow
import app.aroma.ui.components.hideThen
import app.aroma.ui.components.rememberFullSheetState
import app.aroma.ui.components.rememberListReorder
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.BoxPadding
import app.aroma.ui.theme.Glyph
import app.aroma.ui.theme.Motion
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.Space
import app.aroma.ui.theme.TouchTarget
import app.aroma.ui.theme.layeredShadow

/** The kinds of section to choose from, in groups and in the order they are offered. */
private val Catalog =
    listOf(
        R.string.home_group_day to listOf(HomeKind.Today, HomeKind.Week, HomeKind.Shopping, HomeKind.Pantry, HomeKind.Rating),
        R.string.home_group_suggestions to
            listOf(
                HomeKind.Ideas,
                HomeKind.Quick,
                HomeKind.Newest,
                HomeKind.Random,
                HomeKind.NotCooked,
                HomeKind.LongAgo,
                HomeKind.CookedLately,
                HomeKind.CookedOften,
                HomeKind.TopRated,
            ),
        R.string.home_group_collections to
            listOf(HomeKind.Pinned, HomeKind.Saved, HomeKind.Cookbook, HomeKind.Category, HomeKind.Tag, HomeKind.Cookbooks),
    )

/** Needs a cookbook, category, tag or shopping list chosen before it is added. */
private val HomeKind.asksSource: Boolean get() = sourced || this == HomeKind.Shopping

/**
 * Every kind of section Home can take, each with what it shows. A cookbook, category, tag or shopping list is chosen
 * next, in the same sheet, and a new cookbook can be made there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAddSheet(
    blocks: List<HomeBlock>,
    sources: HomeSources,
    onAdd: (HomeKind, String?) -> Unit,
    onNewCookbook: (String) -> Unit,
    onNewList: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    var choosing by rememberSaveable { mutableStateOf<HomeKind?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var listNaming by rememberSaveable { mutableStateOf(false) }
    val add = { kind: HomeKind, source: String? -> scope.hideThen(sheetState) { onAdd(kind, source) } }
    BackHandler(enabled = choosing != null) { choosing = null }
    AromaBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(choosing?.nameRes() ?: R.string.home_edit_add),
        sheetState = sheetState,
    ) {
        AnimatedContent(
            targetState = choosing,
            transitionSpec = {
                fadeIn(Motion.after()) togetherWith fadeOut(Motion.edge()) using SizeTransform(clip = false) { _, _ -> Motion.state() }
            },
            label = "homeAddStep",
        ) { kind ->
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = Space.s16),
            ) {
                if (kind == null) {
                    Kinds(blocks, onPick = { picked ->
                        when {
                            // A list of its own starts with its name.
                            picked == HomeKind.Pinned -> listNaming = true

                            picked.asksSource -> choosing = picked

                            else -> add(picked, null)
                        }
                    })
                } else {
                    Sources(kind, blocks, sources, onPick = { add(kind, it) }, onNewCookbook = { naming = true })
                }
            }
        }
    }
    if (naming) {
        NameDialog(
            title = stringResource(R.string.cookbook_new),
            initial = "",
            confirmLabel = stringResource(R.string.action_add),
            onConfirm = { name ->
                naming = false
                scope.hideThen(sheetState) { onNewCookbook(name) }
            },
            onDismiss = { naming = false },
        )
    }
    if (listNaming) {
        NameDialog(
            title = stringResource(R.string.home_list_new),
            initial = "",
            confirmLabel = stringResource(R.string.action_add),
            onConfirm = { name ->
                listNaming = false
                scope.hideThen(sheetState) { onNewList(name) }
            },
            onDismiss = { listNaming = false },
        )
    }
}

/** Only what Home can take: a kind it has once already is left out, and so is a group with nothing left. */
@Composable
private fun Kinds(blocks: List<HomeBlock>, onPick: (HomeKind) -> Unit) {
    val groups = Catalog.map { (group, kinds) -> group to kinds.filterNot { it.once && blocks.has(it) } }.filter { it.second.isNotEmpty() }
    Column {
        groups.forEachIndexed { index, (group, kinds) -> KindGroup(stringResource(group), kinds, onPick, first = index == 0) }
    }
}

@Composable
private fun KindGroup(label: String, kinds: List<HomeKind>, onPick: (HomeKind) -> Unit, first: Boolean) {
    Column {
        GroupHead(
            text = label,
            modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = if (first) 0.dp else Space.s24),
        )
        kinds.forEach { kind ->
            SettingsRow(
                title = stringResource(kind.nameRes()),
                icon = kind.icon(),
                description = stringResource(kind.aboutRes()),
                onClick = { onPick(kind) },
                chevron = kind.asksSource,
                modifier = Modifier.padding(horizontal = PageMargin - BoxPadding),
            )
        }
    }
}

/** The cookbooks, categories, tags or shopping lists a section of [kind] can show; one shown already says so. */
@Composable
private fun Sources(
    kind: HomeKind,
    blocks: List<HomeBlock>,
    sources: HomeSources,
    onPick: (String?) -> Unit,
    onNewCookbook: () -> Unit,
) {
    val choices: List<Pair<String?, String>> =
        when (kind) {
            HomeKind.Cookbook -> sources.cookbooks.map { it.id to it.name }
            HomeKind.Category -> sources.organizers.categories.map { it.id to it.name }
            HomeKind.Tag -> sources.organizers.tags.map { it.id to it.name }
            else -> listOf(null to stringResource(R.string.home_list_current)) + sources.lists.map { it.id to it.name }
        }
    Column {
        if (choices.isEmpty() && kind != HomeKind.Cookbook) {
            Text(
                text = stringResource(if (kind == HomeKind.Category) R.string.home_no_categories else R.string.home_no_tags),
                style = AromaTheme.type.bodySmall,
                modifier = Modifier.padding(horizontal = PageMargin),
            )
        }
        choices.forEach { (id, name) ->
            val present = blocks.has(kind, id)
            SettingsRow(
                title = name,
                description = if (present) stringResource(R.string.home_already) else null,
                onClick = if (present) null else ({ onPick(id) }),
                chevron = false,
                titleColor = if (present) AromaTheme.colors.inkSecondary else AromaTheme.colors.ink,
                modifier = Modifier.padding(horizontal = PageMargin - BoxPadding),
            )
        }
        if (kind == HomeKind.Cookbook) {
            SettingsRow(
                title = stringResource(R.string.cookbook_new),
                icon = R.drawable.ic_add,
                onClick = onNewCookbook,
                chevron = false,
                titleColor = AromaTheme.colors.accent,
                modifier = Modifier.padding(horizontal = PageMargin - BoxPadding),
            )
        }
    }
}

/**
 * What can be changed about a section: its name, its look, the order of its recipes and the shopping list it shows.
 * A choice shows on Home at once, behind the sheet, and the name once the keyboard is done or the sheet closes. The
 * order by hand is set in a sheet of its own, which [onArrange] opens. A list of Home's own shows [count], the
 * recipes it holds, and [onPick] picks them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeBlockSheet(
    block: HomeBlock,
    sources: HomeSources,
    onChange: (HomeBlock) -> Unit,
    onArrange: (HomeBlock) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    count: Int = block.arranged.size,
    onPick: () -> Unit = {},
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val kind = block.kind
    val fallback = block.defaultTitle(sources)
    var name by rememberSaveable(block.id) { mutableStateOf(block.title.orEmpty()) }
    // A name like the section's own goes back to following it, in another language or after a cookbook is renamed.
    val named = { block.copy(title = HomeLayout.titleOf(name)?.takeIf { it != fallback }) }
    val keepName = { named().let { if (it.title != block.title) onChange(it) } }
    // Today and the rating prompt show no name of their own.
    val titled = kind != HomeKind.Today && kind != HomeKind.Rating
    AromaBottomSheet(
        onDismiss = {
            keepName()
            onDismiss()
        },
        title = block.shownTitle(sources),
        sheetState = sheetState,
        meta = { Text(stringResource(kind.aboutRes()), style = AromaTheme.type.bodySmall) },
        titleAction = {
            IconButton(R.drawable.ic_delete, stringResource(R.string.home_remove), { scope.hideThen(sheetState, onRemove) })
        },
    ) {
        SheetGroups {
            if (titled) {
                SheetGroup(stringResource(R.string.home_block_name)) {
                    LabeledTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = null,
                        placeholder = fallback,
                        modifier = Modifier.padding(horizontal = PageMargin),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions =
                            KeyboardActions(onDone = {
                                keepName()
                                focus.clearFocus()
                            }),
                    )
                }
            }
            // A list of its own is filled here as well as from each recipe.
            if (kind == HomeKind.Pinned) {
                SheetGroup(
                    title = stringResource(R.string.home_block_recipes),
                    actionLabel = stringResource(R.string.action_add),
                    onAction = { scope.hideThen(sheetState, onPick) },
                ) {
                    Text(
                        pluralStringResource(R.plurals.home_list_recipes, count, count),
                        style = AromaTheme.type.bodySmall,
                        modifier = Modifier.padding(horizontal = PageMargin),
                    )
                }
            }
            if (kind.looks.size > 1) {
                SheetGroup(stringResource(R.string.home_block_look)) {
                    ChoicePills(
                        options = kind.looks.map { stringResource(it.labelRes() ?: kind.nameRes()) },
                        selectedIndex = kind.looks.indexOf(block.look),
                        onSelect = { onChange(named().copy(look = kind.looks[it])) },
                    )
                }
            }
            if (kind.ordered) {
                SheetGroup(
                    title = stringResource(R.string.home_block_order),
                    actionLabel = if (block.order == HomeOrder.Own) stringResource(R.string.home_block_arrange) else null,
                    onAction = { scope.hideThen(sheetState) { onArrange(named()) } },
                ) {
                    ChoicePills(
                        options = HomeOrder.entries.map { stringResource(it.labelRes()) },
                        selectedIndex = HomeOrder.entries.indexOf(block.order),
                        onSelect = { onChange(named().copy(order = HomeOrder.entries[it])) },
                    )
                }
            }
            if (kind == HomeKind.Shopping) {
                val lists = listOf<String?>(null) + sources.lists.map { it.id }
                SheetGroup(stringResource(R.string.home_shopping_list)) {
                    ChoicePills(
                        options = listOf(stringResource(R.string.home_list_current)) + sources.lists.map { it.name },
                        selectedIndex = lists.indexOf(block.source).coerceAtLeast(0),
                        onSelect = { onChange(named().copy(source = lists[it])) },
                    )
                }
            }
        }
    }
}

/**
 * The recipes of a section in the order Home shows them, each moved by holding and dragging it, or by its handle at
 * once. The order is kept however the sheet closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeArrangeSheet(title: String, recipes: List<RecipeSummary>, onOrder: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val order = remember(recipes) { recipes.toMutableStateList() }
    val list = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val reorder =
        rememberListReorder(
            list = list,
            onMove = { from, to ->
                val start = order.indexOfFirst { it.id == from }
                val end = order.indexOfFirst { it.id == to }
                if (start >= 0 && end >= 0) {
                    order.add(end, order.removeAt(start))
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            },
            canMove = { _, to -> order.any { it.id == to } },
        )
    val close = {
        val ids = order.map { it.id }
        if (ids != recipes.map { it.id }) onOrder(ids)
        onDismiss()
    }
    val up = stringResource(R.string.shopping_move_up)
    val down = stringResource(R.string.shopping_move_down)
    AromaBottomSheet(
        onDismiss = close,
        title = title,
        sheetState = sheetState,
        meta = { Text(stringResource(R.string.home_arrange_hint), style = AromaTheme.type.bodySmall) },
    ) {
        if (order.isEmpty()) {
            Text(
                text = stringResource(R.string.collection_empty),
                style = AromaTheme.type.bodySmall,
                modifier = Modifier.padding(horizontal = PageMargin),
            )
        }
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(vertical = Space.s8),
        ) {
            itemsIndexed(order, key = { _, recipe -> recipe.id }) { index, recipe ->
                val lifted = reorder.isLifted(recipe.id)
                val lift by animateFloatAsState(if (reorder.held == recipe.id) 1f else 0f, Motion.state(), label = "recipeLift")
                val moves =
                    buildList {
                        if (index > 0) add(CustomAccessibilityAction(up) { order.add(index - 1, order.removeAt(index)).let { true } })
                        if (index <
                            order.lastIndex
                        ) {
                            add(CustomAccessibilityAction(down) { order.add(index + 1, order.removeAt(index)).let { true } })
                        }
                    }
                ArrangeRow(
                    recipe = recipe,
                    lift = { lift },
                    onHold = { if (reorder.lift(recipe.id)) haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onMove = reorder::drag,
                    onLetGo = reorder::drop,
                    modifier =
                        Modifier
                            .animateRow(this, glides = !lifted)
                            .zIndex(if (lifted) 1f else 0f)
                            .graphicsLayer { translationY = reorder.shift(recipe.id) }
                            .semantics { customActions = moves },
                )
            }
        }
        SheetFooter {
            PrimaryButton(
                stringResource(R.string.action_done),
                onClick = { scope.hideThen(sheetState, close) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** [lift] fades in the floating shadow while the row is held. */
@Composable
private fun ArrangeRow(
    recipe: RecipeSummary,
    lift: () -> Float,
    onHold: () -> Unit,
    onMove: (Float) -> Unit,
    onLetGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hold by rememberUpdatedState(onHold)
    val move by rememberUpdatedState(onMove)
    val letGo by rememberUpdatedState(onLetGo)
    val shape = AromaTheme.shapes.box
    val handle = stringResource(R.string.shopping_drag_hint)
    RecipeRow(
        title = recipe.name,
        image = recipe.photo,
        onClick = null,
        modifier =
            modifier
                .padding(horizontal = PageMargin - Space.s12)
                .layeredShadow(AromaTheme.shadows.menu, shape) { lift() }
                .clip(shape)
                .background(AromaTheme.colors.bar)
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { hold() },
                        onDrag = { change, amount ->
                            change.consume()
                            move(amount.y)
                        },
                        onDragEnd = { letGo() },
                        onDragCancel = { letGo() },
                    )
                }.padding(start = Space.s12, top = Space.s8, bottom = Space.s8),
        trailing = {
            Box(
                Modifier
                    .size(TouchTarget)
                    .semantics { contentDescription = handle }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { hold() },
                            onDrag = { change, amount ->
                                change.consume()
                                move(amount.y)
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
        },
    )
}
