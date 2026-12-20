package app.aroma.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.aroma.core.model.LONG_AGO_WEEKS
import app.aroma.core.model.QUICK_MINUTES
import app.aroma.core.model.RecipeQuery
import app.aroma.core.model.RecipeSort
import app.aroma.core.model.RecipeSummary
import app.aroma.data.repository.RecipeRepository
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeOrder
import app.aroma.data.settings.SettingsRepository
import app.aroma.feature.recipes.RecipesUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

/** What a section's recipes come from; [arranged] is set for an order by hand. */
internal data class HomeFeed(val query: RecipeQuery, val arranged: List<String>? = null)

/**
 * The recipes a section shows, in its order, the same on Home and on the page with all of them. Suggestions change
 * daily but stay the same within a day, each section with its own seed so they differ. Null for a section that shows
 * no recipes of its own.
 */
internal fun HomeBlock.feed(today: LocalDate): HomeFeed? {
    fun daily(query: RecipeQuery, seed: String = id) = HomeFeed(query.copy(sort = RecipeSort.Random, seed = "$today-$seed"))

    fun ordered(query: RecipeQuery) =
        when (order) {
            HomeOrder.Own -> HomeFeed(query, arranged)
            HomeOrder.Daily -> daily(query)
            HomeOrder.Newest -> HomeFeed(query.copy(sort = RecipeSort.Newest))
            HomeOrder.Rating -> HomeFeed(query.copy(sort = RecipeSort.Rating))
            HomeOrder.Name -> HomeFeed(query.copy(sort = RecipeSort.Name))
        }
    val source = source.orEmpty()
    return when (kind) {
        HomeKind.Quick -> daily(RecipeQuery(readyWithin = QUICK_MINUTES), "quick")
        HomeKind.Newest -> HomeFeed(RecipeQuery(sort = RecipeSort.Newest))
        HomeKind.Random -> daily(RecipeQuery())
        HomeKind.NotCooked -> daily(RecipeQuery(neverCooked = true))
        HomeKind.LongAgo -> daily(RecipeQuery(cookedBefore = today.minusWeeks(LONG_AGO_WEEKS)))
        HomeKind.CookedLately -> HomeFeed(RecipeQuery(cookedAtLeast = 1, sort = RecipeSort.LastMade))
        HomeKind.CookedOften -> HomeFeed(RecipeQuery(cookedAtLeast = COOKED_OFTEN, sort = RecipeSort.MostMade))
        HomeKind.TopRated -> HomeFeed(RecipeQuery(minRating = TOP_RATED, sort = RecipeSort.Rating))
        HomeKind.Saved -> ordered(RecipeQuery(favoritesOnly = true))
        HomeKind.Cookbook -> ordered(RecipeQuery(cookbook = source))
        HomeKind.Category -> ordered(RecipeQuery(categories = listOf(source)))
        HomeKind.Tag -> ordered(RecipeQuery(tags = listOf(source)))
        HomeKind.Pinned -> ordered(RecipeQuery(ids = arranged))
        HomeKind.Today, HomeKind.Week, HomeKind.Shopping, HomeKind.Pantry, HomeKind.Rating, HomeKind.Ideas, HomeKind.Cookbooks -> null
    }
}

internal fun RecipeRepository.recipes(feed: HomeFeed, limit: Int? = null): Flow<List<RecipeSummary>> =
    if (feed.arranged != null) arranged(feed.query, feed.arranged, limit) else recipes(feed.query, limit)

/** All the recipes of the section [id] in its order, for the page a section's link opens; none once it is gone. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSectionViewModel(
    recipes: RecipeRepository,
    settings: SettingsRepository,
    id: String,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    val state: StateFlow<RecipesUiState> =
        settings.settings
            .map { app -> app.home.firstOrNull { it.id == id }?.feed(LocalDate.now(clock)) }
            .distinctUntilChanged()
            .flatMapLatest { feed -> feed?.let { recipes.recipes(it) } ?: flowOf(emptyList()) }
            .map { RecipesUiState(recipes = it, isLoading = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), RecipesUiState())
}

/** Keeps reading through a turn of the device. */
private const val STOP_AFTER_MILLIS = 5_000L

/** Times cooked for a recipe to count as cooked often. */
private const val COOKED_OFTEN = 2

/** Stars for a recipe to count among the best rated. */
private const val TOP_RATED = 4
