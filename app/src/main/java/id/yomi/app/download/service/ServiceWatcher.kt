// app/src/main/java/id/yomi/app/download/service/ServiceWatcher.kt
package id.yomi.app.download.service

import android.content.Context
import android.os.SystemClock
import id.yomi.app.download.db.entity.DownloadTaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * Menyalakan [DownloadService] setiap kali ada unduhan yang butuh jalan (antre, berjalan, atau
 * menggabungkan), apa pun penyebabnya: tugas baru, Lanjut, Coba lagi, atau pemulihan saat app
 * dibuka. Hidup di proses app, bukan di layanan. Keputusan mencoba ada di [ServiceStartRule].
 */
class ServiceWatcher(
    context: Context,
    private val tasks: Flow<List<DownloadTaskEntity>>,
    private val scope: CoroutineScope,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val log: (String) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private var lastAttemptMs: Long? = null

    fun start() {
        scope.launch {
            // Pemeriksaan berkala juga menangkap kasus layanan baru saja berhenti saat tugas baru masuk.
            combine(tasks, ticker()) { list, _ -> list.any { ServiceDecider.isBusy(it.status) } }
                .collect { busy -> evaluate(busy) }
        }
    }

    private fun evaluate(busy: Boolean) {
        if (!busy) {
            lastAttemptMs = null
            return
        }
        val now = clock()
        if (!ServiceStartRule.shouldAttempt(busy, DownloadService.running.get(), now, lastAttemptMs)) return
        lastAttemptMs = now
        val ok = DownloadService.start(appContext)
        log("menyalakan layanan: ${if (ok) "diminta" else "ditolak"}")
    }

    private fun ticker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(TICK_MS)
        }
    }

    private companion object {
        const val TICK_MS = 2_000L
    }
}
