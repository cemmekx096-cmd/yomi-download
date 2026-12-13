// app/src/main/java/id/yomi/app/sources/SourceHealth.kt
package id.yomi.app.sources

import kotlinx.coroutines.CancellationException

enum class HealthStatus { UNKNOWN, HEALTHY, DEGRADED, BROKEN }

data class SourceHealth(
    val successes: Int = 0,
    val failures: Int = 0,
    val consecutiveFailures: Int = 0,
    val lastError: String? = null,
    val lastErrorAtMillis: Long = 0,
    val lastOkAtMillis: Long = 0,
) {
    /** UNKNOWN belum pernah dipakai; 1-2 gagal beruntun DEGRADED; 3 atau lebih BROKEN. */
    val status: HealthStatus
        get() = when {
            successes == 0 && failures == 0 -> HealthStatus.UNKNOWN
            consecutiveFailures >= BROKEN_AFTER -> HealthStatus.BROKEN
            consecutiveFailures >= 1 -> HealthStatus.DEGRADED
            else -> HealthStatus.HEALTHY
        }

    companion object {
        const val BROKEN_AFTER = 3
    }
}

/** Catatan kesehatan tiap sumber selama app hidup. Aman dipakai dari banyak thread. */
class SourceHealthTracker(private val clock: () -> Long = System::currentTimeMillis) {
    private val map = HashMap<String, SourceHealth>()

    @Synchronized
    fun recordSuccess(key: String) {
        val h = map[key] ?: SourceHealth()
        map[key] = h.copy(successes = h.successes + 1, consecutiveFailures = 0, lastOkAtMillis = clock())
    }

    @Synchronized
    fun recordFailure(key: String, message: String) {
        val h = map[key] ?: SourceHealth()
        map[key] = h.copy(
            failures = h.failures + 1,
            consecutiveFailures = h.consecutiveFailures + 1,
            lastError = message,
            lastErrorAtMillis = clock(),
        )
    }

    @Synchronized
    fun get(key: String): SourceHealth = map[key] ?: SourceHealth()

    @Synchronized
    fun reset(key: String) {
        map.remove(key)
    }
}

/**
 * Menjalankan kode sumber tanpa membiarkan galatnya menjatuhkan app: semua galat (termasuk pustaka hilang,
 * [LinkageError]) menjadi Result gagal dan dicatat ke [SourceHealthTracker]. Pembatalan koroutine dan
 * kehabisan memori tetap dilempar.
 */
object SourceGuard {
    suspend fun <T> run(key: String, tracker: SourceHealthTracker, block: suspend () -> T): Result<T> =
        try {
            val value = block()
            tracker.recordSuccess(key)
            Result.success(value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: VirtualMachineError) {
            throw e
        } catch (t: Throwable) {
            val message = describe(t)
            tracker.recordFailure(key, message)
            Result.failure(RuntimeException(message, t))
        }

    fun describe(t: Throwable): String {
        val base = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
        return if (t is LinkageError) "Pustaka sumber tidak lengkap: $base" else base
    }
}
