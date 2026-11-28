package uy.kohesive.injekt.api

import eu.kanade.tachiyomi.compat.AppContext
import uy.kohesive.injekt.Injekt

/** Hanya mendukung Application (dan supertype-nya) untuk saat ini. */
@Suppress("UNCHECKED_CAST")
inline fun <reified T : Any> Injekt.get(): T {
    val ctx = AppContext.app
    if (T::class.java.isAssignableFrom(ctx.javaClass)) return ctx as T
    error("Injekt kompat: tipe ${T::class.java.name} belum didukung")
}
