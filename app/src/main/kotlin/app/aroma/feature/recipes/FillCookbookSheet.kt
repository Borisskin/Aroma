package app.aroma.feature.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aroma.R
import app.aroma.core.model.Cookbook
import app.aroma.core.model.Filing
import app.aroma.core.model.RecipeQuery
import app.aroma.core.model.RecipeSort
import app.aroma.core.model.RecipeSummary
import app.aroma.data.AromaError
import app.aroma.data.attempt
import app.aroma.data.repository.CookbookRepository
import app.aroma.data.repository.OrganizerRepository
import app.aroma.data.repository.RecipeRepository
import app.aroma.data.toAromaError
import app.aroma.feature.recipe.CookbookChoice
import app.aroma.ui.components.AromaBottomSheet
import app.aroma.ui.components.CheckCircle
import app.aroma.ui.components.PillField
import app.aroma.ui.components.PrimaryButton
import app.aroma.ui.components.RecipeRow
import app.aroma.ui.components.SheetFooter
import app.aroma.ui.components.Text
import app.aroma.ui.components.hideThen
import app.aroma.ui.components.rememberFullSheetState
import app.aroma.ui.theme.AromaTheme
import app.aroma.ui.theme.PageMargin
import app.aroma.ui.theme.Space
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A recipe as the cookbook holds it; [change] files it in or out, null where its rule cannot. */
data class FillChoice(val recipe: RecipeSummary, val held: Boolean, val change: Filing?)

/** [choices] is null until loaded, and stays null for a cookbook that is gone. */
data class FillCookbookUiState(val cookbook: Cookbook? = null, val query: String = "", val choices: List<FillChoice>? = null)

/** Every recipe by name, each filed in or out of the cookbook [id] with a tap, as from the recipe's own page. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class FillCookbookViewModel(
    private val recipes: RecipeRepository,
    cookbooks: CookbookRepository,
    organizers: OrganizerRepository,
    id: String,
) : ViewModel() {
    private val query = MutableStateFlow("")

    private val outbox = Channel<AromaError>(Channel.BUFFERED)
    val failures: Flow<AromaError> = outbox.receiveAsFlow()

    val state: StateFlow<FillCookbookUiState> =
        combine(
            cookbooks.cookbooks().map { books -> books.firstOrNull { it.id == id } }.distinctUntilChanged(),
            query
                .debounce { if (it.isEmpty()) 0L else SEARCH_SETTLE_MILLIS }
                .flatMapLatest { text -> recipes.recipes(RecipeQuery(search = text, sort = RecipeSort.Name)) },
            organizers.organizers(),
            query,
        ) { cookbook, found, known, text ->
            FillCookbookUiState(
                cookbook = cookbook,
                query = text,
                choices =
                    cookbook?.let { book ->
                        found.map { recipe ->
                            val choice = CookbookChoice.of(book, Filing(recipe.categories, recipe.tags), known, held = false)
                            FillChoice(recipe, choice.held == true, choice.change)
                        }
                    },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), FillCookbookUiState())

    fun search(text: String) {
        query.value = text
    }

    fun toggle(choice: FillChoice) {
        val change = choice.change ?: return
        viewModelScope.launch { attempt { recipes.file(choice.recipe.id, change) }.onFailure { outbox.send(it.toAromaError()) } }
    }

    private companion object {
        const val SEARCH_SETTLE_MILLIS = 250L

        /** Keeps reading through a turn of the device. */
        const val STOP_AFTER_MILLIS = 5_000L
    }
}

/** A recipe to pick: [held] in the collection; [canChange] is false where a tap cannot change that, as for a cookbook by rule. */
data class PickChoice(val recipe: RecipeSummary, val held: Boolean, val canChange: Boolean = true)

/**
 * Under the collection's [title], every recipe with a check for being in it; a tap puts it in or takes it out at once.
 * [choices] is null until loaded. Serves cookbooks and Home's lists alike.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickRecipesSheet(
    title: String,
    query: String,
    choices: List<PickChoice>?,
    onSearch: (String) -> Unit,
    onToggle: (PickChoice) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    AromaBottomSheet(
        onDismiss = onDismiss,
        title = title,
        modifier = modifier,
        sheetState = sheetState,
        meta = { Text(stringResource(R.string.cookbook_add_recipes), style = AromaTheme.type.bodySmall) },
    ) {
        PillField(
            value = query,
            onValueChange = onSearch,
            placeholder = stringResource(R.string.search_recipes_hint),
            modifier = Modifier.padding(horizontal = PageMargin),
        )
        val found = choices.orEmpty()
        if (choices != null && found.isEmpty()) {
            Text(
                text = stringResource(R.string.plan_search_empty),
                style = AromaTheme.type.bodySmall,
                modifier = Modifier.padding(start = PageMargin, end = PageMargin, top = Space.s16),
            )
        }
        LazyColumn(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(),
            contentPadding = PaddingValues(start = PageMargin, end = PageMargin, top = Space.s16),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            items(found, key = { it.recipe.id }) { choice ->
                RecipeRow(
                    title = choice.recipe.name,
                    image = choice.recipe.photo,
                    onClick = null,
                    trailing = { CheckCircle(choice.held) },
                    modifier =
                        Modifier.toggleable(
                            value = choice.held,
                            enabled = choice.canChange,
                            role = Role.Checkbox,
                            onValueChange = {
                                haptics.performHapticFeedback(
                                    if (choice.held) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                                )
                                onToggle(choice)
                            },
                        ),
                )
            }
        }
        SheetFooter {
            PrimaryButton(
                stringResource(R.string.action_done),
                onClick = { scope.hideThen(sheetState, onDismiss) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
