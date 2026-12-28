package app.kreate.util

import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals


class AlphabeticalSortTest {

    private val defaultLocale = Locale.getDefault()

    @BeforeTest
    fun useSpanish() = Locale.setDefault( Locale.forLanguageTag("es-ES") )

    @AfterTest
    fun restoreLocale() = Locale.setDefault( defaultLocale )

    private fun sort( vararg items: String? ) = items.toList().sortedAlphabeticallyBy { it }

    @Test
    fun ignoresCase() =
        assertEquals( listOf("abeja", "Barco", "casa", "Zoo"), sort("Zoo", "casa", "abeja", "Barco") )

    @Test
    fun accentsStayNextToTheirLetter() =
        assertEquals( listOf("Ábaco", "abeja", "Élite", "enero"), sort("enero", "Élite", "abeja", "Ábaco") )

    @Test
    fun enyeGoesAfterN() =
        assertEquals( listOf("nube", "ñu", "oso"), sort("oso", "ñu", "nube") )

    @Test
    fun missingTextGoesLast() =
        assertEquals( listOf("a", "z", null, ""), sort(null, "z", "", "a") )
}
