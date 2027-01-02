// app/src/main/java/id/yomi/app/settings/UpdateSchedulePlan.kt
package id.yomi.app.settings

/** Rencana penjadwalan cek episode baru, diturunkan dari pengaturan. Murni. */
sealed interface UpdateSchedulePlan {
    /** Pembaruan otomatis mati: batalkan jadwal. */
    data object Disabled : UpdateSchedulePlan

    /** Jalankan berkala tiap [hours] jam; bila [unmeteredOnly], hanya di jaringan tak berkuota (Wi-Fi). */
    data class Every(val hours: Int, val unmeteredOnly: Boolean = false) : UpdateSchedulePlan

    companion object {
        const val MAX_HOURS = 168

        fun of(autoUpdateEveryHours: Int?, wifiOnly: Boolean = false): UpdateSchedulePlan {
            val h = autoUpdateEveryHours ?: return Disabled
            return if (h <= 0) Disabled else Every(h.coerceAtMost(MAX_HOURS), wifiOnly)
        }
    }
}
