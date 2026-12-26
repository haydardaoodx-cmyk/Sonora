package com.example

import com.example.core.library.search.NumericOperator
import com.example.core.library.search.SearchQueryParser
import com.example.core.library.search.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextNormalizerTest {

    @Test
    fun `arabic normalization unifies alef ta marbuta ya and strips diacritics`() {
        val raw = "أَمِيرَةٌ إِيمَان آدَمَ ٱلْهُدَى"
        val normalized = TextNormalizer.normalize(raw)
        assertEquals("اميره ايمان ادم الهدي", normalized)
    }

    @Test
    fun `fts query builds safe prefix token expression`() {
        val expr = TextNormalizer.toFtsQuery("Fairuz: \"Midnight\"  Oud")
        assertEquals("fairuz* AND midnight* AND oud*", expr)
    }

    @Test
    fun `fuzzyContains matches single-character typos on medium words`() {
        assertTrue(TextNormalizer.fuzzyContains("Beethoven Symphony No 9", "bethoven"))
        assertTrue(TextNormalizer.fuzzyContains("أغنية فيروز القديمة", "امنيه"))
        assertFalse(TextNormalizer.fuzzyContains("Miles Davis", "coltrane"))
    }

    @Test
    fun `search query parser extracts structured filters and free text`() {
        val parsed = SearchQueryParser.parse("""mood:calm year:>2015 format:FLAC artist:"Fairuz" oud""")
        assertEquals("calm", parsed.mood)
        assertEquals("flac", parsed.format)
        assertEquals("Fairuz", parsed.artist)
        assertEquals("oud", parsed.freeText)
        assertEquals(NumericOperator.GT, parsed.yearFilter?.operator)
        assertEquals(2015, parsed.yearFilter?.year)
        assertTrue(SearchQueryParser.matchesYear(2020, parsed.yearFilter!!))
        assertFalse(SearchQueryParser.matchesYear(2015, parsed.yearFilter!!))
    }
}
