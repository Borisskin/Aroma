package app.aroma.core.model

import java.time.LocalDate

/** [MostMade] counts the times cooked in Aroma, then goes by the last time. */
enum class RecipeSort { Newest, Name, Rating, LastMade, MostMade, Random }

enum class OrganizerKind { Category, Tag }

/** Total minutes for a recipe to count as quick; titles state this number too, so change them together. */
const val QUICK_MINUTES = 30

/** Weeks since it was last cooked for a recipe to count as not cooked in a while. */
const val LONG_AGO_WEEKS = 4L

/** Any one of [categories] or of [tags] matches, but every filter that is set must hold. */
data class RecipeQuery(
    val search: String = "",
    val favoritesOnly: Boolean = false,
    /** Ids of categories. */
    val categories: List<String> = emptyList(),
    /** Ids of tags. */
    val tags: List<String> = emptyList(),
    /** Cookbook id. */
    val cookbook: String? = null,
    /** Category and tag names of one meal; any of them matches. */
    val mealNames: List<String> = emptyList(),
    /** Maximum total minutes. */
    val readyWithin: Int? = null,
    /** Only recipes last cooked before this day. */
    val cookedBefore: LocalDate? = null,
    val neverCooked: Boolean = false,
    /** Only recipes cooked at least this often; once counts a time cooked anywhere, more only those in Aroma. */
    val cookedAtLeast: Int? = null,
    /** Only recipes rated at least this many stars. */
    val minRating: Int? = null,
    /** Only these recipes, such as those pinned to a list on Home; none for an empty list. */
    val ids: List<String>? = null,
    val sort: RecipeSort = RecipeSort.Newest,
    /** The same seed gives the same [RecipeSort.Random] order. */
    val seed: String? = null,
)

data class Organizers(val categories: List<Organizer> = emptyList(), val tags: List<Organizer> = emptyList())
