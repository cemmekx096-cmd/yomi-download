// app/src/main/java/id/yomi/app/player/EpisodeProgressView.kt
package id.yomi.app.player

/** Tampilan catatan tontonan di daftar episode. */
data class EpisodeProgressView(
    /** Teks singkat, contoh "Lanjut 12:03 / 24:10" atau "Ditonton ✓". */
    val text: String,
    /** 0..1 untuk bilah tipis; null bila tidak perlu bilah. */
    val fraction: Float?,
    val watched: Boolean,
) {
    companion object {
        /** Null bila tidak ada catatan sama sekali (episode belum pernah dibuka). */
        fun of(p: WatchProgress?): EpisodeProgressView? {
            if (p == null) return null
            if (p.watched) return EpisodeProgressView("Ditonton ✓", null, watched = true)
            val pos = ClockFormat.format(p.positionMs)
            return if (p.durationMs > 0L) {
                val fraction = (p.positionMs.toFloat() / p.durationMs.toFloat()).coerceIn(0f, 1f)
                EpisodeProgressView("Lanjut $pos / ${ClockFormat.format(p.durationMs)}", fraction, watched = false)
            } else {
                EpisodeProgressView("Lanjut $pos", null, watched = false)
            }
        }
    }
}
