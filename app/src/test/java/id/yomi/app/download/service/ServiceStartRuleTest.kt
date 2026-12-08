// app/src/test/java/id/yomi/app/download/service/ServiceStartRuleTest.kt
package id.yomi.app.download.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceStartRuleTest {

    @Test fun `ada pekerjaan dan layanan mati mencoba menyalakan`() {
        assertTrue(ServiceStartRule.shouldAttempt(busy = true, running = false, nowMs = 100, lastAttemptMs = null))
    }

    @Test fun `tanpa pekerjaan tidak mencoba`() {
        assertFalse(ServiceStartRule.shouldAttempt(busy = false, running = false, nowMs = 100, lastAttemptMs = null))
    }

    @Test fun `layanan sudah jalan tidak dinyalakan lagi`() {
        assertFalse(ServiceStartRule.shouldAttempt(busy = true, running = true, nowMs = 100, lastAttemptMs = null))
    }

    @Test fun `percobaan terakhir terlalu baru ditunda`() {
        assertFalse(ServiceStartRule.shouldAttempt(true, false, nowMs = 5_000, lastAttemptMs = 0, minGapMs = 10_000))
        assertFalse(ServiceStartRule.shouldAttempt(true, false, nowMs = 9_999, lastAttemptMs = 0, minGapMs = 10_000))
    }

    @Test fun `setelah jeda cukup mencoba lagi`() {
        assertTrue(ServiceStartRule.shouldAttempt(true, false, nowMs = 10_000, lastAttemptMs = 0, minGapMs = 10_000))
    }

    @Test fun `jeda bawaan sepuluh detik`() {
        assertTrue(ServiceStartRule.shouldAttempt(true, false, nowMs = 10_000, lastAttemptMs = 0))
        assertFalse(ServiceStartRule.shouldAttempt(true, false, nowMs = 9_000, lastAttemptMs = 0))
    }
}
