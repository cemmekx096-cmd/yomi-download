// app/src/main/java/id/yomi/app/settings/SettingsChoices.kt
package id.yomi.app.settings

import id.yomi.app.contract.QualityPreference
import java.util.Locale

/** Pilihan dan teks untuk layar pengaturan. Murni. */
object SettingsChoices {
    /** Pilihan pembaruan otomatis (jam); null = mati. */
    val autoUpdateHours: List<Int?> = listOf(null, 6, 12, 24)

    /** Pilihan batas kecepatan (kilobit per detik); null = tanpa batas. */
    val speedLimitKbps: List<Int?> = listOf(null, 500, 1000, 2000, 5000, 10000)

    /** Resolusi tujuan unduhan (tinggi piksel); null = ikuti kualitas bawaan. */
    val preferredHeights: List<Int?> = listOf(null, 360, 480, 720, 1080)

    /** Kualitas bawaan yang bisa dipilih di Pengaturan. AUTO dan LAST_USED dianggap tertinggi. */
    val qualityPreferences: List<QualityPreference> = listOf(QualityPreference.HIGHEST, QualityPreference.LOWEST)

    fun heightLabel(height: Int?): String = if (height == null || height <= 0) "Ikuti kualitas bawaan" else "${height}p"

    fun qualityLabel(quality: QualityPreference): String = when (quality) {
        QualityPreference.LOWEST -> "Terendah (hemat kuota)"
        else -> "Tertinggi"
    }

    fun autoUpdateLabel(hours: Int?): String = when {
        hours == null || hours <= 0 -> "Mati"
        hours == 24 -> "Tiap hari"
        else -> "Tiap $hours jam"
    }

    fun speedLabel(kbps: Int?): String = when {
        kbps == null || kbps <= 0 -> "Tanpa batas"
        kbps < 1000 -> "$kbps kbps"
        kbps % 1000 == 0 -> "${kbps / 1000} Mbps"
        else -> String.format(Locale.US, "%.1f Mbps", kbps / 1000f)
    }
}
