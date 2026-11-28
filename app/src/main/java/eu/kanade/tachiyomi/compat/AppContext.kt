package eu.kanade.tachiyomi.compat

import android.app.Application

/** Pengganti Injekt.get<Application>() milik Aniyomi. Diisi dari Application.onCreate. */
object AppContext {
    lateinit var app: Application
}
