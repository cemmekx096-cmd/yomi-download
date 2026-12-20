// app/src/main/java/id/yomi/app/local/LocalFolderPrefs.kt
package id.yomi.app.local

import android.content.Context

/** Menyimpan alamat folder utama anime lokal pilihan pengguna (SharedPreferences `yomi_local`). */
class LocalFolderPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("yomi_local", Context.MODE_PRIVATE)

    fun get(): String? = prefs.getString(KEY_TREE, null)?.takeIf { it.isNotBlank() }

    fun set(uri: String?) {
        prefs.edit().apply { if (uri == null) remove(KEY_TREE) else putString(KEY_TREE, uri) }.apply()
    }

    private companion object {
        const val KEY_TREE = "tree_uri"
    }
}
