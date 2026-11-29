// app/src/main/java/id/yomi/app/download/db/entity/PartStateEntity.kt
package id.yomi.app.download.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import id.yomi.app.download.model.PartStatus

/**
 * Keadaan satu bagian unduhan: satu segmen HLS, atau satu potongan (chunk) rentang byte untuk file
 * biasa. Inilah yang membuat resume bisa melewati bagian yang sudah selesai.
 *
 * Tulis ke tabel ini dengan throttle (HLS bisa ribuan baris); jangan tiap byte.
 * Dihapus otomatis bersama track-nya.
 */
@Entity(
    tableName = "part_states",
    foreignKeys = [
        ForeignKey(
            entity = TrackTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["trackId", "partIndex"], unique = true),
        Index(value = ["trackId", "status"]),
    ],
)
data class PartStateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    /** Urutan bagian dalam track, mulai dari 0. */
    val partIndex: Int,
    /** URL segmen HLS. Null untuk chunk file biasa (memakai URL track). */
    val url: String? = null,
    /** Awal dan akhir rentang byte (inklusif). -1 bila bagian ini bukan rentang byte. */
    val rangeStart: Long = -1,
    val rangeEnd: Long = -1,
    val bytesDone: Long = 0,
    val status: PartStatus = PartStatus.PENDING,
    /** Jumlah percobaan, dipakai RetryPolicy. */
    val attempts: Int = 0,
    /** Durasi segmen HLS dalam detik (dari #EXTINF), untuk perkiraan sisa waktu. */
    val durationSec: Float? = null,
)
