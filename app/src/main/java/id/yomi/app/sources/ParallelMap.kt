// app/src/main/java/id/yomi/app/sources/ParallelMap.kt
package id.yomi.app.sources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking

/**
 * Peta paralel untuk sumber (mis. mengambil banyak mirror sekaligus). Urutan hasil sama dengan urutan masukan.
 * Fungsi *Blocking dipanggil dari kode non-suspend milik extension; jangan dipanggil dari thread utama.
 */
object ParallelMap {

    suspend fun <A, B> map(items: Iterable<A>, transform: suspend (A) -> B): List<B> =
        coroutineScope { items.map { async(Dispatchers.Default) { transform(it) } }.awaitAll() }

    suspend fun <A, B : Any> mapNotNull(items: Iterable<A>, transform: suspend (A) -> B?): List<B> =
        map(items, transform).filterNotNull()

    /** Galat pada satu elemen tidak menggagalkan yang lain: elemen itu dilewati. Pembatalan tetap dilempar. */
    suspend fun <A, B> catchingFlatMap(items: Iterable<A>, transform: suspend (A) -> Iterable<B>): List<B> =
        map(items) {
            try {
                transform(it).toList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList<B>()
            }
        }.flatten()

    fun <A, B> mapBlocking(items: Iterable<A>, transform: suspend (A) -> B): List<B> =
        runBlocking { map(items, transform) }

    fun <A, B : Any> mapNotNullBlocking(items: Iterable<A>, transform: suspend (A) -> B?): List<B> =
        runBlocking { mapNotNull(items, transform) }

    fun <A, B> catchingFlatMapBlocking(items: Iterable<A>, transform: suspend (A) -> Iterable<B>): List<B> =
        runBlocking { catchingFlatMap(items, transform) }
}
