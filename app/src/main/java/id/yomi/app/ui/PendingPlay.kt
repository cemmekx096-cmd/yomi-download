// app/src/main/java/id/yomi/app/ui/PendingPlay.kt
package id.yomi.app.ui

import id.yomi.app.player.PlayerSource
import kotlinx.coroutines.flow.MutableStateFlow

/** Permintaan putar dari layar lain. */
sealed interface PlayRequest {
    /** File hasil unduhan (path biasa). */
    data class File(
        val path: String,
        /** Kunci catatan tontonan; null = pakai kunci berdasar path file. */
        val progressKey: String? = null,
    ) : PlayRequest

    /** Streaming yang sudah diselesaikan dari sebuah episode. */
    data class Stream(
        val source: PlayerSource,
        val title: String,
        /** Kunci catatan tontonan (contoh "ep:kisskh/100/555"); null = tidak dicatat. */
        val progressKey: String? = null,
    ) : PlayRequest
}

/**
 * Titipan permintaan "putar ini" dari layar lain (kartu unduhan, daftar episode) ke layar Putar.
 * Layar Putar mengambilnya lalu mengosongkannya. Sementara; digantikan navigasi episode di tahap berikutnya.
 */
object PendingPlay {
    val request = MutableStateFlow<PlayRequest?>(null)
}
