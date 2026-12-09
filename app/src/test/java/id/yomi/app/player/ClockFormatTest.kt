// app/src/test/java/id/yomi/app/player/ClockFormatTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockFormatTest {
    @Test fun `di bawah sejam`() {
        assertEquals("0:00", ClockFormat.format(0))
        assertEquals("0:09", ClockFormat.format(9_999))
        assertEquals("1:05", ClockFormat.format(65_000))
        assertEquals("59:59", ClockFormat.format(3_599_000))
    }

    @Test fun `sejam lebih`() {
        assertEquals("1:00:00", ClockFormat.format(3_600_000))
        assertEquals("2:03:04", ClockFormat.format(7_384_000))
    }

    @Test fun `negatif dianggap nol`() {
        assertEquals("0:00", ClockFormat.format(-5_000))
    }
}
