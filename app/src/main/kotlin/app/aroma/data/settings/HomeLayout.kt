package app.aroma.data.settings

import app.aroma.core.model.enumOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

/** What a section of Home shows; [own] is the look it starts with. */
enum class HomeKind(val own: HomeLook) {
    Today(HomeLook.Photo),
    Week(HomeLook.Strip),
    Shopping(HomeLook.Count),
    Pantry(HomeLook.Box),
    Rating(HomeLook.Box),
    Ideas(HomeLook.Row),
    Quick(HomeLook.List),
    Newest(HomeLook.Large),
    Random(HomeLook.Large),
    NotCooked(HomeLook.Row),
    LongAgo(HomeLook.List),
    CookedLately(HomeLook.Row),
    CookedOften(HomeLook.List),
    TopRated(HomeLook.Row),
    Saved(HomeLook.Row),
    Cookbook(HomeLook.Row),
    Category(HomeLook.Row),
    Tag(HomeLook.Row),
    Cookbooks(HomeLook.Row),

    /** A list of its own, holding the recipes pinned to it in [HomeBlock.arranged]; on this phone only, as Home is. */
    Pinned(HomeLook.Row),
    ;

    /** The looks to choose from, in the same order for every kind. */
    val looks: List<HomeLook>
        get() =
            when (this) {
                Today -> listOf(HomeLook.Photo, HomeLook.Compact)
                Week -> listOf(HomeLook.Strip, HomeLook.Days)
                Shopping -> listOf(HomeLook.Count, HomeLook.Items)
                Pantry, Rating -> listOf(HomeLook.Box)
                Cookbooks -> listOf(HomeLook.Row, HomeLook.Grid)
                else -> HomeLook.RECIPES
            }

    /** Shows recipes, one per card or row. */
    val showsRecipes: Boolean get() = looks == HomeLook.RECIPES

    /** Shows one cookbook, category or tag, named by [HomeBlock.source]. */
    val sourced: Boolean get() = this == Cookbook || this == Category || this == Tag

    /** Its recipes follow the [HomeOrder] chosen, a hand-made one included. */
    val ordered: Boolean get() = this == Saved || this == Pinned || sourced

    /** On Home at most once; cookbooks, categories, tags, shopping lists and lists of its own may each have several. */
    val once: Boolean get() = !sourced && this != Shopping && this != Pinned

    /** A tonal box for the day: what is planned, to buy, at hand or to rate. */
    val boxed: Boolean get() = this == Today || this == Week || this == Shopping || this == Pantry || this == Rating
}

enum class HomeLook {
    Row,
    List,
    Grid,
    Large,
    Photo,
    Compact,
    Strip,
    Days,
    Count,
    Items,
    Box,
    ;

    companion object {
        val RECIPES: List<HomeLook> = listOf(Row, List, Grid, Large)
    }
}

/** How a section of chosen recipes orders them; [Own] puts the ones set by hand first, then the newest. */
enum class HomeOrder { Own, Daily, Newest, Rating, Name }

/**
 * A section of Home. A null [title] keeps the default name, which follows the app's language or the name of the
 * [source]: a cookbook, category or tag, or a shopping list where null means the current one. [arranged] holds the
 * recipe ids in the order set by hand.
 */
data class HomeBlock(
    val id: String,
    val kind: HomeKind,
    val title: String? = null,
    val look: HomeLook = kind.own,
    val order: HomeOrder = HomeOrder.Own,
    val source: String? = null,
    val arranged: List<String> = emptyList(),
)

/** Home as it comes, and as it came before sections could be moved; ids are fixed so a reset keeps them. */
object HomeLayout {
    val DEFAULT: List<HomeBlock> =
        listOf(HomeKind.Today, HomeKind.Week, HomeKind.Pantry, HomeKind.Rating, HomeKind.Ideas, HomeKind.Quick, HomeKind.Newest)
            .map(::standard)

    /** Home's sections up to Aroma 1.5 in their order; the rating prompt was always shown. */
    private val LEGACY =
        listOf(
            HomeKind.Today,
            HomeKind.Week,
            HomeKind.Shopping,
            HomeKind.Pantry,
            HomeKind.Rating,
            HomeKind.Ideas,
            HomeKind.Quick,
            HomeKind.Newest,
        )

    /** Shown up to Aroma 1.0, when settings stored the shown sections. */
    private val FIRST = setOf("Today", "Week", "Shopping", "Ideas", "Quick", "Newest")

    fun standard(kind: HomeKind): HomeBlock = HomeBlock(id = kind.name.lowercase(), kind = kind)

    /** Home as settings up to Aroma 1.5 set it: by the [hidden] sections, or before that by the [shown] ones. */
    fun legacy(hidden: Set<String>?, shown: Set<String>?): List<HomeBlock> {
        val left = hidden ?: shown?.let { FIRST - it } ?: setOf(HomeKind.Shopping.name)
        return LEGACY.filter { it.name !in left }.map(::standard)
    }

    /** The sections up to Aroma 1.5 that [blocks] leaves out, for backups an older version reads. */
    fun hidden(blocks: List<HomeBlock>): List<String> =
        (LEGACY - HomeKind.Rating).filter { kind -> blocks.none { it.kind == kind } }.map { it.name }

    private val Format =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    fun write(blocks: List<HomeBlock>): String = Format.encodeToString(ListSerializer(HomeBlockRecord.serializer()), blocks.map(::record))

    /** Null when [text] cannot be read at all; sections this version does not know are left out. */
    fun read(text: String): List<HomeBlock>? =
        runCatching { Format.decodeFromString(ListSerializer(HomeBlockRecord.serializer()), text) }
            .getOrNull()
            ?.let(::blocks)

    internal fun record(block: HomeBlock) =
        HomeBlockRecord(
            id = block.id,
            kind = block.kind.name,
            title = block.title,
            look = block.look.name,
            order = block.order.name.takeIf { block.kind.ordered },
            source = block.source,
            arranged = block.arranged.takeIf { it.isNotEmpty() && block.kind.ordered },
        )

    /** Leaves out what this version does not know, sections without their source, and repeats. */
    internal fun blocks(records: List<HomeBlockRecord>): List<HomeBlock> {
        val ids = mutableSetOf<String>()
        val kept = mutableListOf<HomeBlock>()
        for (record in records) {
            val kind = enumOrNull<HomeKind>(record.kind) ?: continue
            if (kind.sourced && record.source.isNullOrBlank()) continue
            val block =
                HomeBlock(
                    id = record.id.takeIf { it.isNotBlank() && it !in ids } ?: UUID.randomUUID().toString(),
                    kind = kind,
                    title = record.title?.let(::titleOf),
                    look = enumOrNull<HomeLook>(record.look)?.takeIf { it in kind.looks } ?: kind.own,
                    order = enumOrNull<HomeOrder>(record.order) ?: HomeOrder.Own,
                    source = record.source?.takeIf { it.isNotBlank() },
                    arranged = record.arranged.orEmpty().distinct(),
                )
            if (kept.any { it.sameAs(block.kind, block.source) }) continue
            ids += block.id
            kept += block
        }
        return kept
    }

    /** A name on one line, or null for the default; anything longer than [MAX_TITLE] is a mistake, not a name. */
    fun titleOf(text: String): String? =
        text
            .replace(Spaces, " ")
            .trim()
            .take(MAX_TITLE)
            .takeIf { it.isNotEmpty() }

    private const val MAX_TITLE = 60
    private val Spaces = Regex("""\s+""")
}

/** Whether this section shows [kind] from [source], so a second one would repeat it; a list of its own never repeats one. */
fun HomeBlock.sameAs(kind: HomeKind, source: String?): Boolean =
    this.kind == kind && kind != HomeKind.Pinned && (kind.once || this.source == source)

fun List<HomeBlock>.has(kind: HomeKind, source: String? = null): Boolean = any { it.sameAs(kind, source) }

/** Adds a section for [kind] at the end, unless Home has it already. */
fun List<HomeBlock>.adding(kind: HomeKind, source: String? = null): List<HomeBlock> {
    if (has(kind, source)) return this
    val block = if (kind.once && none { it.id == HomeLayout.standard(kind).id }) HomeLayout.standard(kind) else null
    return this + (block ?: HomeBlock(id = UUID.randomUUID().toString(), kind = kind, source = source))
}

/** Adds a section for [kind] where it is seen first, after the boxes Home opens with, unless Home has it already. */
fun List<HomeBlock>.pinning(kind: HomeKind, source: String? = null): List<HomeBlock> {
    val added = adding(kind, source)
    if (added.size == size) return this
    val at = indexOfFirst { !it.kind.boxed }.takeIf { it >= 0 } ?: size
    return toMutableList().apply { add(at, added.last()) }
}

fun List<HomeBlock>.removing(id: String): List<HomeBlock> = filterNot { it.id == id }

/** Puts a removed section back at [index], unless Home has it again. */
fun List<HomeBlock>.restoring(block: HomeBlock, index: Int): List<HomeBlock> =
    if (any { it.id == block.id || it.sameAs(block.kind, block.source) }) {
        this
    } else {
        toMutableList().apply { add(index.coerceIn(0, size), block) }
    }

/**
 * A list of its own named [name], holding [recipes] in that order. [first] puts it where Home is seen first, after the
 * boxes Home opens with, as for one made while pinning a recipe; else it comes last.
 */
fun List<HomeBlock>.addingList(name: String, recipes: List<String> = emptyList(), first: Boolean = false): List<HomeBlock> {
    val list =
        HomeBlock(
            id = UUID.randomUUID().toString(),
            kind = HomeKind.Pinned,
            title = HomeLayout.titleOf(name),
            arranged = recipes.distinct(),
        )
    if (!first) return this + list
    val at = indexOfFirst { !it.kind.boxed }.takeIf { it >= 0 } ?: size
    return toMutableList().apply { add(at, list) }
}

/** Pins [recipe] to the list [id], first in it so it shows straight away, or takes it out of the list. */
fun List<HomeBlock>.togglingRecipe(id: String, recipe: String): List<HomeBlock> =
    changing(id) { list ->
        list.copy(arranged = if (recipe in list.arranged) list.arranged - recipe else listOf(recipe) + list.arranged)
    }

fun List<HomeBlock>.moving(from: Int, to: Int): List<HomeBlock> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/** Changes the section [id], if Home still has it. */
fun List<HomeBlock>.changing(id: String, change: (HomeBlock) -> HomeBlock): List<HomeBlock> = map { if (it.id == id) change(it) else it }

/** As stored in the settings and in backups; names, not enums, so a section a later version adds is skipped, not fatal. */
@Serializable
internal data class HomeBlockRecord(
    val id: String,
    val kind: String,
    val title: String? = null,
    val look: String? = null,
    val order: String? = null,
    val source: String? = null,
    val arranged: List<String>? = null,
)
