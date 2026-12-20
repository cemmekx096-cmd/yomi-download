// app/src/main/java/id/yomi/app/local/LocalScanText.kt
package id.yomi.app.local

/** Teks status setelah memindai folder lokal. Murni. */
object LocalScanText {
    fun summary(r: LocalSyncResult): String {
        if (r.series == 0) {
            return "Tidak ada anime ditemukan. Pastikan folder berisi subfolder per anime dan di dalamnya ada file video."
        }
        val base = "${r.series} anime, ${r.episodes} episode"
        return if (r.removedSeries > 0) "$base. ${r.removedSeries} anime dihapus karena foldernya sudah tidak ada." else base
    }
}
