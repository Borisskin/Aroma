package app.aroma.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Home's sections as stored, and as the settings of earlier versions set them up. */
class HomeLayoutTest {
    private fun kinds(blocks: List<HomeBlock>) = blocks.map { it.kind }

    @Test
    fun `Home starts with the day, then suggestions, and the settings of earlier versions keep the sections they showed`() {
        assertEquals(
            listOf(HomeKind.Today, HomeKind.Week, HomeKind.Pantry, HomeKind.Rating, HomeKind.Ideas, HomeKind.Quick, HomeKind.Newest),
            kinds(HomeLayout.DEFAULT),
        )
        assertEquals("the shopping list was hidden unless chosen", HomeLayout.DEFAULT, HomeLayout.legacy(null, null))
        assertEquals(
            listOf(HomeKind.Today, HomeKind.Shopping, HomeKind.Pantry, HomeKind.Rating, HomeKind.Ideas, HomeKind.Newest),
            kinds(HomeLayout.legacy(hidden = setOf("Week", "Quick"), shown = null)),
        )
        // Up to 1.0 the shown sections were stored, and the pantry was not yet one of them.
        assertEquals(
            listOf(HomeKind.Today, HomeKind.Pantry, HomeKind.Rating, HomeKind.Ideas),
            kinds(HomeLayout.legacy(hidden = null, shown = setOf("Today", "Ideas"))),
        )
        assertEquals(listOf("Shopping"), HomeLayout.hidden(HomeLayout.DEFAULT))
    }

    @Test
    fun `a layout reads back as written, names, looks, orders and hand-set orders included`() {
        val home =
            HomeLayout.DEFAULT
                .adding(HomeKind.Cookbook, "soups")
                .adding(HomeKind.Shopping, "weekly")
                .changing("quick") { it.copy(title = "Unter der Woche", look = HomeLook.Grid) }
                .let { blocks ->
                    val soups = blocks.first { it.kind == HomeKind.Cookbook }.id
                    blocks.changing(soups) { it.copy(order = HomeOrder.Own, arranged = listOf("b", "a")) }
                }

        assertEquals(home, HomeLayout.read(HomeLayout.write(home)))
    }

    @Test
    fun `what a later version adds is left out, and so are repeats, sections without their source and looks they cannot have`() {
        val text =
            """
            [
              {"id": "today", "kind": "Today", "look": "Compact"},
              {"id": "x", "kind": "Weather"},
              {"id": "today2", "kind": "Today"},
              {"id": "book", "kind": "Cookbook"},
              {"id": "week", "kind": "Week", "look": "Grid", "later": true},
              {"id": "week", "kind": "Quick"}
            ]
            """.trimIndent()

        val blocks = HomeLayout.read(text)!!

        assertEquals(listOf(HomeKind.Today, HomeKind.Week, HomeKind.Quick), kinds(blocks))
        assertEquals(HomeLook.Compact, blocks[0].look)
        assertEquals("a look the section cannot have falls back to its own", HomeLook.Strip, blocks[1].look)
        assertNotEquals("a repeated id is replaced", "week", blocks[2].id)
        assertNull(HomeLayout.read("not a layout"))
    }
}
