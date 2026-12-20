package app.aroma.feature.home

import app.aroma.core.model.RecipeQuery
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.testing.LocalData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Home's lists of its own show the recipes pinned to them, and count only those still here. */
@RunWith(RobolectricTestRunner::class)
class PinnedListsTest {
    private val local = LocalData()

    @After
    fun tearDown() = local.close()

    @Test
    fun listsShowAndCountOnlyRecipesStillHere() =
        runBlocking {
            val soup = local.recipes.create("Soup")
            val salad = local.recipes.create("Salad")
            val cake = local.recipes.create("Cake")
            val treats = HomeBlock("treats", HomeKind.Pinned, title = "Treats", arranged = listOf(cake, soup))
            val empty = HomeBlock("empty", HomeKind.Pinned, title = "Empty")
            val saved = HomeBlock("saved", HomeKind.Saved)

            val shown =
                local.recipes
                    .recipes(RecipeQuery(ids = treats.arranged))
                    .first()
                    .map { it.name }
            assertEquals(setOf("Cake", "Soup"), shown.toSet())
            assertEquals(emptyList<String>(), local.recipes.recipes(RecipeQuery(ids = emptyList())).first())

            local.recipes.delete(soup)
            val lists = local.recipes.pinnedLists(flowOf(listOf(treats, saved, empty))).first()
            assertEquals(listOf(PinnedList(treats, 1), PinnedList(empty, 0)), lists)
            assertEquals(setOf(cake, salad), local.recipes.existing(setOf(soup, salad, cake)).first())
        }
}
