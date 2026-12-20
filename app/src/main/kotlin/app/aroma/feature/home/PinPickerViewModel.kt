package app.aroma.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aroma.core.model.RecipeQuery
import app.aroma.core.model.RecipeSort
import app.aroma.data.repository.RecipeRepository
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.SettingsRepository
import app.aroma.data.settings.togglingRecipe
import app.aroma.feature.recipes.PickChoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [list] is null once it is gone; [choices] is null until loaded. */
data class PinPickerUiState(val list: HomeBlock? = null, val query: String = "", val choices: List<PickChoice>? = null)

/** Every recipe by name, each pinned to Home's list [id] or taken out of it with a tap. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class PinPickerViewModel(recipes: RecipeRepository, private val settings: SettingsRepository, private val id: String) : ViewModel() {
    private val query = MutableStateFlow("")

    val state: StateFlow<PinPickerUiState> =
        combine(
            settings.settings.map { app -> app.home.firstOrNull { it.id == id } }.distinctUntilChanged(),
            query
                .debounce { if (it.isEmpty()) 0L else SEARCH_SETTLE_MILLIS }
                .flatMapLatest { text -> recipes.recipes(RecipeQuery(search = text, sort = RecipeSort.Name)) },
            query,
        ) { list, found, text ->
            PinPickerUiState(list, text, list?.let { pinned -> found.map { PickChoice(it, it.id in pinned.arranged) } })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), PinPickerUiState())

    fun search(text: String) {
        query.value = text
    }

    fun toggle(recipe: String) = viewModelScope.launch { settings.changeHome { it.togglingRecipe(id, recipe) } }

    private companion object {
        const val SEARCH_SETTLE_MILLIS = 250L

        /** Keeps reading through a turn of the device. */
        const val STOP_AFTER_MILLIS = 5_000L
    }
}
