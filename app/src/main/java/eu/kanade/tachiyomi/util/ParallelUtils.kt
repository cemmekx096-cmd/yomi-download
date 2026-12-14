package eu.kanade.tachiyomi.util

import id.yomi.app.sources.ParallelMap

/** Nama sama dengan helper Aniyomi; isinya di [ParallelMap] supaya bisa dites. */
fun <A, B> Iterable<A>.parallelMapBlocking(transform: suspend (A) -> B): List<B> =
    ParallelMap.mapBlocking(this, transform)

fun <A, B : Any> Iterable<A>.parallelMapNotNullBlocking(transform: suspend (A) -> B?): List<B> =
    ParallelMap.mapNotNullBlocking(this, transform)

fun <A, B> Iterable<A>.parallelCatchingFlatMapBlocking(transform: suspend (A) -> Iterable<B>): List<B> =
    ParallelMap.catchingFlatMapBlocking(this, transform)

suspend fun <A, B> Iterable<A>.parallelMap(transform: suspend (A) -> B): List<B> =
    ParallelMap.map(this, transform)

suspend fun <A, B : Any> Iterable<A>.parallelMapNotNull(transform: suspend (A) -> B?): List<B> =
    ParallelMap.mapNotNull(this, transform)
    