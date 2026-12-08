// app/src/main/java/id/yomi/app/download/service/ServiceStartRule.kt
package id.yomi.app.download.service

/**
 * Aturan kapan app mencoba menyalakan layanan unduhan. Murni, supaya mudah dites.
 *
 * Mencoba hanya bila ada pekerjaan, layanan belum jalan, dan percobaan sebelumnya sudah cukup lama.
 * Jeda antar percobaan penting: Android menolak memulai layanan foreground saat app di latar
 * belakang, dan tanpa jeda kita akan mencoba (dan gagal) terus-menerus.
 */
object ServiceStartRule {

    const val MIN_RETRY_GAP_MS = 10_000L

    fun shouldAttempt(
        busy: Boolean,
        running: Boolean,
        nowMs: Long,
        lastAttemptMs: Long?,
        minGapMs: Long = MIN_RETRY_GAP_MS,
    ): Boolean {
        if (!busy || running) return false
        return lastAttemptMs == null || nowMs - lastAttemptMs >= minGapMs
    }
}
