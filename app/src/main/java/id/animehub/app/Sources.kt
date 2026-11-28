package id.animehub.app

import eu.kanade.tachiyomi.animeextension.id.kisskh.KissKH
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource

/** Daftar extension yang sudah menyatu dengan APK. Tambah extension baru di sini. */
object Sources {
    val kisskh: AnimeHttpSource by lazy { KissKH() }

    val all: List<AnimeHttpSource> get() = listOf(kisskh)

    /** Untuk tahap awal hanya satu sumber yang dipakai UI. */
    val default: AnimeHttpSource get() = kisskh
}
