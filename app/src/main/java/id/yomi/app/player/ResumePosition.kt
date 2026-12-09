// app/src/main/java/id/yomi/app/player/ResumePosition.kt
package id.yomi.app.player

/** Aturan posisi mulai dan penanda "sudah ditonton". Murni dan teruji. */
object ResumePosition {

    /** Posisi yang berada kurang dari ini dari akhir dianggap selesai, bukan untuk dilanjutkan. */
    const val END_MARGIN_MS = 10_000L

    /** Ambang bawaan penanda sudah ditonton (persen), mengikuti rangkuman proyek. */
    const val DEFAULT_WATCHED_PERCENT = 80

    /**
     * Posisi awal pemutaran.
     * - [requestedMs] (permintaan eksplisit) menang atas [savedMs] (posisi tersimpan).
     * - Negatif dianggap 0.
     * - Bila durasi diketahui dan posisi sudah di ujung akhir, mulai dari 0 (episode yang sudah habis diputar ulang).
     */
    fun start(requestedMs: Long?, savedMs: Long?, durationMs: Long): Long {
        val raw = (requestedMs ?: savedMs ?: 0L).coerceAtLeast(0L)
        if (durationMs <= 0L) return raw
        return if (raw >= durationMs - END_MARGIN_MS) 0L else raw
    }

    /** True bila posisi sudah melewati [thresholdPercent] persen durasi. Durasi tidak diketahui: belum. */
    fun isWatched(positionMs: Long, durationMs: Long, thresholdPercent: Int = DEFAULT_WATCHED_PERCENT): Boolean {
        if (durationMs <= 0L) return false
        return positionMs.coerceAtLeast(0L) * 100L >= durationMs * thresholdPercent.coerceIn(0, 100)
    }
}
