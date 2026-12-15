// app/src/main/java/id/yomi/app/sources/SourceEnablement.kt
package id.yomi.app.sources

/** Aturan mengaktifkan dan menonaktifkan sumber. Selalu tersisa minimal satu sumber aktif. Murni. */
object SourceEnablement {

    fun enabledKeys(all: List<String>, disabled: Set<String>): List<String> = all.filter { it !in disabled }

    /**
     * Himpunan sumber nonaktif baru setelah [key] diaktifkan/dinonaktifkan. Kunci yang tidak dikenal
     * dibuang dari hasil; menonaktifkan sumber aktif terakhir ditolak (hasil tidak berubah).
     */
    fun withEnabled(disabled: Set<String>, all: List<String>, key: String, enabled: Boolean): Set<String> {
        val cleaned = disabled.filter { it in all }.toSet()
        if (key !in all) return cleaned
        if (enabled) return cleaned - key
        val remaining = enabledKeys(all, cleaned).size
        return if (remaining <= 1) cleaned else cleaned + key
    }

    fun isEnabled(key: String, disabled: Set<String>): Boolean = key !in disabled
}
