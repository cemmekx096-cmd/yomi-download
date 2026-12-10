// app/src/main/java/id/yomi/app/player/QualityMenu.kt
package id.yomi.app.player

/** Satu baris di daftar pilihan: "Drive 720p", "P2p 480p", atau "720p" bila sumber tak punya penyedia. */
data class QualityOption(
    /** Nama penyedia seperti ditulis sumber, atau null. */
    val provider: String?,
    val height: Int?,
    /** Teks untuk ditampilkan. */
    val label: String,
    val candidate: PlayCandidate,
)

/** Pilihan terakhir pengguna, disimpan untuk menyarankan pilihan serupa berikutnya. */
data class QualityChoice(val provider: String?, val height: Int?) {
    companion object {
        fun of(option: QualityOption) = QualityChoice(option.provider, option.height)
    }
}

/** Bentuk teks [QualityChoice] untuk SharedPreferences: "<tinggi atau ->|<penyedia>". */
object QualityChoiceCodec {
    fun encode(c: QualityChoice): String = "${c.height ?: "-"}|${c.provider.orEmpty()}"

    fun decode(text: String?): QualityChoice? {
        val i = text?.indexOf('|') ?: return null
        if (i < 0) return null
        val h = text.substring(0, i)
        val height = if (h == "-") null else h.toIntOrNull() ?: return null
        return QualityChoice(text.substring(i + 1).ifEmpty { null }, height)
    }
}

/**
 * Daftar pilihan penyedia + resolusi yang datar dan mudah dipilih, plus aturan pilihan yang disarankan.
 * Murni dan teruji.
 */
object QualityMenu {

    /**
     * Penyedia dan resolusi dibaca dari label kandidat: tinggi dari "NNNp", sisanya (tanpa kata "p" angka)
     * dianggap nama penyedia. Urutan: penyedia menurut kemunculan pertama di sumber, di dalam penyedia
     * resolusi naik (kecil ke besar), tinggi tak diketahui paling belakang. Baris kembar (penyedia dan tinggi
     * sama, tanpa membedakan huruf besar kecil) hanya dipakai yang pertama; link kosong dibuang.
     */
    fun build(candidates: List<PlayCandidate>): List<QualityOption> {
        val parsed = candidates.filter { it.url.isNotBlank() }.map { c ->
            val height = QualityLabel.heightOf(c.quality)
            val provider = providerOf(c.quality)
            QualityOption(provider, height, labelOf(c.quality, provider, height), c)
        }
        val providerOrder = LinkedHashMap<String, Int>()
        for (o in parsed) providerOrder.getOrPut(o.provider.orEmpty().lowercase()) { providerOrder.size }
        val sorted = parsed.sortedWith(
            compareBy<QualityOption>({ providerOrder.getValue(it.provider.orEmpty().lowercase()) }, { it.height ?: Int.MAX_VALUE }),
        )
        val seen = HashSet<Pair<String, Int?>>()
        return sorted.filter { seen.add(it.provider.orEmpty().lowercase() to it.height) }
    }

    /**
     * Pilihan yang disarankan: sama persis dengan [saved] (penyedia dan tinggi), atau penyedia yang sama
     * dengan tinggi terdekat (sama atau di bawah dulu), atau tinggi yang sama di penyedia lain, atau yang
     * terbaik (tertinggi; seri: penyedia yang muncul lebih dulu). Null bila daftar kosong.
     */
    fun recommend(options: List<QualityOption>, saved: QualityChoice?): QualityOption? {
        if (options.isEmpty()) return null
        val best = options.withIndex().sortedWith(
            compareBy({ -(it.value.height ?: -1) }, { it.index }),
        ).first().value
        if (saved == null) return best
        fun sameProvider(o: QualityOption) = o.provider.orEmpty().equals(saved.provider.orEmpty(), ignoreCase = true)
        options.firstOrNull { sameProvider(it) && it.height == saved.height }?.let { return it }
        val h = saved.height
        if (h != null) {
            val inProvider = options.filter { sameProvider(it) && it.height != null }
            if (inProvider.isNotEmpty()) {
                return inProvider.sortedWith(compareBy({ closeness(it.height!!, h) }, { it.height })).first()
            }
            options.firstOrNull { it.height == h }?.let { return it }
        }
        return best
    }

    /** Makin kecil makin dekat: sama atau di bawah didahulukan daripada yang di atas. */
    private fun closeness(height: Int, wanted: Int): Long =
        if (height <= wanted) (wanted - height).toLong() else 1_000_000L + (height - wanted)

    private fun providerOf(label: String): String? {
        val stripped = label.replace(Regex("(?i)\\b\\d{3,4}\\s*p\\b"), " ")
            .replace(Regex("[\\s\\-_:|/()\\[\\]]+"), " ").trim()
        return stripped.ifEmpty { null }
    }

    private fun labelOf(original: String, provider: String?, height: Int?): String = when {
        provider != null && height != null -> "${provider.replaceFirstChar { it.uppercase() }} ${height}p"
        height != null -> "${height}p"
        else -> original.trim()
    }
}
