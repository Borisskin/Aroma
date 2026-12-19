package app.aroma.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aroma.core.model.FilingChoice
import app.aroma.core.model.RecipeSummary
import app.aroma.data.AromaError
import app.aroma.data.attempt
import app.aroma.data.repository.CookbookRepository
import app.aroma.data.repository.OrganizerRepository
import app.aroma.data.repository.RecipeRepository
import app.aroma.data.repository.ShoppingRepository
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLayout
import app.aroma.data.settings.HomeOrder
import app.aroma.data.settings.SettingsRepository
import app.aroma.data.settings.adding
import app.aroma.data.settings.changing
import app.aroma.data.settings.removing
import app.aroma.data.settings.restoring
import app.aroma.data.toAromaError
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class HomeEditUiState(
    /** Home's sections in their order, but for those whose cookbook, category or tag is gone. */
    val blocks: List<HomeBlock> = emptyList(),
    val sources: HomeSources = HomeSources(),
    val isLoading: Boolean = true,
)

sealed interface HomeEditEvent {
    /** [index] is where [block] stood, for putting it back. */
    data class Removed(val block: HomeBlock, val index: Int) : HomeEditEvent

    /** Home as it was before it was reset, for undoing that. */
    data class Reset(val before: List<HomeBlock>) : HomeEditEvent

    data class Failed(val error: AromaError) : HomeEditEvent
}

/** Every change is saved at once, so Home is as set here whenever it is shown. */
class HomeEditViewModel(
    private val settings: SettingsRepository,
    private val recipes: RecipeRepository,
    private val cookbooks: CookbookRepository,
    organizers: OrganizerRepository,
    shopping: ShoppingRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    val state: StateFlow<HomeEditUiState> =
        combine(
            settings.settings.map { it.home }.distinctUntilChanged(),
            combine(cookbooks.cookbooks(), organizers.organizers(), shopping.lists(), ::HomeSources),
        ) { blocks, sources -> HomeEditUiState(blocks.filter(sources::has), sources, isLoading = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), HomeEditUiState())

    private val outbox = Channel<HomeEditEvent>(Channel.BUFFERED)
    val events: Flow<HomeEditEvent> = outbox.receiveAsFlow()

    /** Puts the sections in the order of [ids]; any not named keep theirs after them. */
    fun order(ids: List<String>) =
        change { home ->
            ids.mapNotNull { id -> home.firstOrNull { it.id == id } } +
                home.filter { it.id !in ids }
        }

    fun add(kind: HomeKind, source: String? = null) = change { it.adding(kind, source) }

    /** Makes a cookbook, filed under a tag of its name like any new one, and puts it on Home. */
    fun addCookbook(name: String) {
        viewModelScope.launch {
            attempt { cookbooks.create(name, "", FilingChoice()) }
                .onSuccess { id -> settings.changeHome { it.adding(HomeKind.Cookbook, id) } }
                .onFailure { outbox.send(HomeEditEvent.Failed(it.toAromaError())) }
        }
    }

    fun change(id: String, change: (HomeBlock) -> HomeBlock) = change { it.changing(id, change) }

    /** Sets the recipes of the section [id] in the order of [ids] by hand. */
    fun arrange(id: String, ids: List<String>) = change(id) { it.copy(order = HomeOrder.Own, arranged = ids) }

    fun remove(id: String) {
        viewModelScope.launch {
            val home = settings.settings.first().home
            val index = home.indexOfFirst { it.id == id }
            if (index < 0) return@launch
            settings.changeHome { it.removing(id) }
            outbox.send(HomeEditEvent.Removed(home[index], index))
        }
    }

    /** Puts a removed section back where it stood. */
    fun restore(block: HomeBlock, index: Int) = change { it.restoring(block, index) }

    fun reset() {
        viewModelScope.launch {
            val before = settings.settings.first().home
            if (before == HomeLayout.DEFAULT) return@launch
            settings.setHome(HomeLayout.DEFAULT)
            outbox.send(HomeEditEvent.Reset(before))
        }
    }

    fun undoReset(before: List<HomeBlock>) = viewModelScope.launch { settings.setHome(before) }

    /** Every recipe of a section of chosen ones, those set by hand first, for setting their order. */
    fun members(block: HomeBlock): Flow<List<RecipeSummary>> =
        block.copy(order = HomeOrder.Own).feed(LocalDate.now(clock))?.let { recipes.recipes(it) } ?: flowOf(emptyList())

    private fun change(change: (List<HomeBlock>) -> List<HomeBlock>) = viewModelScope.launch { settings.changeHome(change) }

    private companion object {
        /** Keeps reading through a turn of the device. */
        const val STOP_AFTER_MILLIS = 5_000L
    }
}
