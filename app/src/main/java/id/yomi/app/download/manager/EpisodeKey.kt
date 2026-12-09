// app/src/main/java/id/yomi/app/download/manager/EpisodeKey.kt
package id.yomi.app.download.manager

/** Id episode bentuk "<kunci sumber>/<url episode di sumber>". Satu tempat untuk membentuk dan membaca. Murni dan teruji. */
object EpisodeKey {

    /** Kunci sumber dari namanya: huruf kecil, spasi menjadi tanda hubung. */
    fun sourceKey(sourceName: String): String = sourceName.trim().lowercase().replace(' ', '-')

    fun compose(sourceKey: String, episodeRef: String): String = "$sourceKey/$episodeRef"

    /** Memecah id menjadi kunci sumber dan url episode; null bila bentuknya tidak cocok. */
    fun parse(episodeId: String): Pair<String, String>? {
        val slash = episodeId.indexOf('/')
        if (slash <= 0 || slash == episodeId.length - 1) return null
        return episodeId.substring(0, slash) to episodeId.substring(slash + 1)
    }
}
