// app/src/main/java/id/yomi/app/download/service/DownloadService.kt
package id.yomi.app.download.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import id.yomi.app.App
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/**
 * Layanan foreground yang menjaga proses app tetap hidup selama ada unduhan, sehingga unduhan
 * lanjut saat app ditutup atau layar mati. Layanan TIDAK menjalankan unduhan; mesinnya ada di
 * [id.yomi.app.download.DownloadEngine] milik app. Layanan hanya mengamati daftar tugas,
 * menampilkan notifikasi progres, dan berhenti sendiri saat tidak ada pekerjaan (aturannya di
 * [ServiceDecider], notifikasinya di [ProgressNotices]).
 *
 * Dinyalakan oleh [ServiceWatcher]. START_NOT_STICKY: bila sistem mematikan proses, unduhan
 * dilanjutkan saat app dibuka lagi (task RUNNING dikembalikan ke antrean oleh manager).
 *
 * Belum terbukti sebelum build dan dicoba di HP: kode ini memakai API Android yang tidak bisa
 * dikompilasi di lingkungan pengetesan lokal.
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val decider = ServiceDecider()
    private lateinit var factory: NotificationFactory
    private var job: Job? = null

    @Volatile private var lastStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensure(this)
        factory = NotificationFactory(this)
        running.set(true)
        Log.i(TAG, "layanan dibuat")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        decider.reset()
        // Wajib segera memanggil startForeground setelah startForegroundService.
        if (!showForeground(INITIAL_NOTICE)) {
            Log.e(TAG, "gagal masuk foreground, layanan dihentikan")
            running.set(false)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (job?.isActive != true) {
            job = scope.launch { observe() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        running.set(false)
        Log.i(TAG, "layanan dihentikan")
        super.onDestroy()
    }

    /** Mengamati tugas; memperbarui notifikasi; berhenti (flow selesai) saat [ServiceDecider] bilang cukup. */
    private suspend fun observe() {
        val engine = (application as App).engine
        var last: ProgressNotice? = null
        combine(engine.repository.observeQueue(), ticker()) { tasks, _ -> tasks }
            .map { tasks -> ServiceTaskInfos.fromAll(tasks) { engine.live.snapshot(it) } }
            .flowOn(Dispatchers.Default)
            .takeWhile { infos ->
                val keep = decider.shouldRun(infos, SystemClock.elapsedRealtime())
                if (keep) {
                    val notice = ProgressNotices.build(infos)
                    if (notice != last) {
                        showForeground(notice)
                        last = notice
                    }
                }
                keep
            }
            .collect()
        finish()
    }

    private fun finish() {
        Log.i(TAG, "tidak ada pekerjaan, layanan berhenti")
        running.set(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Memakai id terakhir: bila ada permintaan mulai yang lebih baru, penghentian ini diabaikan sistem.
        stopSelf(lastStartId)
    }

    /** Mengirim notifikasi layanan (sekaligus memperbarui bila sudah foreground). False bila ditolak sistem. */
    private fun showForeground(notice: ProgressNotice): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, AttentionNotices.PROGRESS_NOTIFICATION_ID, factory.progress(notice), type)
        true
    } catch (e: Exception) {
        Log.e(TAG, "startForeground ditolak: $e")
        false
    }

    private fun ticker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(TICK_MS)
        }
    }

    companion object {
        private const val TAG = "YomiService"
        private const val TICK_MS = 1_000L

        private val INITIAL_NOTICE = ProgressNotice(
            title = ProgressNotices.APP_TITLE,
            text = "Menyiapkan unduhan",
            percent = 0,
            indeterminate = true,
            canPauseAll = true,
            canResumeAll = false,
        )

        /** True selama layanan hidup. Dibaca [ServiceWatcher] agar tidak menyalakan berulang. */
        val running = AtomicBoolean(false)

        /** Meminta sistem menyalakan layanan. False bila ditolak (mis. app di latar belakang). */
        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
            true
        } catch (e: Exception) {
            Log.w(TAG, "tidak bisa menyalakan layanan: $e")
            false
        }
    }
}
