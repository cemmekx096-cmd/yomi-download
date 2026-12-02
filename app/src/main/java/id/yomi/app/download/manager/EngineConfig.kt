// app/src/main/java/id/yomi/app/download/manager/EngineConfig.kt
package id.yomi.app.download.manager

import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.net.SpeedLimits

/** Pengaturan yang memengaruhi mesin unduhan. Dipetakan dari DownloadSettings di kontrak. */
data class EngineSettings(
    val maxConcurrentTasks: Int = 2,
    val connectionsPerFile: Int = 4,
    /** Kilobit per detik; null atau 0 = tanpa batas. */
    val speedLimitKbps: Int? = null,
    /** Batas koneksi bersamaan ke satu host (semua task dihitung). */
    val connectionsPerHost: Int = 8,
)

/**
 * Pengaturan hidup yang dibagi semua task: batas kecepatan global dan batas koneksi per host.
 * Mengubah lewat [apply] langsung berlaku untuk bacaan berikutnya, tanpa menghentikan unduhan.
 * Nilai di luar rentang dipangkas ke rentang yang wajar.
 */
class EngineConfig(
    val limiter: RateLimiter = RateLimiter(0L),
    val hostLimiter: HostLimiter = HostLimiter(8),
    initial: EngineSettings = EngineSettings(),
) {
    @Volatile
    var settings: EngineSettings = clamp(initial)
        private set

    init {
        applyToShared(settings)
    }

    fun apply(new: EngineSettings) {
        settings = clamp(new)
        applyToShared(settings)
    }

    /** Mengembalikan batas koneksi host yang sempat diturunkan karena server membatasi (429). */
    fun restoreHostLimits() = hostLimiter.clearAllLimits()

    private fun applyToShared(s: EngineSettings) {
        limiter.setBytesPerSec(SpeedLimits.kbpsToBytesPerSec(s.speedLimitKbps))
        hostLimiter.setDefaultLimit(s.connectionsPerHost)
    }

    private fun clamp(s: EngineSettings) = EngineSettings(
        maxConcurrentTasks = s.maxConcurrentTasks.coerceIn(1, MAX_TASKS),
        connectionsPerFile = s.connectionsPerFile.coerceIn(1, MAX_CONNECTIONS),
        speedLimitKbps = s.speedLimitKbps?.takeIf { it > 0 },
        connectionsPerHost = s.connectionsPerHost.coerceIn(1, MAX_PER_HOST),
    )

    companion object {
        const val MAX_TASKS = 8
        const val MAX_CONNECTIONS = 16
        const val MAX_PER_HOST = 32
    }
}
