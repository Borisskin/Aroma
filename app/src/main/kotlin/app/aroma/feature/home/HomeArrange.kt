package app.aroma.feature.home

import app.aroma.core.model.RecipeSummary
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLook

/** What Home sets on its page, in order. */
internal sealed interface HomePart {
    val key: String

    /** A tonal box stands [app.aroma.ui.theme.BoxGap] under another; everything else [app.aroma.ui.theme.SectionGap]. */
    val box: Boolean

    /** Runs across both columns of a wide window. */
    val wide: Boolean
}

/** Before the first recipe, the box that brings it. */
internal data object FirstRecipePart : HomePart {
    override val key = "first"
    override val box = true
    override val wide = false
}

/** A section and the recipes it shows: today's suggestions, or a section's recipes, none where it has none. */
internal data class BlockPart(val block: HomeBlock, val recipes: List<RecipeSummary> = emptyList()) : HomePart {
    override val key get() = block.id
    override val box get() = block.kind.boxed
    override val wide get() =
        (recipes.isNotEmpty() && (block.look == HomeLook.Row || block.look == HomeLook.Grid)) ||
            block.kind == HomeKind.Cookbooks
}

/**
 * Home's page from top to bottom, leaving out what has nothing to show. The chosen recipes of cookbooks, categories,
 * tags and the saved ones show in full; suggestions are filled from the top without a recipe those or today's plan
 * already show, and are left out below the least they make sense with. [columns] is the number in a row of the grid.
 */
internal fun HomeUiState.arrange(columns: Int): List<HomePart> {
    val shown = blocks.filter { sources.has(it) }
    val seen = mutableSetOf<String>()
    if (shown.any { it.kind == HomeKind.Today }) seen += todays.mapNotNull { it.recipe?.id }
    val chosen = shown.filter { it.kind.ordered }.associate { it.id to feeds[it.id].orEmpty().take(it.look.most(columns, chosen = true)) }
    chosen.values.forEach { recipes -> seen += recipes.map { it.id } }

    fun pick(from: List<RecipeSummary>, most: Int, least: Int): List<RecipeSummary> {
        val picked = from.filter { it.id !in seen }.distinctBy { it.id }.take(most)
        if (picked.size < least) return emptyList()
        seen += picked.map { it.id }
        return picked
    }

    fun suggested(block: HomeBlock, from: List<RecipeSummary>): BlockPart? =
        pick(from, block.look.most(columns, chosen = false), block.look.least).takeIf { it.isNotEmpty() }?.let { BlockPart(block, it) }

    val parts = mutableListOf<HomePart>()
    if (!hasRecipes) parts += FirstRecipePart
    for (block in shown) {
        parts +=
            when (block.kind) {
                // Before the first recipe, today shows only what is planned, and the first box takes its place.
                HomeKind.Today -> {
                    if (!hasRecipes && todays.isEmpty()) continue
                    BlockPart(block, if (todays.isEmpty()) pick(suggestions, TODAY_SUGGESTIONS, 1) else emptyList())
                }

                HomeKind.Week -> {
                    BlockPart(block)
                }

                HomeKind.Shopping -> {
                    val list = listIdOf(block) ?: continue
                    val open = if (block.look == HomeLook.Items) items[list].orEmpty().size else openItems[list] ?: 0
                    if (open == 0) continue
                    BlockPart(block)
                }

                // Only useful once there are a few recipes to match.
                HomeKind.Pantry -> {
                    if (recipeCount < SECTION_LEAST) continue
                    BlockPart(block)
                }

                HomeKind.Rating -> {
                    if (toRate == null) continue
                    BlockPart(block)
                }

                HomeKind.Cookbooks -> {
                    if (covers.isEmpty()) continue
                    BlockPart(block)
                }

                HomeKind.Ideas -> {
                    suggested(block, suggestions) ?: continue
                }

                // Another one turns the day's pick on by a whole section.
                HomeKind.Random -> {
                    val pool = feeds[block.id].orEmpty()
                    val turn = if (pool.isEmpty()) 0 else (rolls[block.id] ?: 0) * block.look.most(columns, chosen = false) % pool.size
                    suggested(block, pool.drop(turn) + pool.take(turn)) ?: continue
                }

                // Saved recipes, cookbooks and lists say how to fill them; a category or tag without recipes has nothing to say.
                HomeKind.Saved, HomeKind.Cookbook, HomeKind.Pinned, HomeKind.Category, HomeKind.Tag -> {
                    val recipes = chosen[block.id].orEmpty()
                    if (recipes.isEmpty() && (!hasRecipes || block.kind == HomeKind.Category || block.kind == HomeKind.Tag)) continue
                    BlockPart(block, recipes)
                }

                HomeKind.Quick, HomeKind.Newest, HomeKind.NotCooked, HomeKind.LongAgo, HomeKind.CookedLately, HomeKind.CookedOften,
                HomeKind.TopRated,
                -> {
                    suggested(block, feeds[block.id].orEmpty()) ?: continue
                }
            }
    }
    return parts
}

/** The list a shopping section shows: its own while it is there, else the current one. */
internal fun HomeUiState.listIdOf(block: HomeBlock): String? =
    block.source?.takeIf { id -> sources.lists.any { it.id == id } } ?: currentList

/** Recipes a section of this look shows: more of the ones chosen, as they are few and wanted, than of suggestions. */
internal fun HomeLook.most(columns: Int, chosen: Boolean): Int =
    when (this) {
        HomeLook.Row -> if (chosen) CHOSEN_ROW else SUGGESTED_ROW
        HomeLook.List -> if (chosen) CHOSEN_LIST else SUGGESTED_LIST
        HomeLook.Grid -> GRID_ROWS * columns
        HomeLook.Large -> 1
        else -> 0
    }

/** Fewer suggestions than this would look like a mistake; one large recipe is enough. */
internal val HomeLook.least: Int get() = if (this == HomeLook.Large) 1 else SECTION_LEAST

private const val TODAY_SUGGESTIONS = 3
private const val SUGGESTED_ROW = 8
private const val CHOSEN_ROW = 12
private const val SUGGESTED_LIST = 3
private const val CHOSEN_LIST = 5
private const val GRID_ROWS = 2
private const val SECTION_LEAST = 3

/** Recipes loaded for each section, enough for a row of chosen ones or two of a wide grid. */
internal const val FEED_SIZE = 12
