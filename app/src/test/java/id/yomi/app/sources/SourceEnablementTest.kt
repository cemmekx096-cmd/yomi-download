// app/src/test/java/id/yomi/app/sources/SourceEnablementTest.kt
package id.yomi.app.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceEnablementTest {
    private val all = listOf("kisskh", "otakudesu", "anichin")

    @Test fun enabledKeysKeepsOrder() {
        assertEquals(listOf("kisskh", "anichin"), SourceEnablement.enabledKeys(all, setOf("otakudesu")))
    }

    @Test fun disablingAddsToSet() {
        assertEquals(setOf("otakudesu"), SourceEnablement.withEnabled(emptySet(), all, "otakudesu", false))
    }

    @Test fun enablingRemovesFromSet() {
        assertEquals(setOf("kisskh"), SourceEnablement.withEnabled(setOf("kisskh", "otakudesu"), all, "otakudesu", true))
    }

    @Test fun lastEnabledSourceCannotBeDisabled() {
        val disabled = setOf("kisskh", "otakudesu")
        assertEquals(disabled, SourceEnablement.withEnabled(disabled, all, "anichin", false))
    }

    @Test fun secondToLastCanBeDisabled() {
        assertEquals(
            setOf("kisskh", "otakudesu"),
            SourceEnablement.withEnabled(setOf("kisskh"), all, "otakudesu", false),
        )
    }

    @Test fun singleSourceCannotBeDisabled() {
        assertEquals(emptySet<String>(), SourceEnablement.withEnabled(emptySet(), listOf("kisskh"), "kisskh", false))
    }

    @Test fun unknownKeysAreDroppedFromResult() {
        assertEquals(setOf("otakudesu"), SourceEnablement.withEnabled(setOf("hantu"), all, "otakudesu", false))
        assertEquals(emptySet<String>(), SourceEnablement.withEnabled(setOf("hantu"), all, "tidak-ada", false))
    }

    @Test fun disablingAlreadyDisabledIsNoop() {
        val d = setOf("otakudesu")
        assertEquals(d, SourceEnablement.withEnabled(d, all, "otakudesu", false))
    }

    @Test fun isEnabledChecksSet() {
        assertTrue(SourceEnablement.isEnabled("a", setOf("b")))
        assertFalse(SourceEnablement.isEnabled("b", setOf("b")))
    }
}
