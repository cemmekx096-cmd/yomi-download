package eu.kanade.tachiyomi.animesource.model

/** Versi ringkas SAnime Aniyomi: nama field dan konstanta dipertahankan agar kode extension bisa disalin apa adanya. */
class SAnime {
    lateinit var url: String
    lateinit var title: String
    var artist: String? = null
    var author: String? = null
    var description: String? = null
    var genre: String? = null
    var status: Int = UNKNOWN
    var thumbnail_url: String? = null
    var initialized: Boolean = false

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6

        fun create(): SAnime = SAnime()
    }
}
