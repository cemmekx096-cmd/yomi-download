// app/src/main/java/id/yomi/app/ui/PendingPlay.kt
package id.yomi.app.ui

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Titipan permintaan "putar file ini" dari layar lain (contoh tombol Putar di kartu unduhan) ke layar
 * Putar. Layar Putar mengambilnya lalu mengosongkannya. Sementara; digantikan navigasi episode di tahap berikutnya.
 */
object PendingPlay {
    val file = MutableStateFlow<String?>(null)
}
