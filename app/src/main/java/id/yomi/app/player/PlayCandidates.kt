// app/src/main/java/id/yomi/app/player/PlayCandidates.kt
package id.yomi.app.player

/** Satu pilihan video dari sumber, sudah lepas dari kelas extension. */
data class PlayCandidate(
    val quality: String,
    val url: String,
    val headers: Map<String, String>,
    /** Link subtitle yang ditawarkan bersama video ini, atau null. */
    val subtitleUrl: String? = null,
)

/** Membaca tinggi video dari label kualitas seperti "1080p", "720P", "HD 480p". Murni dan teruji. */
object QualityLabel {
    private val PIXELS = Regex("(\\d{3,4})\\s*[pP]\\b")

    fun heightOf(label: String): Int? = PIXELS.find(label)?.groupValues?.get(1)?.toIntOrNull()
}

/** Memilih video yang diputar dari daftar pilihan sumber. Murni dan teruji. */
object PlayPicker {

    /**
     * Link kosong dibuang. Bila [preferredHeight] ada: yang tingginya sama atau paling dekat di bawahnya,
     * lalu yang lebih tinggi dari terkecil. Tanpa preferensi: tertinggi dulu. Tinggi tak diketahui paling
     * belakang. Urutan asli dipertahankan bila nilainya sama.
     */
    fun order(candidates: List<PlayCandidate>, preferredHeight: Int? = null): List<PlayCandidate> {
        fun score(c: PlayCandidate): Long {
            val h = QualityLabel.heightOf(c.quality) ?: return Long.MAX_VALUE
            return when {
                preferredHeight == null -> -h.toLong()
                h <= preferredHeight -> (preferredHeight - h).toLong()
                else -> 1_000_000L + (h - preferredHeight)
            }
        }
        return candidates.filter { it.url.isNotBlank() }.sortedBy { score(it) }
    }

    fun pick(candidates: List<PlayCandidate>, preferredHeight: Int? = null): PlayCandidate? =
        order(candidates, preferredHeight).firstOrNull()

    /**
     * Untuk memperbarui link: yang labelnya sama persis dengan [wantedQuality] (tanpa membedakan huruf
     * besar kecil) dipilih lebih dulu; bila tidak ada, yang tingginya terdekat; bila label tidak
     * punya tinggi, pilihan terbaik seperti biasa.
     */
    fun pickQuality(candidates: List<PlayCandidate>, wantedQuality: String?): PlayCandidate? {
        if (wantedQuality.isNullOrBlank()) return pick(candidates)
        val usable = candidates.filter { it.url.isNotBlank() }
        usable.firstOrNull { it.quality.equals(wantedQuality, ignoreCase = true) }?.let { return it }
        return pick(usable, QualityLabel.heightOf(wantedQuality))
    }
}

/** Menggabung header: nama dibandingkan tanpa membedakan huruf besar kecil, [override] menang. */
object HeaderMerge {
    fun merge(base: Map<String, String>, override: Map<String, String>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for ((k, v) in base) result[k] = v
        for ((k, v) in override) {
            result.keys.firstOrNull { it.equals(k, ignoreCase = true) }?.let { result.remove(it) }
            result[k] = v
        }
        return result
    }
}
