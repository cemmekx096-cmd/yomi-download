// app/src/main/java/id/yomi/app/download/manager/NetworkPolicy.kt
package id.yomi.app.download.manager

/** Jenis jaringan aktif untuk keputusan "Hanya Wi-Fi". */
enum class NetworkKind {
    /** Tidak ada jaringan yang bisa ke internet. */
    NONE,

    /** Ada internet tetapi berkuota (data seluler, atau Wi-Fi yang ditandai berkuota). */
    METERED,

    /** Ada internet dan tidak berkuota (Wi-Fi biasa, ethernet). */
    UNMETERED,
}

/** Aturan kapan mesin boleh mengunduh. Murni (tanpa Android) dan teruji. */
object NetworkPolicy {

    /** Membentuk jenis jaringan dari dua kemampuan yang dilaporkan Android. */
    fun kindOf(hasInternet: Boolean, notMetered: Boolean): NetworkKind = when {
        !hasInternet -> NetworkKind.NONE
        notMetered -> NetworkKind.UNMETERED
        else -> NetworkKind.METERED
    }

    /**
     * Boleh mengunduh? Tanpa "Hanya Wi-Fi" selalu boleh (tanpa jaringan unduhan gagal dengan pesan
     * jaringan seperti biasa). Dengan "Hanya Wi-Fi" hanya saat jaringan tidak berkuota.
     */
    fun allowed(wifiOnly: Boolean, kind: NetworkKind): Boolean = !wifiOnly || kind == NetworkKind.UNMETERED
}
