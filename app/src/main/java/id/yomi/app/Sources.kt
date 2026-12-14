package id.yomi.app

import eu.kanade.tachiyomi.animeextension.id.kisskh.KissKH
import eu.kanade.tachiyomi.animeextension.id.otakudesu.OtakuDesu
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.sources.SourceHealthTracker
import id.yomi.app.sources.SourceRef

/**
 * Daftar extension yang sudah menyatu dengan APK. Tambah extension baru di [all].
 * Kunci sumber diturunkan dari namanya (huruf kecil, spasi menjadi tanda hubung) dan dipakai di id anime,
 * id episode, dan rute layar, jadi nama sumber tidak boleh diubah setelah dipakai.
 */
object Sources {
    val kisskh: AnimeHttpSource by lazy { KissKH() }

    val otakudesu: AnimeHttpSource by lazy { OtakuDesu() }

    val all: List<AnimeHttpSource> get() = listOf(kisskh, otakudesu)

    /** Sumber pertama; dipakai bila kunci yang diminta tidak dikenal. */
    val default: AnimeHttpSource get() = all.first()

    fun keyOf(source: AnimeHttpSource): String = EpisodeKey.sourceKey(source.name)

    val keys: List<String> get() = all.map(::keyOf)

    fun byKey(key: String): AnimeHttpSource? = all.firstOrNull { keyOf(it) == key }

    /** Kunci dan alamat dasar semua sumber, untuk mencocokkan alamat ke sumber. */
    val refs: List<SourceRef> get() = all.map { SourceRef(keyOf(it), it.baseUrl) }

    /** Catatan kesehatan sumber selama app hidup. */
    val health = SourceHealthTracker()
}
