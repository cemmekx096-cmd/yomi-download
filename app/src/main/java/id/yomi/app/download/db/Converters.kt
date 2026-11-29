// app/src/main/java/id/yomi/app/download/db/Converters.kt
package id.yomi.app.download.db

import androidx.room.TypeConverter
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.PartStatus
import id.yomi.app.download.model.TrackKind

/**
 * Adapter Room untuk enum. Semua logika ada di [EnumCodec] (murni dan teruji); kelas ini hanya
 * menyambungkannya ke Room. Enum disimpan sebagai nama konstanta (String), jadi nama konstanta
 * tidak boleh diubah (dijaga oleh DownloadEnumsTest).
 */
class Converters {

    @TypeConverter
    fun statusToString(value: DownloadStatus): String = value.name

    @TypeConverter
    fun stringToStatus(value: String): DownloadStatus = EnumCodec.status(value)

    @TypeConverter
    fun partStatusToString(value: PartStatus): String = value.name

    @TypeConverter
    fun stringToPartStatus(value: String): PartStatus = EnumCodec.partStatus(value)

    @TypeConverter
    fun trackKindToString(value: TrackKind): String = value.name

    @TypeConverter
    fun stringToTrackKind(value: String): TrackKind = EnumCodec.trackKind(value)

    @TypeConverter
    fun downloadTypeToString(value: DownloadType): String = value.name

    @TypeConverter
    fun stringToDownloadType(value: String): DownloadType = EnumCodec.downloadType(value)
}
