// app/src/main/java/id/yomi/app/player/PrefsWatchStore.kt
package id.yomi.app.player

import android.content.Context

/**
 * [WatchStore] di SharedPreferences (tidak menyentuh database unduhan). Dipangkas ke [MAX_ENTRIES]
 * catatan terbaru. Lapisan Android tipis; aturan ada di WatchProgressCodec/WatchRules yang teruji.
 */
class PrefsWatchStore(context: Context) : WatchStore {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun get(key: String): WatchProgress? = WatchProgressCodec.decode(prefs.getString(key, null))

    override fun put(key: String, progress: WatchProgress) {
        val editor = prefs.edit().putString(key, WatchProgressCodec.encode(progress))
        val all = prefs.all
        if (all.size >= MAX_ENTRIES) {
            val ages = all.mapNotNull { (k, v) -> WatchProgressCodec.decode(v as? String)?.let { k to it.updatedAtMs } }.toMap()
            WatchRules.keysToPrune(ages, MAX_ENTRIES - 1).forEach { editor.remove(it) }
        }
        editor.apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    private companion object {
        const val FILE = "yomi_watch"
        const val MAX_ENTRIES = 500
    }
}
