package id.yomi.app.ui.shell

/** Lima tab navigasi bawah, urutan sama dengan dokumen serah terima. */
enum class MainTab { HOME, BROWSE, UPDATES, DOWNLOADS, HISTORY }

data class ShellUiState(
    val tab: MainTab,
    /** Jumlah antrean unduhan, ditampilkan sebagai lencana di tab Unduhan. 0 = sembunyikan. */
    val queueCount: Int,
    /** Jumlah episode baru, ditampilkan sebagai lencana di tab Diperbarui. 0 = sembunyikan. */
    val newEpisodeCount: Int,
    /** True bila Mode penyamaran aktif: banner tipis tampil di atas. */
    val incognito: Boolean,
)

fun interface ShellActions {
    fun onTab(tab: MainTab)
}

/** Teks lencana: angka biasa, "99+" bila lebih dari 99. */
fun badgeText(count: Int): String = if (count > 99) "99+" else count.toString()

/**
 * Skala ikon tab: mengecil saat ditekan, sedikit membesar saat tab dipilih, normal bila tidak.
 * Perpindahan antar nilai dianimasikan (memantul) oleh MainShell.
 */
fun tabIconScale(pressed: Boolean, selected: Boolean): Float = when {
    pressed -> 0.82f
    selected -> 1.12f
    else -> 1f
}
