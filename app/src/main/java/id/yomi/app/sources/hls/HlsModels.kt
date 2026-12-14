// app/src/main/java/id/yomi/app/sources/hls/HlsModels.kt
package id.yomi.app.sources.hls

/** Satu varian kualitas dari master playlist (#EXT-X-STREAM-INF). [url] sudah absolut. */
data class HlsVariant(
    val url: String,
    val bandwidth: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val name: String? = null,
    val codecs: String? = null,
    val audioGroup: String? = null,
    val subtitleGroup: String? = null,
)

/** Trek tambahan (#EXT-X-MEDIA): audio, subtitle, dst. [url] absolut, null bila trek menyatu di varian. */
data class HlsMedia(
    val type: String,
    val groupId: String,
    val name: String,
    val language: String?,
    val url: String?,
    val isDefault: Boolean,
)

data class HlsMaster(val variants: List<HlsVariant>, val media: List<HlsMedia>) {
    /** Playlist master punya varian; kalau tidak, isinya playlist media biasa. */
    val isMaster: Boolean get() = variants.isNotEmpty()

    fun media(type: String): List<HlsMedia> = media.filter { it.type.equals(type, ignoreCase = true) }
}
