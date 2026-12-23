package app.aroma

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.aroma.feature.mealplan.formatRange
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "ru-rRU")
class RussianLocaleTest {
    @Test
    fun `recipe totals use Russian plural forms including teens`() {
        val resources = ApplicationProvider.getApplicationContext<Application>().resources
        fun checked(count: Int) = resources.getQuantityString(R.plurals.mealie_sync_processed, count, count)

        assertEquals("Проверен 21 рецепт", checked(21))
        assertEquals("Проверено 22 рецепта", checked(22))
        assertEquals("Проверено 11 рецептов", checked(11))
        assertEquals("Проверено 20807 рецептов", checked(20807))
    }

    @Test
    fun `week starts with the day and uses the genitive month`() {
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals("21–27 декабря", formatRange(monday, monday.plusDays(6), Locale.forLanguageTag("ru")))
    }
}
