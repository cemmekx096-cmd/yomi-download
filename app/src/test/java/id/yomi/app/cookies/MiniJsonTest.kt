// app/src/test/java/id/yomi/app/cookies/MiniJsonTest.kt
package id.yomi.app.cookies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MiniJsonTest {
    @Test fun objectsArraysAndScalars() {
        val v = MiniJson.parse("""{"a": [1, 2.5, -3e2], "b": "x", "c": true, "d": false, "e": null}""") as Map<*, *>
        assertEquals(listOf(1.0, 2.5, -300.0), v["a"])
        assertEquals("x", v["b"])
        assertEquals(true, v["c"])
        assertEquals(false, v["d"])
        assertTrue(v.containsKey("e"))
        assertNull(v["e"])
    }

    @Test fun emptyContainers() {
        assertEquals(emptyList<Any?>(), MiniJson.parse(" [ ] "))
        assertEquals(emptyMap<String, Any?>(), MiniJson.parse("{}"))
    }

    @Test fun stringEscapes() {
        assertEquals("a\"b\\c/d\n\tA", MiniJson.parse("\"a\\\"b\\\\c\\/d\\n\\t\\u0041\""))
    }

    @Test fun malformedInputThrows() {
        listOf("[1,", "{\"a\" 1}", "[1 2]", "\"abc", "tru", "[1] x", "", "{1:2}").forEach {
            try {
                MiniJson.parse(it)
                fail("seharusnya gagal: $it")
            } catch (e: IllegalArgumentException) {
                // diharapkan
            }
        }
    }
}
