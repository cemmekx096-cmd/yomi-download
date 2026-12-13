// app/src/test/java/id/yomi/app/library/SeriesIdsTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesIdsTest {
    @Test fun composeAndParseRoundTrip() {
        val id = SeriesIds.of("kisskh", "/Drama/123?x=1")
        assertEquals("kisskh:/Drama/123?x=1", id)
        assertEquals("kisskh" to "/Drama/123?x=1", SeriesIds.parse(id))
    }

    @Test fun onlyFirstColonSplits() {
        assertEquals("a" to "https://x.y/z", SeriesIds.parse("a:https://x.y/z"))
    }

    @Test fun badShapesReturnNull() {
        assertNull(SeriesIds.parse("tanpa-pemisah"))
        assertNull(SeriesIds.parse(":kosong-depan"))
        assertNull(SeriesIds.parse("kosong-belakang:"))
        assertNull(SeriesIds.parse(""))
    }
}
