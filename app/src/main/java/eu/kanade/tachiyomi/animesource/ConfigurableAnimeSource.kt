package eu.kanade.tachiyomi.animesource

import androidx.preference.PreferenceScreen

/**
 * Sumber yang punya pengaturan sendiri (mis. kualitas bawaan). Layar preferensi diisi oleh sumber,
 * lalu Yomi menampilkannya di halaman pengaturan sumber.
 */
interface ConfigurableAnimeSource {
    fun setupPreferenceScreen(screen: PreferenceScreen)
}
