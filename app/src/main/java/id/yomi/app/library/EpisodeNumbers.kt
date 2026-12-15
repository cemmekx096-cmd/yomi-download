// app/src/main/java/id/yomi/app/library/EpisodeNumbers.kt
package id.yomi.app.library

/**
 * Menentukan nomor episode. Sumber sering tidak mengisi nomor (nilai -1), padahal urutan "tonton berikutnya"
 * dan lencana bergantung padanya. Murni.
 */
object EpisodeNumbers {

    private val LABELED = Regex("""(?i)\b(?:episode|eps|ep|e)\.?\s*(\d+(?:\.\d+)?)""")
    private val ANY_NUMBER = Regex("""\d+(?:\.\d+)?""")

    /**
     * Nomor dari sumber bila bernilai positif; kalau tidak, dibaca dari nama ("Episode 12", "Ep. 3.5", atau
     * angka terakhir di nama); kalau tetap tidak ada, urutan di daftar ditambah 1.
     */
    fun resolve(sourceNumber: Float, name: String, index: Int): Float {
        if (sourceNumber > 0f) return sourceNumber
        return fromName(name) ?: (index + 1).toFloat()
    }

    fun fromName(name: String): Float? {
        LABELED.find(name)?.groupValues?.get(1)?.toFloatOrNull()?.let { if (it > 0f) return it }
        val last = ANY_NUMBER.findAll(name).lastOrNull()?.value?.toFloatOrNull()
        return last?.takeIf { it > 0f }
    }
}
