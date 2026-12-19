package app.aroma.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aroma.core.model.Meal
import app.aroma.core.model.MealPlanEntry
import app.aroma.core.model.Photo
import app.aroma.core.model.RecipeSummary
import app.aroma.core.model.ShoppingItem
import app.aroma.core.model.ShoppingList
import app.aroma.data.AromaError
import app.aroma.data.attempt
import app.aroma.data.reminder.RatingReminder
import app.aroma.data.repository.CookbookRepository
import app.aroma.data.repository.MealPlanRepository
import app.aroma.data.repository.OrganizerRepository
import app.aroma.data.repository.RecipeRepository
import app.aroma.data.repository.ShoppingRepository
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLook
import app.aroma.data.settings.SettingsRepository
import app.aroma.data.toAromaError
import app.aroma.feature.shopping.shoppingAisles
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Outcome of planning a suggestion for today. */
sealed interface HomeEvent {
    /** With [offerShopping], the recipe's ingredients are offered for the shopping list next. */
    data class Planned(val date: LocalDate, val recipe: RecipeSummary, val offerShopping: Boolean) : HomeEvent

    data class Failed(val error: AromaError) : HomeEvent
}

/** Each of Home's sections observes local data and updates live; data no section shows is not loaded. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val recipes: RecipeRepository,
    organizers: OrganizerRepository,
    private val mealPlans: MealPlanRepository,
    private val shopping: ShoppingRepository,
    private val settings: SettingsRepository,
    private val reminder: RatingReminder,
    cookbooks: CookbookRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState(greeting = greetingFor(LocalTime.now(clock)), date = LocalDate.now(clock)))
    val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

    private val outbox = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = outbox.receiveAsFlow()

    /** Recipe being rated from the card, which clears its own reminder once the rating is saved. */
    private var ratingInFlight: String? = null

    /** Items ticked off on Home, which stay in view struck through until Home is left. */
    private val ticked = MutableStateFlow(emptySet<String>())

    init {
        val today = LocalDate.now(clock)
        val meal = Meal.at(LocalTime.now(clock))
        val layout = settings.settings.map { it.home }.distinctUntilChanged()
        collect(layout) { copy(blocks = it) }
        val ideas =
            needs(layout) { it.kind == HomeKind.Today || it.kind == HomeKind.Ideas }.flatMapLatest { needed ->
                if (!needed) return@flatMapLatest flowOf(false to emptyList())
                organizers
                    .organizers()
                    .map { meal.namesIn(it) }
                    .distinctUntilChanged()
                    .flatMapLatest { names -> recipes.suggestions(names, today).map { names.isNotEmpty() to it } }
            }
        val plan = mealPlans.range(today.with(DayOfWeek.MONDAY), PLAN_DAYS)
        val sources = combine(cookbooks.cookbooks(), organizers.organizers(), shopping.lists(), ::HomeSources)
        // Shown together, so the page does not grow section by section as each loads.
        collect(combine(plan, recipes.count(), feeds(layout, today), sources, ideas, ::Loaded)) { loaded ->
            copy(
                week = loaded.plan,
                recipeCount = loaded.count,
                feeds = loaded.feeds,
                sources = loaded.sources,
                meal = meal,
                suggestionsForMeal = loaded.ideas.first,
                suggestions = loaded.ideas.second,
                isLoading = false,
            )
        }
        collect(needs(layout) { it.kind == HomeKind.Cookbooks }.flatMapLatest { if (it) cookbooks.covers() else flowOf(emptyList()) }) {
            copy(covers = it)
        }
        watchShopping(layout)
        collect(settings.settings.map { it.name }.distinctUntilChanged()) { copy(name = it) }
        collect(settings.settings.map { it.pantryOn(LocalDate.now(clock)) }.distinctUntilChanged()) { copy(pantry = it) }
        watchReminder()
    }

    private class Loaded(
        val plan: List<MealPlanEntry>,
        val count: Int,
        val feeds: Map<String, List<RecipeSummary>>,
        val sources: HomeSources,
        val ideas: Pair<Boolean, List<RecipeSummary>>,
    )

    private fun <T> collect(source: Flow<T>, apply: HomeUiState.(T) -> HomeUiState) {
        viewModelScope.launch { source.collect { value -> mutableState.update { it.apply(value) } } }
    }

    /** Whether any section of the [layout] is one [wanted]. */
    private fun needs(layout: Flow<List<HomeBlock>>, wanted: (HomeBlock) -> Boolean): Flow<Boolean> =
        layout.map { blocks -> blocks.any(wanted) }.distinctUntilChanged()

    /**
     * The recipes of each section that shows its own, by section id. Moving or renaming a section leaves them be; a
     * section added, removed or set to other recipes loads them all afresh.
     */
    private fun feeds(layout: Flow<List<HomeBlock>>, today: LocalDate): Flow<Map<String, List<RecipeSummary>>> =
        layout
            .map { blocks -> blocks.mapNotNull { block -> block.feed(today)?.let { block.id to it } }.toSet() }
            .distinctUntilChanged()
            .flatMapLatest { feeds ->
                if (feeds.isEmpty()) return@flatMapLatest flowOf(emptyMap())
                combine(feeds.map { (id, feed) -> recipes.recipes(feed, FEED_SIZE).map { id to it } }) { it.toMap() }
            }

    /** The current list, the open items of every list, and the items of those shown one by one. */
    private fun watchShopping(layout: Flow<List<HomeBlock>>) {
        val needed = needs(layout) { it.kind == HomeKind.Shopping }
        val current =
            needed
                .flatMapLatest { wanted ->
                    if (!wanted) return@flatMapLatest flowOf(null)
                    combine(shopping.lists(), settings.settings.map { it.lastShoppingList }.distinctUntilChanged()) { lists, preferred ->
                        (lists.firstOrNull { it.id == preferred } ?: lists.firstOrNull())?.id
                    }
                }.distinctUntilChanged()
        collect(current) { copy(currentList = it) }
        collect(needed.flatMapLatest { if (it) shopping.openCounts() else flowOf(emptyMap()) }) { copy(openItems = it) }
        val itemized =
            combine(layout, shopping.lists(), current) { blocks, lists, current ->
                blocks
                    .filter { it.kind == HomeKind.Shopping && it.look == HomeLook.Items }
                    .mapNotNull { block -> block.source?.takeIf { id -> lists.any { it.id == id } } ?: current }
                    .toSet()
            }.distinctUntilChanged()
        val items =
            itemized.flatMapLatest { ids ->
                if (ids.isEmpty()) return@flatMapLatest flowOf(emptyMap())
                combine(ids.map { id -> combine(shopping.list(id), ticked) { list, ticked -> id to list?.open(ticked).orEmpty() } }) {
                    it.toMap()
                }
            }
        collect(items) { copy(items = it) }
    }

    /** Open items in the list's aisle order, with those ticked off here still in their places. */
    private fun ShoppingList.open(ticked: Set<String>): List<ShoppingItem> = shoppingAisles(ticked).flatMap { it.items }

    /** Ticks an item off or back on; one ticked off stays in view until Home is left. */
    fun toggleItem(listId: String, item: ShoppingItem) {
        ticked.update { it + item.id }
        viewModelScope.launch {
            attempt {
                shopping.toggle(
                    listId,
                    item.id,
                )
            }.onFailure { outbox.send(HomeEvent.Failed(it.toAromaError())) }
        }
    }

    /** Leaving Home lets the items ticked off there go. */
    fun forgetTicked() = ticked.update { emptySet() }

    /** Shows the next of the day's random picks in the section [id]. */
    fun another(id: String) = mutableState.update { it.copy(rolls = it.rolls + (id to (it.rolls[id] ?: 0) + 1)) }

    /** Shows the rating reminder for the last cooked recipe until it is rated anywhere. */
    private fun watchReminder() {
        val due =
            reminder.pending.flatMapLatest { cooked ->
                cooked?.let { recipes.recipe(it.recipeId).map { recipe -> cooked to recipe } }
                    ?: flowOf(null)
            }
        viewModelScope.launch {
            due.collect { pair ->
                val (cooked, recipe) = pair ?: (null to null)
                // Rated elsewhere or deleted; a rating from this card clears the reminder itself.
                if (cooked != null && cooked.recipeId != ratingInFlight && (recipe == null || recipe.rating != null)) {
                    reminder.clear(cooked.recipeId)
                    return@collect
                }
                mutableState.update { state ->
                    state.copy(
                        toRate =
                            cooked?.let {
                                RateReminder(
                                    recipeId = it.recipeId,
                                    name = recipe?.name ?: it.name,
                                    photo = recipe?.photo ?: it.photoId?.let(::Photo),
                                    stars = state.toRate?.takeIf { shown -> shown.recipeId == it.recipeId }?.stars,
                                )
                            },
                    )
                }
            }
        }
    }

    fun rateCooked(stars: Int) {
        val toRate = state.value.toRate ?: return
        mutableState.update { it.copy(toRate = toRate.copy(stars = stars)) }
        ratingInFlight = toRate.recipeId
        viewModelScope.launch {
            attempt { recipes.rate(toRate.recipeId, stars) }.onFailure {
                ratingInFlight = null
                mutableState.update { it.copy(toRate = toRate) }
                return@launch
            }
            // Long enough to see the stars fill before the card goes.
            delay(THANKS_MILLIS)
            reminder.clear(toRate.recipeId)
            ratingInFlight = null
        }
    }

    fun dismissReminder() {
        val toRate = state.value.toRate ?: return
        viewModelScope.launch { reminder.clear(toRate.recipeId) }
    }

    /** Plans [recipe] for today's current meal. */
    fun planToday(recipe: RecipeSummary) {
        val today = LocalDate.now(clock)
        viewModelScope.launch {
            attempt { mealPlans.add(today, state.value.meal.mealType, recipe.id) }
                .onSuccess { outbox.send(HomeEvent.Planned(today, recipe, settings.settings.first().offerShopping)) }
                .onFailure { outbox.send(HomeEvent.Failed(it.toAromaError())) }
        }
    }

    companion object {
        private const val THANKS_MILLIS = 700L

        /** This week and the next, for the week and the days ahead. */
        private const val PLAN_DAYS = 14L

        fun greetingFor(time: LocalTime): Greeting =
            when (time.hour) {
                in 5..10 -> Greeting.Morning
                in 11..13 -> Greeting.Midday
                in 14..16 -> Greeting.Afternoon
                in 17..21 -> Greeting.Evening
                else -> Greeting.Night
            }
    }
}
