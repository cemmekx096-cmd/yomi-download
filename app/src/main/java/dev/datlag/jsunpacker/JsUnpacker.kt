package dev.datlag.jsunpacker

import id.yomi.app.sources.extract.PackedJs

/**
 * Nama dan bentuk mengikuti pustaka JsUnpacker yang dipakai extension Aniyomi, tetapi isinya ditulis sendiri
 * (lihat [PackedJs]) agar tidak butuh dependensi luar.
 */
class JsUnpacker(private val packedJS: String?) {

    fun detect(): Boolean = packedJS != null && PackedJs.detect(packedJS)

    fun unpack(): String? = packedJS?.let(PackedJs::unpack)

    companion object {
        fun unpackAndCombine(script: String?): String? = script?.let(PackedJs::unpackAll)
    }
}
