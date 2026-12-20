// app/src/main/java/id/yomi/app/local/LocalIds.kt
package id.yomi.app.local

/**
 * Id anime dan episode lokal. Anime: "local:<nama folder>" (bentuk yang sama dengan anime sumber, dengan
 * kunci sumber "local"). Episode: "local/<alamat file>"; alamat file dipakai langsung oleh pemutar.
 * Dengan begini pustaka tidak perlu kolom baru.
 */
object LocalIds {
    const val SOURCE_KEY = "local"
    private const val EPISODE_PREFIX = "local/"

    fun series(folderName: String): String = "$SOURCE_KEY:$folderName"

    fun episode(uri: String): String = EPISODE_PREFIX + uri

    fun isLocalSeries(seriesId: String): Boolean = seriesId.startsWith("$SOURCE_KEY:") && seriesId.length > SOURCE_KEY.length + 1

    /** Alamat file dari id episode; null bila bukan id episode lokal. */
    fun uriOf(episodeId: String): String? =
        if (episodeId.startsWith(EPISODE_PREFIX) && episodeId.length > EPISODE_PREFIX.length) {
            episodeId.substring(EPISODE_PREFIX.length)
        } else {
            null
        }
}
