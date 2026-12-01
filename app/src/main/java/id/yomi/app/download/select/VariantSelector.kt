// app/src/main/java/id/yomi/app/download/select/VariantSelector.kt
package id.yomi.app.download.select

import id.yomi.app.contract.VideoVariant

/** Mana yang didahulukan saat memilih: urutan penyedia atau kecocokan resolusi. */
enum class SelectionPriority { PROVIDER_FIRST, RESOLUTION_FIRST }

/**
 * Mengurutkan pilihan video menurut keinginan pengguna. Pilihan pertama dicoba lebih dulu, sisanya
 * adalah cadangan (fallback) bila penyedia atau link gagal. Murni dan stabil: bila nilai sama, urutan
 * asli dipertahankan.
 *
 *  - Penyedia: sesuai urutan [preferredProviders]; penyedia yang tidak terdaftar atau tanpa id berada
 *    di belakang semua yang terdaftar.
 *  - Resolusi: bila [preferredHeight] ada, yang tingginya sama atau paling dekat di bawahnya didahulukan,
 *    lalu yang lebih tinggi dari terkecil ke terbesar; tinggi tak diketahui paling belakang. Bila
 *    [preferredHeight] null, yang tertinggi didahulukan.
 */
object VariantSelector {

    fun order(
        variants: List<VideoVariant>,
        preferredHeight: Int?,
        preferredProviders: List<String>,
        priority: SelectionPriority = SelectionPriority.PROVIDER_FIRST,
    ): List<VideoVariant> {
        val rank = preferredProviders.map { it.lowercase() }.withIndex().associate { it.value to it.index }
        val unlisted = preferredProviders.size
        fun providerRank(v: VideoVariant): Int = v.providerId?.lowercase()?.let { rank[it] } ?: unlisted
        fun heightRank(v: VideoVariant): Long = heightScore(v.height, preferredHeight)

        val comparator = when (priority) {
            SelectionPriority.PROVIDER_FIRST ->
                compareBy<VideoVariant> { providerRank(it) }.thenBy { heightRank(it) }
            SelectionPriority.RESOLUTION_FIRST ->
                compareBy<VideoVariant> { heightRank(it) }.thenBy { providerRank(it) }
        }
        return variants.sortedWith(comparator) // sortedWith stabil
    }

    /** Pilihan pertama, atau null bila daftar kosong. */
    fun pick(
        variants: List<VideoVariant>,
        preferredHeight: Int?,
        preferredProviders: List<String>,
        priority: SelectionPriority = SelectionPriority.PROVIDER_FIRST,
    ): VideoVariant? = order(variants, preferredHeight, preferredProviders, priority).firstOrNull()

    /** Makin kecil makin diutamakan. */
    internal fun heightScore(height: Int?, preferred: Int?): Long = when {
        height == null -> Long.MAX_VALUE
        preferred == null -> -height.toLong()
        height <= preferred -> (preferred - height).toLong()
        else -> 1_000_000L + (height - preferred)
    }
}
