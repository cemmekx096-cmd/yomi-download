// app/src/main/java/id/yomi/app/library/db/entity/LibrarySeriesEntity.kt
package id.yomi.app.library.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Satu anime di pustaka pengguna (dari sumber atau dari folder lokal), beserta status milik pengguna.
 * Enum disimpan sebagai nama konstanta (teks) supaya tidak butuh converter; nama itu tidak boleh berubah.
 * [genres] digabung dengan baris baru (lihat GenreCodec).
 */
@Entity(tableName = "library_series")
data class LibrarySeriesEntity(
    @PrimaryKey val seriesId: String,
    /** SOURCE atau LOCAL (nama SeriesOrigin). */
    val origin: String,
    val sourceId: String? = null,
    val sourceName: String? = null,
    val title: String,
    val coverUrl: String? = null,
    val description: String? = null,
    val genres: String = "",
    /** Nama SeriesStatus. */
    val status: String = "UNKNOWN",
    val languageTag: String? = null,
    val languageLabel: String? = null,
    val totalEpisodes: Int = 0,
    val isFavorite: Boolean = false,
    /** Kapan disukai; 0 bila tidak. Dipakai mengurutkan Disukai (terbaru di atas). */
    val favoriteAtMillis: Long = 0,
    val folderName: String? = null,
    /** Terakhir ditonton; 0 = tidak ada di Riwayat. */
    val lastWatchedAtMillis: Long = 0,
    val addedAtMillis: Long,
    val lastRefreshAtMillis: Long = 0,
)
