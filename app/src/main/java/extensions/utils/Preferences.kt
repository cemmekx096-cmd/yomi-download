package extensions.utils

import android.content.Context
import android.content.SharedPreferences
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.compat.AppContext

/**
 * Preferensi per sumber, disimpan di berkas "source_<id sumber>". Namanya meniru Aniyomi supaya
 * extension yang memakai `getPreferencesLazy()` jalan tanpa diubah. [migration] dijalankan sekali saat dibuka.
 */
fun AnimeHttpSource.getPreferences(migration: SharedPreferences.() -> Unit = {}): SharedPreferences =
    AppContext.app.getSharedPreferences("source_$id", Context.MODE_PRIVATE).also(migration)

fun AnimeHttpSource.getPreferencesLazy(migration: SharedPreferences.() -> Unit = {}): Lazy<SharedPreferences> =
    lazy { getPreferences(migration) }
    