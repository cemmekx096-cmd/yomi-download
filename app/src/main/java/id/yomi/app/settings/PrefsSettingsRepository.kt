// app/src/main/java/id/yomi/app/settings/PrefsSettingsRepository.kt
package id.yomi.app.settings

import android.content.Context
import android.util.Log
import id.yomi.app.contract.AppSettings
import id.yomi.app.contract.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Pengaturan app yang disimpan di SharedPreferences "yomi_settings" (satu kunci teks per kolom, lihat
 * [SettingsCodec]). Dibaca sekali saat dibuat; [update] menyimpan semua kolom sekaligus (atomik) lalu
 * menyiarkan nilai baru. Data rusak jatuh ke nilai bawaan, tidak pernah menjatuhkan app.
 */
class PrefsSettingsRepository(context: Context) : SettingsRepository {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val lock = Mutex()
    private val state = MutableStateFlow(load())

    override val settings: StateFlow<AppSettings> = state.asStateFlow()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        lock.withLock {
            val next = SettingsCodec.normalize(transform(state.value))
            if (next == state.value) return@withLock
            withContext(Dispatchers.IO) {
                val editor = prefs.edit().clear()
                SettingsCodec.encode(next).forEach { (k, v) -> editor.putString(k, v) }
                if (!editor.commit()) Log.w(TAG, "Penyimpanan pengaturan gagal; nilai hanya berlaku sampai app ditutup")
            }
            state.value = next
        }
    }

    private fun load(): AppSettings = try {
        val raw = HashMap<String, String>()
        for ((k, v) in prefs.all) if (v is String) raw[k] = v
        SettingsCodec.decode(raw)
    } catch (e: Exception) {
        Log.w(TAG, "Gagal membaca pengaturan, memakai bawaan: $e")
        AppSettings()
    }

    private companion object {
        const val FILE = "yomi_settings"
        const val TAG = "YomiSettings"
    }
}
