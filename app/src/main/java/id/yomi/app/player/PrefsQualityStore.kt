// app/src/main/java/id/yomi/app/player/PrefsQualityStore.kt
package id.yomi.app.player

import android.content.Context

/** Menyimpan pilihan penyedia + resolusi terakhir di SharedPreferences. Lapisan Android tipis. */
class PrefsQualityStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("yomi_quality", Context.MODE_PRIVATE)

    fun get(): QualityChoice? = QualityChoiceCodec.decode(prefs.getString(KEY, null))

    fun put(choice: QualityChoice) {
        prefs.edit().putString(KEY, QualityChoiceCodec.encode(choice)).apply()
    }

    private companion object {
        const val KEY = "last_choice"
    }
}
