// app/src/main/java/id/yomi/app/download/db/entity/DownloadTaskEntity.kt
package id.yomi.app.download.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import id.yomi.app.download.db.HeaderCodec
import id.yomi.app.download.db.StringListCodec
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.TrackSpec

/**
 * Satu unduhan (satu episode). Tabel ini sengaja berdiri sendiri: judul dan nomor episode disalin
 * ke sini (snapshot) dan tidak ada foreign key ke tabel anime atau episode. Dengan begitu task tetap
 * utuh walau pustaka berubah, dan indeks ulang dari folder bisa membuat task tanpa data sumber.
 *
 * Path hasil akhir dihitung SEKALI saat task dibuat (seriesFolder, fileName, tempDir), bukan saat
 * berjalan. tempDir bergantung pada id, jadi task dimasukkan dulu (tempDir kosong), lalu diisi dalam
 * transaksi yang sama.
 *
 * Kolom id seperti episodeId dan seriesId berisi nilai EpisodeId dan SeriesId dari kontrak.
 */
@Entity(
    tableName = "download_tasks",
    indices = [
        Index(value = ["episodeId"]),
        Index(value = ["seriesId"]),
        Index(value = ["status", "queueOrder"]),
    ],
)
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    // --- identitas dan snapshot untuk tampilan dan penamaan ---
    val episodeId: String,
    val seriesId: String,
    val seriesTitle: String,
    /** Teks seperti "E01", dipakai baris antrean. */
    val episodeLabel: String,
    val episodeNumber: Float? = null,
    val episodeTitle: String? = null,
    val coverUrl: String? = null,
    val sourceName: String? = null,
    val providerId: String? = null,
    val providerName: String? = null,

    // --- apa yang diunduh ---
    val type: DownloadType,
    val mediaUrl: String,
    /** Header HTTP dikodekan oleh HeaderCodec. Pakai [headerMap] untuk membacanya. */
    val headers: String = "",
    val videoVariantId: String? = null,
    /** Daftar id audio dikodekan oleh StringListCodec. Pakai [audioIdList]. */
    val audioIds: String = "",
    /** Daftar id subtitle dikodekan oleh StringListCodec. Pakai [subtitleIdList]. */
    val subtitleIds: String = "",
    /**
     * Track tambahan (satu audio dan/atau satu subtitle) yang diunduh bersama video, dikodekan oleh
     * ExtraTrackCodec. Kosong untuk unduhan biasa. Pakai [extraTrackList].
     */
    val extraTracks: String = "",

    // --- keadaan dan antrean ---
    val status: DownloadStatus = DownloadStatus.QUEUED,
    /** Nomor urut antrean, lebih kecil lebih dulu. Dihitung oleh QueueOrder. */
    val queueOrder: Long,
    val retryCount: Int = 0,
    val errorMessage: String? = null,
    /** Peringatan yang tidak menggagalkan task (contoh: link subtitle mati). Null bila tidak ada. */
    val warningMessage: String? = null,
    /**
     * Nama [TrackKind] (AUDIO atau SUBTITLE) bila task dijeda menunggu pengguna memutuskan apakah
     * lanjut tanpa track itu; null bila tidak menunggu. Pakai [pendingDecisionKind].
     */
    val pendingDecision: String? = null,

    // --- tujuan (dihitung sekali saat dibuat) ---
    /** Null berarti pakai Lokasi penyimpanan di pengaturan. */
    val destinationRootUri: String? = null,
    val seriesFolder: String,
    val fileName: String,
    /** Contoh "tmp/42", relatif terhadap folder data app. Diisi setelah id diketahui. */
    val tempDir: String = "",
    /** Ekstensi hasil akhir, contoh "mp4", "mkv", "ts". */
    val outputExtension: String,
    /** Path atau URI file jadi. Terisi setelah selesai. */
    val finalUri: String? = null,

    // --- progres dan syarat resume ---
    val bytesDone: Long = 0,
    val bytesTotal: Long? = null,
    val supportsResume: Boolean = false,
    val etag: String? = null,
    val lastModified: String? = null,
    /** Perkiraan link kedaluwarsa (epoch millis), null bila tidak diketahui. */
    val linkExpiresAtMillis: Long? = null,

    // --- catatan ---
    /** False untuk Mode penyamaran: unduhan tidak muncul di daftar Selesai. */
    val recordInHistory: Boolean = true,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val completedAtMillis: Long? = null,
) {
    fun headerMap(): Map<String, String> = HeaderCodec.decode(headers)

    fun audioIdList(): List<String> = StringListCodec.decode(audioIds)

    fun subtitleIdList(): List<String> = StringListCodec.decode(subtitleIds)

    fun extraTrackList(): List<TrackSpec> = ExtraTrackCodec.decode(extraTracks)

    /**
     * Salinan task tanpa track tambahan [kind]: track dibuang, keputusan menunggu dikosongkan, dan
     * [warning] dicatat bila track itu memang ada. Bila tidak ada, hanya keputusan menunggu yang dikosongkan.
     */
    fun withoutExtraTrack(kind: TrackKind, warning: String, nowMillis: Long): DownloadTaskEntity {
        val existed = extraTrackList().any { it.kind == kind }
        return copy(
            extraTracks = ExtraTrackCodec.without(extraTracks, kind),
            pendingDecision = null,
            warningMessage = if (existed) warning else warningMessage,
            updatedAtMillis = nowMillis,
        )
    }

    /** Jenis track yang menunggu keputusan pengguna, atau null (juga bila isi kolom tidak dikenal). */
    fun pendingDecisionKind(): TrackKind? = TrackKind.entries.firstOrNull { it.name == pendingDecision }
}
