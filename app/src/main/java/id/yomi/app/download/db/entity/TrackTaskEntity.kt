// app/src/main/java/id/yomi/app/download/db/entity/TrackTaskEntity.kt
package id.yomi.app.download.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import id.yomi.app.download.model.PartStatus
import id.yomi.app.download.model.TrackKind

/**
 * Satu track dalam sebuah task: video, audio, atau subtitle. Unduhan file biasa (mp4) punya satu
 * track video. HLS dengan audio terpisah punya beberapa track. Dihapus otomatis bersama task-nya.
 */
@Entity(
    tableName = "track_tasks",
    foreignKeys = [
        ForeignKey(
            entity = DownloadTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        // Berawalan taskId, jadi sekaligus melayani pencarian track per task.
        Index(value = ["taskId", "trackIndex"], unique = true),
    ],
)
data class TrackTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    /** Urutan track dalam task, mulai dari 0. Dipakai nama file sementara (lihat StoragePaths). */
    val trackIndex: Int,
    val kind: TrackKind,
    /** URL media atau playlist track ini. */
    val url: String,
    val label: String? = null,
    val languageTag: String? = null,
    val status: PartStatus = PartStatus.PENDING,
    val totalParts: Int = 0,
    val bytesDone: Long = 0,

    // --- khusus HLS terenkripsi dan fMP4 ---
    /** Contoh "AES-128", null bila tidak terenkripsi. */
    val keyMethod: String? = null,
    val keyUrl: String? = null,
    /** IV dalam bentuk hex bila playlist menyebutkannya. */
    val keyIv: String? = null,
    /** URL init segment (#EXT-X-MAP) untuk fMP4. */
    val initSegmentUrl: String? = null,

    /** Nama file sementara untuk hasil gabungan track ini, relatif terhadap tempDir task. */
    val tempFileName: String? = null,
)
