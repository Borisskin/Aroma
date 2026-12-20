package app.aroma.feature.home

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.aroma.R
import app.aroma.core.model.Cookbook
import app.aroma.core.model.Organizers
import app.aroma.core.model.ShoppingListInfo
import app.aroma.data.settings.HomeBlock
import app.aroma.data.settings.HomeKind
import app.aroma.data.settings.HomeLook
import app.aroma.data.settings.HomeOrder

/** The cookbooks, categories, tags and shopping lists Home's sections may show. */
data class HomeSources(
    val cookbooks: List<Cookbook> = emptyList(),
    val organizers: Organizers = Organizers(),
    val lists: List<ShoppingListInfo> = emptyList(),
) {
    /** The name of the cookbook, category, tag or list [block] shows; null where it names none or it is gone. */
    fun name(block: HomeBlock): String? {
        val source = block.source ?: return null
        return when (block.kind) {
            HomeKind.Cookbook -> cookbooks.firstOrNull { it.id == source }?.name
            HomeKind.Category -> organizers.categories.firstOrNull { it.id == source }?.name
            HomeKind.Tag -> organizers.tags.firstOrNull { it.id == source }?.name
            HomeKind.Shopping -> lists.firstOrNull { it.id == source }?.name
            else -> null
        }
    }

    /** False for a section whose cookbook, category or tag is gone; it waits, unseen, in case it comes back. */
    fun has(block: HomeBlock): Boolean = !block.kind.sourced || name(block) != null

    fun cookbook(block: HomeBlock): Cookbook? = cookbooks.firstOrNull { it.id == block.source }.takeIf { block.kind == HomeKind.Cookbook }
}

/** The section's own name, else the name of what it shows. */
@Composable
fun HomeBlock.shownTitle(sources: HomeSources): String = title ?: defaultTitle(sources)

/** As [shownTitle], outside of composition, such as for a message. */
fun HomeBlock.titleIn(sources: HomeSources, resources: Resources): String =
    title ?: sources.name(this) ?: resources.getString(kind.nameRes())

/** The name a section goes by until it is given one. */
@Composable
fun HomeBlock.defaultTitle(sources: HomeSources): String = sources.name(this) ?: stringResource(kind.nameRes())

@StringRes
fun HomeKind.nameRes(): Int =
    when (this) {
        HomeKind.Today -> R.string.home_today
        HomeKind.Week -> R.string.home_this_week
        HomeKind.Shopping -> R.string.home_shopping_list
        HomeKind.Pantry -> R.string.pantry_title
        HomeKind.Rating -> R.string.home_kind_rating
        HomeKind.Ideas -> R.string.home_ideas
        HomeKind.Quick -> R.string.home_quick
        HomeKind.Newest -> R.string.home_newest
        HomeKind.Random -> R.string.home_kind_random
        HomeKind.NotCooked -> R.string.home_kind_not_cooked
        HomeKind.LongAgo -> R.string.recipes_long_ago
        HomeKind.CookedLately -> R.string.home_kind_cooked_lately
        HomeKind.CookedOften -> R.string.home_kind_cooked_often
        HomeKind.TopRated -> R.string.home_kind_top_rated
        HomeKind.Saved -> R.string.recipes_saved_open
        HomeKind.Cookbook -> R.string.collection_cookbook
        HomeKind.Category -> R.string.home_kind_category
        HomeKind.Tag -> R.string.home_kind_tag
        HomeKind.Cookbooks -> R.string.recipes_cookbooks
        HomeKind.Pinned -> R.string.home_kind_pinned
    }

/** One line on what the section shows, for choosing one. */
@StringRes
fun HomeKind.aboutRes(): Int =
    when (this) {
        HomeKind.Today -> R.string.home_about_today
        HomeKind.Week -> R.string.home_about_week
        HomeKind.Shopping -> R.string.home_about_shopping
        HomeKind.Pantry -> R.string.home_about_pantry
        HomeKind.Rating -> R.string.home_about_rating
        HomeKind.Ideas -> R.string.home_about_ideas
        HomeKind.Quick -> R.string.home_about_quick
        HomeKind.Newest -> R.string.home_about_newest
        HomeKind.Random -> R.string.home_about_random
        HomeKind.NotCooked -> R.string.home_about_not_cooked
        HomeKind.LongAgo -> R.string.home_about_long_ago
        HomeKind.CookedLately -> R.string.home_about_cooked_lately
        HomeKind.CookedOften -> R.string.home_about_cooked_often
        HomeKind.TopRated -> R.string.home_about_top_rated
        HomeKind.Saved -> R.string.home_about_saved
        HomeKind.Cookbook -> R.string.home_about_cookbook
        HomeKind.Category -> R.string.home_about_category
        HomeKind.Tag -> R.string.home_about_tag
        HomeKind.Cookbooks -> R.string.home_about_cookbooks
        HomeKind.Pinned -> R.string.home_about_pinned
    }

@DrawableRes
fun HomeKind.icon(): Int =
    when (this) {
        HomeKind.Today -> R.drawable.ic_plate
        HomeKind.Week -> R.drawable.ic_plan
        HomeKind.Shopping -> R.drawable.ic_basket
        HomeKind.Pantry -> R.drawable.ic_pantry
        HomeKind.Rating -> R.drawable.ic_star_half_filled
        HomeKind.Ideas -> R.drawable.ic_sparkle
        HomeKind.Quick -> R.drawable.ic_clock
        HomeKind.Newest -> R.drawable.ic_book_add
        HomeKind.Random -> R.drawable.ic_refresh
        HomeKind.NotCooked -> R.drawable.ic_utensils
        HomeKind.LongAgo -> R.drawable.ic_timer
        HomeKind.CookedLately -> R.drawable.ic_cooking
        HomeKind.CookedOften -> R.drawable.ic_flame
        HomeKind.TopRated -> R.drawable.ic_star
        HomeKind.Saved -> R.drawable.ic_bookmark
        HomeKind.Cookbook -> R.drawable.ic_book
        HomeKind.Category, HomeKind.Tag -> R.drawable.ic_tag
        HomeKind.Cookbooks -> R.drawable.ic_recipes
        HomeKind.Pinned -> R.drawable.ic_pin
    }

/** Null for the one look of a section that has no other. */
@StringRes
fun HomeLook.labelRes(): Int? =
    when (this) {
        HomeLook.Row -> R.string.home_look_row
        HomeLook.List -> R.string.home_look_list
        HomeLook.Grid -> R.string.home_look_grid
        HomeLook.Large -> R.string.home_look_large
        HomeLook.Photo -> R.string.home_look_photo
        HomeLook.Compact -> R.string.home_look_compact
        HomeLook.Strip -> R.string.home_look_strip
        HomeLook.Days -> R.string.home_look_days
        HomeLook.Count -> R.string.home_look_count
        HomeLook.Items -> R.string.home_look_items
        HomeLook.Box -> null
    }

@StringRes
fun HomeOrder.labelRes(): Int =
    when (this) {
        HomeOrder.Own -> R.string.home_order_own
        HomeOrder.Daily -> R.string.home_order_daily
        HomeOrder.Newest -> R.string.sort_newest
        HomeOrder.Rating -> R.string.sort_rating
        HomeOrder.Name -> R.string.sort_name
    }
