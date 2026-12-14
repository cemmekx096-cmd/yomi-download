// app/src/main/java/id/yomi/app/player/NonMediaLinks.kt
package id.yomi.app.player

import id.yomi.app.sources.SourceSelection

/**
 * Link yang ditawarkan sumber tetapi bukan berkas video langsung (halaman penyimpanan awan yang harus
 * dibuka di peramban). Link seperti ini tidak boleh muncul sebagai pilihan putar/unduh.
 */
object NonMediaLinks {
    private val BROWSER_ONLY_HOSTS = listOf("mega.nz", "mega.co.nz", "mega.io")

    fun isMedia(url: String): Boolean {
        val host = SourceSelection.hostOf(url) ?: return true
        return BROWSER_ONLY_HOSTS.none { host == it || host.endsWith(".$it") }
    }
}
