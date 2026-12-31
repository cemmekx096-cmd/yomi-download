// app/src/main/java/id/yomi/app/adapter/PlayDecision.kt
package id.yomi.app.adapter

import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.local.LocalIds

/** Menentukan cara memutar sebuah episode dari halaman anime. Murni (tanpa Android). */
object PlayDecision {

    enum class Kind {
        /** Episode dari folder perangkat: putar alamat dokumennya. */
        LOCAL,

        /** Sudah diunduh dan file masih ada: putar file itu. */
        FILE,

        /** Perlu meminta link ke sumber (pilih kualitas bila lebih dari satu). */
        STREAM,

        /** Id episode tidak dikenali. */
        INVALID,
    }

    fun kindOf(episodeId: String, hasDownloadedFile: Boolean): Kind = when {
        LocalIds.uriOf(episodeId) != null -> Kind.LOCAL
        hasDownloadedFile -> Kind.FILE
        EpisodeKey.parse(episodeId) != null -> Kind.STREAM
        else -> Kind.INVALID
    }

    /**
     * Kunci catatan tonton sebuah episode pustaka. Sama untuk streaming, file unduhan, dan episode lokal,
     * supaya posisi dari cara memutar mana pun masuk ke riwayat pustaka dan bisa dilanjutkan dari cara lain.
     */
    fun progressKey(episodeId: String): String = "ep:$episodeId"

    /** Kunci cadangan untuk file yang diputar tanpa episode pustaka (mis. dari layar uji): berdasar path. */
    fun fileProgressKey(path: String): String = "file:$path"

    /** Nama episode untuk diminta ke sumber dan judul pemutar: judul bila ada, selain itu "Episode N". */
    fun episodeName(title: String?, number: Float): String =
        title?.takeIf { it.isNotBlank() } ?: "Episode ${LibraryMapping.numberText(number)}"
}
