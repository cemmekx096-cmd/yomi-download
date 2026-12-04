// app/src/main/java/id/yomi/app/download/progress/DownloadFormat.kt
package id.yomi.app.download.progress

import id.yomi.app.download.net.SpeedLimits

/** Hasil membaca batas kecepatan yang diketik pengguna. */
sealed interface SpeedLimitParse {
    /** [kbps] null berarti tanpa batas (kolom kosong atau 0). */
    data class Ok(val kbps: Int?) : SpeedLimitParse

    data class Invalid(val message: String) : SpeedLimitParse
}

/**
 * Teks yang dilihat dan diketik pengguna di layar unduhan: ukuran, kecepatan, sisa waktu, dan batas
 * kecepatan. Murni dan tidak bergantung pada Locale perangkat (koma sebagai pemisah desimal, bahasa
 * Indonesia). Satuan ukuran memakai kelipatan 1024 dengan label KB, MB, GB, seperti kebanyakan app.
 */
object DownloadFormat {
    private val UNITS = listOf("B", "KB", "MB", "GB", "TB")

    /** Contoh: 512 B, 1,5 KB, 12,3 MB. Nilai negatif diperlakukan nol. */
    fun bytes(value: Long): String {
        if (value <= 0L) return "0 B"
        var scaled = value.toDouble()
        var unit = 0
        while (scaled >= 1024.0 && unit < UNITS.lastIndex) {
            scaled /= 1024.0
            unit++
        }
        if (unit == 0) return "$value B"
        // satu desimal, dibulatkan secara manual agar tidak bergantung Locale
        val tenths = Math.round(scaled * 10.0)
        val text = "${tenths / 10},${tenths % 10}"
        return "$text ${UNITS[unit]}"
    }

    fun speed(bytesPerSec: Long): String = bytes(bytesPerSec) + "/s"

    /** "—" bila belum diketahui. Contoh: 45 dtk, 3 mnt 5 dtk, 1 j 2 mnt. */
    fun eta(seconds: Long?): String {
        if (seconds == null || seconds < 0L) return "—"
        if (seconds < 60L) return "$seconds dtk"
        if (seconds < 3600L) return "${seconds / 60} mnt ${seconds % 60} dtk"
        val hours = seconds / 3600L
        if (hours >= 100L) return "lebih dari 99 j"
        return "$hours j ${(seconds % 3600L) / 60} mnt"
    }

    /** "12,3 MB / 45,0 MB" atau "12,3 MB" bila total belum diketahui. */
    fun progress(done: Long, total: Long?): String =
        if (total != null && total > 0L) "${bytes(done)} / ${bytes(total)}" else bytes(done)

    /**
     * Membaca isian batas kecepatan. Kolom kosong atau 0 berarti tanpa batas. [mbps] true bila satuannya
     * Mbps (megabit per detik), false untuk kbps. Koma atau titik boleh dipakai sebagai desimal.
     */
    fun parseSpeedLimit(text: String, mbps: Boolean): SpeedLimitParse {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return SpeedLimitParse.Ok(null)
        val number = t.toDoubleOrNull()
        if (number == null || number.isNaN() || number.isInfinite() || number < 0.0) {
            return SpeedLimitParse.Invalid("Batas kecepatan harus berupa angka, contoh 500 atau 1,5.")
        }
        if (number == 0.0) return SpeedLimitParse.Ok(null)
        val kbps = if (mbps) SpeedLimits.mbpsToKbps(number).toDouble() else Math.round(number).toDouble()
        if (kbps < 1.0) return SpeedLimitParse.Invalid("Batas terlalu kecil; minimal 1 kbps.")
        if (kbps > MAX_LIMIT_KBPS) return SpeedLimitParse.Invalid("Batas terlalu besar; maksimal 1.000.000 kbps (1 Gbps).")
        return SpeedLimitParse.Ok(kbps.toInt())
    }

    private const val MAX_LIMIT_KBPS = 1_000_000.0
}
