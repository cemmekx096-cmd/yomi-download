package eu.kanade.tachiyomi.animesource.model

class SEpisode {
    lateinit var url: String
    lateinit var name: String
    var date_upload: Long = 0
    var episode_number: Float = -1f
    var scanlator: String? = null

    companion object {
        fun create(): SEpisode = SEpisode()
    }
}
