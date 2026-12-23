package app.aroma.data.settings

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.aroma.core.format.MeasureSystem
import app.aroma.core.model.Staple
import app.aroma.core.model.enumOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.util.Locale

enum class ThemeMode { System, Light, Dark }

/** Safe because food names never contain line breaks. */
private const val PANTRY_SEPARATOR = "\n"

/** Anything longer is a mistake, not a name. */
private const val MAX_NAME_LENGTH = 40

private val Spaces = Regex("""\s+""")

enum class AppLanguage(val tag: String?) { System(null), German("de"), English("en"), Russian("ru") }

/** Ingredients listed under each step in cook mode and on the recipe page. */
enum class IngredientsInSteps { None, Used, All }

data class AppSettings(
    /** Home's greeting name; it never leaves the device except in backups. */
    val name: String? = null,
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val keepScreenOn: Boolean = true,
    /** Cook mode previews the next step below the current one. */
    val showNextStep: Boolean = true,
    val ingredientsInSteps: IngredientsInSteps = IngredientsInSteps.Used,
    val amountsInSteps: Boolean = false,
    /** After planning a dish, offer to add its ingredients to the shopping list. */
    val offerShopping: Boolean = true,
    val lastShoppingList: String? = null,
    val importWithAi: Boolean = true,
    val translateImports: Boolean = false,
    val checkUpdatesAtStart: Boolean = false,
    val measureSystem: MeasureSystem = MeasureSystem.AsWritten,
    /** Home's sections in their order. */
    val home: List<HomeBlock> = HomeLayout.DEFAULT,
    /** Ingredients the pantry match always treats as available. */
    val staples: Set<Staple> = Staple.DEFAULT,
    /** Ingredients at hand on [pantryDay]; the list expires when that day ends. */
    val pantry: List<String> = emptyList(),
    val pantryDay: LocalDate? = null,
) {
    /** Empty unless the pantry was set on [today]. */
    fun pantryOn(today: LocalDate): List<String> = if (pantryDay == today) pantry else emptyList()
}

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val name = stringPreferencesKey("name")
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val showNextStep = booleanPreferencesKey("show_next_step")
        val ingredientsInSteps = stringPreferencesKey("ingredients_in_steps_shown")

        /** Legacy boolean superseded by [ingredientsInSteps]; still read to migrate it. */
        val allIngredientsInSteps = booleanPreferencesKey("ingredients_in_steps")
        val amountsInSteps = booleanPreferencesKey("amounts_in_steps")
        val offerShopping = booleanPreferencesKey("offer_shopping")
        val lastShoppingList = stringPreferencesKey("last_shopping_list")
        val importWithAi = booleanPreferencesKey("import_with_ai")
        val translateImports = booleanPreferencesKey("translate_imports")
        val checkUpdatesAtStart = booleanPreferencesKey("check_updates_at_start")
        val measureSystem = stringPreferencesKey("measure_system")

        /** Legacy: shown sections as stored up to Aroma 1.0, superseded by [hiddenHomeSections]. */
        val shownHomeSections = stringSetPreferencesKey("home_sections")

        /** Legacy: hidden sections as stored up to Aroma 1.5, superseded by [home]. */
        val hiddenHomeSections = stringSetPreferencesKey("home_sections_hidden")
        val home = stringPreferencesKey("home_layout")
        val staples = stringSetPreferencesKey("staples")
        val pantry = stringPreferencesKey("pantry")
        val pantryDay = stringPreferencesKey("pantry_day")

        /** Copy of the AppCompat locale for [restoreLanguage] below Android 13. */
        val language = stringPreferencesKey("language")
    }

    val settings: Flow<AppSettings> =
        dataStore.data.map { prefs ->
            AppSettings(
                name = prefs[Keys.name],
                themeMode = enumOrNull<ThemeMode>(prefs[Keys.theme]) ?: ThemeMode.System,
                dynamicColor = prefs[Keys.dynamicColor] ?: false,
                keepScreenOn = prefs[Keys.keepScreenOn] ?: true,
                showNextStep = prefs[Keys.showNextStep] ?: true,
                ingredientsInSteps =
                    enumOrNull<IngredientsInSteps>(prefs[Keys.ingredientsInSteps])
                        ?: if (prefs[Keys.allIngredientsInSteps] == true) IngredientsInSteps.All else IngredientsInSteps.Used,
                amountsInSteps = prefs[Keys.amountsInSteps] ?: false,
                offerShopping = prefs[Keys.offerShopping] ?: true,
                lastShoppingList = prefs[Keys.lastShoppingList],
                importWithAi = prefs[Keys.importWithAi] ?: true,
                translateImports = prefs[Keys.translateImports] ?: false,
                checkUpdatesAtStart = prefs[Keys.checkUpdatesAtStart] ?: false,
                measureSystem = enumOrNull<MeasureSystem>(prefs[Keys.measureSystem]) ?: MeasureSystem.AsWritten,
                home = home(prefs),
                staples = staples(prefs),
                pantry = prefs[Keys.pantry]?.split(PANTRY_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty(),
                pantryDay = prefs[Keys.pantryDay]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            )
        }

    /** Collapses whitespace to a single line; a blank name clears it. */
    suspend fun setName(name: String) =
        dataStore.edit { prefs ->
            val kept = name.replace(Spaces, " ").trim().take(MAX_NAME_LENGTH)
            if (kept.isEmpty()) prefs.remove(Keys.name) else prefs[Keys.name] = kept
        }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[Keys.theme] = mode.name }

    suspend fun setDynamicColor(enabled: Boolean) = dataStore.edit { it[Keys.dynamicColor] = enabled }

    suspend fun setKeepScreenOn(enabled: Boolean) = dataStore.edit { it[Keys.keepScreenOn] = enabled }

    suspend fun setShowNextStep(shown: Boolean) = dataStore.edit { it[Keys.showNextStep] = shown }

    suspend fun setIngredientsInSteps(shown: IngredientsInSteps) = dataStore.edit { it[Keys.ingredientsInSteps] = shown.name }

    suspend fun setAmountsInSteps(enabled: Boolean) = dataStore.edit { it[Keys.amountsInSteps] = enabled }

    suspend fun setOfferShopping(enabled: Boolean) = dataStore.edit { it[Keys.offerShopping] = enabled }

    suspend fun setCheckUpdatesAtStart(enabled: Boolean) = dataStore.edit { it[Keys.checkUpdatesAtStart] = enabled }

    suspend fun setMeasureSystem(system: MeasureSystem) = dataStore.edit { it[Keys.measureSystem] = system.name }

    /** Within one edit, so quick changes in a row each change what the one before left. */
    suspend fun changeHome(change: (List<HomeBlock>) -> List<HomeBlock>) =
        dataStore.edit { prefs ->
            prefs[Keys.home] = HomeLayout.write(change(home(prefs)))
            prefs.remove(Keys.hiddenHomeSections)
            prefs.remove(Keys.shownHomeSections)
        }

    suspend fun setHome(blocks: List<HomeBlock>) = changeHome { blocks }

    /** Up to Aroma 1.5 the settings stored which sections Home hid, and up to 1.0 which it showed. */
    private fun home(prefs: Preferences): List<HomeBlock> =
        prefs[Keys.home]?.let(HomeLayout::read)
            ?: HomeLayout.legacy(prefs[Keys.hiddenHomeSections], prefs[Keys.shownHomeSections])

    suspend fun setStaples(staples: Set<Staple>) =
        dataStore.edit { prefs -> prefs[Keys.staples] = staples.mapTo(mutableSetOf()) { it.name } }

    /** Within one edit, so quick taps in a row each change what the one before left. */
    suspend fun toggleStaple(staple: Staple) =
        dataStore.edit { prefs ->
            val staples = staples(prefs).let { if (staple in it) it - staple else it + staple }
            prefs[Keys.staples] = staples.mapTo(mutableSetOf()) { it.name }
        }

    private fun staples(prefs: Preferences): Set<Staple> =
        prefs[Keys.staples]?.mapNotNullTo(mutableSetOf()) { enumOrNull<Staple>(it) } ?: Staple.DEFAULT

    /** An empty list clears the pantry and its day. */
    suspend fun setPantry(picks: List<String>, today: LocalDate) =
        dataStore.edit { prefs ->
            if (picks.isEmpty()) {
                prefs.remove(Keys.pantry)
                prefs.remove(Keys.pantryDay)
            } else {
                prefs[Keys.pantry] = picks.joinToString(PANTRY_SEPARATOR)
                prefs[Keys.pantryDay] = today.toString()
            }
        }

    /**
     * Clears personal data when all data is deleted; appearance and cooking preferences stay. Home keeps its
     * sections but those of cookbooks, categories and tags, and forgets the shopping lists, orders and pinned
     * recipes it was set to; its lists of its own stay, empty.
     */
    suspend fun forgetData() =
        dataStore.edit { prefs ->
            prefs.remove(Keys.name)
            prefs.remove(Keys.lastShoppingList)
            prefs.remove(Keys.pantry)
            prefs.remove(Keys.pantryDay)
            // Without their lists, shopping sections would repeat one another; lists of Home's own stay, emptied.
            val kept = home(prefs).filterNot { it.kind.sourced }.map { it.copy(source = null, arranged = emptyList()) }
            val home =
                kept.filterIndexed { index, block ->
                    block.kind == HomeKind.Pinned ||
                        kept.indexOfFirst { it.kind == block.kind } == index
                }
            prefs[Keys.home] = HomeLayout.write(home)
        }

    suspend fun setImportWithAi(enabled: Boolean) = dataStore.edit { it[Keys.importWithAi] = enabled }

    suspend fun setTranslateImports(enabled: Boolean) = dataStore.edit { it[Keys.translateImports] = enabled }

    suspend fun setLastShoppingList(id: String?) =
        dataStore.edit { prefs ->
            if (id == null) prefs.remove(Keys.lastShoppingList) else prefs[Keys.lastShoppingList] = id
        }

    /** Stored by AppCompat so it applies before the first screen is drawn. */
    val language: AppLanguage
        get() {
            val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            return AppLanguage.entries.firstOrNull { it.tag != null && tag.startsWith(it.tag) } ?: AppLanguage.System
        }

    suspend fun setLanguage(language: AppLanguage) {
        val locales = language.tag?.let { LocaleListCompat.forLanguageTags(it) } ?: LocaleListCompat.getEmptyLocaleList()
        AppCompatDelegate.setApplicationLocales(locales)
        keepLanguage()
    }

    /**
     * Below Android 13 AppCompat applies its stored locale only when an activity starts.
     * This copy lets [restoreLanguage] apply it at process start for widgets, workers and alarms.
     */
    suspend fun keepLanguage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        dataStore.edit { if (tags.isEmpty()) it.remove(Keys.language) else it[Keys.language] = tags }
    }

    /** See [keepLanguage]. Blocks because a widget or timer notification may be drawn right after. */
    fun restoreLanguage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || !AppCompatDelegate.getApplicationLocales().isEmpty) return
        val tags = runBlocking { dataStore.data.first()[Keys.language] } ?: return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tags))
    }
}

/** Before Android 13 only activities follow the in-app language; notifications need this context. */
fun Context.inAppLanguage(): Context {
    val locales = AppCompatDelegate.getApplicationLocales()
    if (locales.isEmpty || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return this
    val configuration = Configuration(resources.configuration).apply { setLocales(LocaleList.forLanguageTags(locales.toLanguageTags())) }
    return createConfigurationContext(configuration)
}

/** The in-app languages if chosen, else the system's, in order of preference. */
fun appLocales(): List<Locale> {
    val chosen = AppCompatDelegate.getApplicationLocales()
    val locales = if (chosen.isEmpty) LocaleListCompat.getAdjustedDefault() else chosen
    return (0 until locales.size()).mapNotNull { locales[it] }
}
