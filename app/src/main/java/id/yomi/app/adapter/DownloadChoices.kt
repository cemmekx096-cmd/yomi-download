// app/src/main/java/id/yomi/app/adapter/DownloadChoices.kt
package id.yomi.app.adapter

import id.yomi.app.contract.QualityPreference
import id.yomi.app.contract.VideoVariant
import id.yomi.app.download.select.VariantSelector
import id.yomi.app.player.PlayerSources
import id.yomi.app.player.QualityChoice
import id.yomi.app.player.QualityMenu
import id.yomi.app.player.QualityOption

/**
 * Pilihan dialog Unduh: mengubah daftar kualitas/penyedia dari sumber menjadi [VideoVariant] kontrak
 * dan memilih kembali pilihan yang sama untuk episode lain. Murni (tanpa Android).
 *
 * Id varian stabil antar episode, "<penyedia huruf kecil>|<tinggi atau ->", supaya satu pilihan di dialog
 * bisa dipakai untuk banyak episode sekaligus walau link tiap episode berbeda.
 */
object DownloadChoices {

    fun variantId(option: QualityOption): String = "${option.provider.orEmpty().lowercase()}|${option.height ?: "-"}"

    /** Kebalikan [variantId]; null bila bentuknya salah. */
    fun choiceOf(variantId: String): QualityChoice? {
        val i = variantId.indexOf('|')
        if (i < 0) return null
        val h = variantId.substring(i + 1)
        val height = if (h == "-") null else h.toIntOrNull() ?: return null
        return QualityChoice(variantId.substring(0, i).ifEmpty { null }, height)
    }

    fun variant(option: QualityOption): VideoVariant = VideoVariant(
        id = variantId(option),
        label = option.label,
        height = option.height,
        bitrateBps = null,
        url = option.candidate.url,
        kind = PlayerSources.streaming(option.candidate.url, option.candidate.headers).kind,
        providerId = option.provider?.lowercase(),
        providerName = option.provider,
    )

    fun variants(options: List<QualityOption>): List<VideoVariant> = options.map(::variant)

    /**
     * Pilihan untuk satu episode. Id null: yang terbaik (tertinggi). Id yang cocok persis dipakai;
     * bila episode ini tidak punya persis itu, yang terdekat (penyedia sama dengan tinggi sama atau
     * di bawahnya, lalu tinggi sama di penyedia lain, lalu yang terbaik).
     */
    fun pick(options: List<QualityOption>, variantId: String?): QualityOption? {
        if (options.isEmpty()) return null
        if (variantId == null) return QualityMenu.recommend(options, null)
        options.firstOrNull { variantId(it) == variantId }?.let { return it }
        return QualityMenu.recommend(options, choiceOf(variantId))
    }

    /**
     * Pilihan "Otomatis" menurut pengaturan unduhan. Bila resolusi tujuan ([height]) diisi, yang sama
     * atau terdekat di bawahnya dipilih; bila tidak, kualitas bawaan: terendah, atau tertinggi (juga
     * untuk AUTO dan LAST_USED). [providers] mengurutkan penyedia pilihan (didahulukan sebelum resolusi).
     */
    fun pickAuto(options: List<QualityOption>, height: Int?, providers: List<String>, quality: QualityPreference): QualityOption? {
        if (options.isEmpty()) return null
        val target = height?.takeIf { it > 0 } ?: if (quality == QualityPreference.LOWEST) 1 else null
        val first = VariantSelector.pick(variants(options), target, providers) ?: return null
        return options.firstOrNull { variantId(it) == first.id }
    }

    /** Ringkasan hasil menambah unduhan untuk ditampilkan; [failures] berisi pesan galat per episode. */
    fun summary(added: Int, failures: List<String>): String = when {
        failures.isEmpty() -> "$added episode ditambahkan ke antrean."
        added == 0 -> "Semua gagal ditambahkan: ${failures.first()}"
        else -> "$added ditambahkan, ${failures.size} gagal: ${failures.first()}"
    }
}
