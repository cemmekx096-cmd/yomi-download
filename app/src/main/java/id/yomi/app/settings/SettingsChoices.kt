// app/src/main/java/id/yomi/app/settings/SettingsChoices.kt
package id.yomi.app.settings

import java.util.Locale

/** Pilihan dan teks untuk layar pengaturan. Murni. */
object SettingsChoices {
    /** Pilihan pembaruan otomatis (jam); null = mati. */
    val autoUpdateHours: List<Int?> = listOf(null, 6, 12, 24)

    /** Pilihan batas kecepatan (kilobit per detik); null = tanpa batas. */
    val speedLimitKbps: List<Int?> = listOf(null, 500, 1000, 2000, 5000, 10000)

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
