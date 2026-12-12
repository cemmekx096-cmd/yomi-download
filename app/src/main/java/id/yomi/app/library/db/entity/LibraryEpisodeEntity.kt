// app/src/main/java/id/yomi/app/library/db/entity/LibraryEpisodeEntity.kt
package id.yomi.app.library.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Satu episode beserta status tonton pengguna. Dihapus otomatis bersama anime-nya.
 * [sortIndex] adalah urutan dari sumber (0 = pertama), dipakai untuk urutan "Sumber".
 * [isNew] ditandai saat sinkronisasi menemukan episode baru; dibersihkan saat ditonton atau dilihat.
 */
@Entity(
    tableName = "library_episodes",
    foreignKeys = [
        ForeignKey(
            entity = LibrarySeriesEntity::class,
            parentColumns = ["seriesId"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["seriesId"])],
)
data class LibraryEpisodeEntity(
    @PrimaryKey val episodeId: String,
    val seriesId: String,
    val number: Float,
    val title: String? = null,
    val uploadedAtMillis: Long? = null,
    val summary: String? = null,
    val thumbnailUrl: String? = null,
    val sortIndex: Int = 0,
    val watched: Boolean = false,
    val bookmarked: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long? = null,
    val lastWatchedAtMillis: Long = 0,
    val firstSeenAtMillis: Long,
    val isNew: Boolean = false,
)

/** Hasil hitung per anime untuk lencana poster. */
data class EpisodeCountRow(
    val seriesId: String,
    val total: Int,
    val watched: Int,
    val newCount: Int,
)
