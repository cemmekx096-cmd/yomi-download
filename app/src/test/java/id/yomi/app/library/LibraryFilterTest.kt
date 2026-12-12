// app/src/test/java/id/yomi/app/library/LibraryFilterTest.kt
package id.yomi.app.library

import id.yomi.app.contract.LibraryQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterTest {
    private val genres = listOf("Action", "Drama")

    @Test fun emptyQueryMatchesEverything() {
        assertTrue(LibraryFilter.matches("Apa saja", emptyList(), LibraryQuery()))
        assertTrue(LibraryFilter.matches("x", genres, LibraryQuery(text = "  ", genre = " ")))
    }

    @Test fun textMatchesTitleIgnoringCaseAndEdgeSpaces() {
        assertTrue(LibraryFilter.matches("Love on the Menu", genres, LibraryQuery(text = " MENU ")))
        assertFalse(LibraryFilter.matches("Love on the Menu", genres, LibraryQuery(text = "dinner")))
    }

    @Test fun genreMustMatchExactlyIgnoringCase() {
        assertTrue(LibraryFilter.matches("t", genres, LibraryQuery(genre = "drama")))
        assertFalse(LibraryFilter.matches("t", genres, LibraryQuery(genre = "Dram")))
        assertFalse(LibraryFilter.matches("t", emptyList(), LibraryQuery(genre = "Drama")))
    }

    @Test fun bothMustMatch() {
        assertFalse(LibraryFilter.matches("Judul A", genres, LibraryQuery(text = "judul", genre = "Comedy")))
        assertFalse(LibraryFilter.matches("Judul A", genres, LibraryQuery(text = "zzz", genre = "Drama")))
        assertTrue(LibraryFilter.matches("Judul A", genres, LibraryQuery(text = "judul", genre = "Drama")))
    }

    @Test fun genreCodecRoundTripAndCleaning() {
        assertEquals("Action\nDrama", GenreCodec.encode(listOf(" Action ", "Drama", "Action", "")))
        assertEquals(listOf("Action", "Drama"), GenreCodec.decode("Action\nDrama"))
        assertEquals(emptyList<String>(), GenreCodec.decode(""))
        assertEquals(listOf("A B"), GenreCodec.decode(GenreCodec.encode(listOf("A\nB"))))
    }
}
