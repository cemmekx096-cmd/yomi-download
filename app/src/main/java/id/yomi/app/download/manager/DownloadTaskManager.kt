// app/src/main/java/id/yomi/app/download/manager/DownloadTaskManager.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.tracks.TrackFailurePolicy
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Otak antrean: memutuskan task mana yang berjalan (lewat TaskScheduler), menjalankannya lewat
 * [TaskExecutor], dan menangani perintah pause, resume, retry, cancel, serta pengurutan.
 *
 * Aturan "unduhan bersama": tiap kali ada yang berubah (selesai, dijeda, gagal, ditambah, urutan
 * berubah, batas diubah) [kick] dipanggil dan slot kosong langsung diisi task berikutnya.
 * Status task selalu lewat [TaskStore.transition], jadi perpindahan yang tidak sah ditolak.
 * Manager tidak tahu cara mengunduh; itu urusan pelaksana.
 */
class DownloadTaskManager(
    private val store: TaskStore,
    private val executor: TaskExecutor,
    private val config: EngineConfig,
    private val files: TaskFiles,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit = {},
) {
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val kickMutex = Mutex()

    private val blocked = MutableStateFlow(false)

    /**
     * True bila jaringan sekarang tidak diizinkan untuk mengunduh (mis. "Hanya Wi-Fi" aktif tetapi
     * sedang memakai data seluler). Selama true tidak ada task yang dimulai.
     */
    val networkBlocked: StateFlow<Boolean> get() = blocked

    /** Menetapkan izin jaringan awal sebelum [start], supaya tidak ada unduhan yang sempat jalan di jaringan terlarang. */
    fun presetNetworkAllowed(allowed: Boolean) {
        blocked.value = !allowed
    }

    /**
     * Jaringan berubah. Ditolak: semua task yang berjalan dihentikan (file sementara dipertahankan, seperti
     * jeda) dan dikembalikan ke antrean; tidak ada yang dimulai. Diizinkan: antrean dilanjutkan.
     */
    suspend fun setNetworkAllowed(allowed: Boolean) {
        blocked.value = !allowed
        if (!allowed) {
            for (task in store.schedulable().filter { it.status == DownloadStatus.RUNNING }) {
                stopJob(task.id)
                if (store.transition(task.id, DownloadStatus.QUEUED)) log("menunggu jaringan: #${task.id}")
            }
        }
        kick()
    }

    /** Memulihkan task yang terputus saat app dimatikan, lalu mengisi slot. Panggil sekali saat app dibuka. */
    suspend fun start() {
        val recovered = store.recoverInterrupted()
        log("start: $recovered task dipulihkan ke antrean")
        kick()
    }

    /** Mengisi slot kosong dengan task QUEUED menurut urutan. Aman dipanggil kapan saja dan berulang. */
    suspend fun kick() {
        kickMutex.withLock {
            if (blocked.value) return
            val tasks = store.schedulable()
            val toStart = TaskScheduler.pickToStart(tasks, config.settings.maxConcurrentTasks)
            for (id in toStart) {
                val existing = jobs[id]
                if (existing != null && !existing.isCompleted) continue
                launchTask(id)
            }
        }
    }

    // ------------------------------------------------------------ perintah

    suspend fun pause(id: Long) {
        stopJob(id)
        // QUEUED atau RUNNING menjadi PAUSED. Bila sudah selesai atau gagal, ditolak dan tidak apa-apa.
        if (store.transition(id, DownloadStatus.PAUSED)) log("pause: #$id")
        kick()
    }

    suspend fun resume(id: Long) = requeue(id, from = DownloadStatus.PAUSED)

    suspend fun retry(id: Long) = requeue(id, from = DownloadStatus.FAILED)

    /**
     * Pilihan pengguna "Lanjut tanpa audio/subtitle" untuk task yang dijeda menunggu keputusan:
     * track yang bermasalah dibuang dari task (peringatan tercatat) lalu task dilanjutkan.
     * False bila task tidak ada, tidak sedang dijeda, atau tidak sedang menunggu keputusan.
     */
    suspend fun continueWithoutTrack(id: Long): Boolean {
        val task = store.get(id) ?: return false
        if (task.status != DownloadStatus.PAUSED) return false
        val kind = task.pendingDecisionKind() ?: return false
        store.dropExtraTrack(id, kind, TrackFailurePolicy.skippedText(kind))
        log("lanjut tanpa $kind: #$id")
        requeue(id, from = DownloadStatus.PAUSED)
        return true
    }

    /** Hentikan, hapus task, file sementara, dan file hasil bila ada. Task yang sudah selesai tidak disentuh. */
    suspend fun cancel(id: Long) {
        val current = store.get(id)
        if (current != null && current.status == DownloadStatus.COMPLETED) return
        stopJob(id)
        val removed = store.delete(id)
        if (removed != null) {
            files.deleteTemp(removed)
            if (removed.finalUri != null) files.deleteFinal(removed)
            log("cancel: #$id dihapus")
        }
        kick()
    }

    suspend fun cancelAllForSeries(seriesId: String) {
        store.idsForSeries(seriesId).forEach { cancel(it) }
    }

    suspend fun pauseAll() {
        store.schedulable()
            .filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RUNNING }
            .forEach { pause(it.id) }
    }

    /** Melanjutkan semua task yang dijeda, kecuali yang menunggu pilihan pengguna soal audio atau subtitle. */
    suspend fun resumeAll() {
        store.schedulable()
            .filter { it.status == DownloadStatus.PAUSED }
            .filter { store.get(it.id)?.pendingDecision == null }
            .forEach { requeue(it.id, DownloadStatus.PAUSED) }
    }

    suspend fun cancelAll() {
        store.schedulable().forEach { cancel(it.id) }
    }

    suspend fun moveUp(id: Long) {
        store.moveUp(id)
        kick()
    }

    suspend fun moveDown(id: Long) {
        store.moveDown(id)
        kick()
    }

    /** Menerapkan pengaturan baru (batas bersamaan, koneksi, kecepatan) tanpa menghentikan yang berjalan. */
    suspend fun applySettings(settings: EngineSettings) {
        config.apply(settings)
        kick()
    }

    /** Menghentikan semua pekerjaan tanpa mengubah status; dipanggil saat layanan dimatikan. */
    fun stop() {
        jobs.values.forEach { it.cancel() }
    }

    // ---------------------------------------------------------------- internal

    /** Membatalkan pekerjaan task (bila ada) dan menunggu sampai benar-benar berhenti. */
    private suspend fun stopJob(id: Long) {
        val job = jobs[id] ?: return
        job.cancelAndJoin()
        jobs.remove(id, job)
    }

    private suspend fun requeue(id: Long, from: DownloadStatus) {
        val current = store.get(id) ?: return
        if (current.status != from) return // mis. resume pada task yang sedang berjalan
        if (store.transition(id, DownloadStatus.QUEUED)) {
            log("requeue: #$id dari $from")
            kick()
        }
    }

    /** Dipanggil di dalam kick (dengan kunci). Job didaftarkan lebih dulu agar pause tidak terlewat. */
    private suspend fun launchTask(id: Long) {
        val job = scope.launch(start = CoroutineStart.LAZY) { runTask(id) }
        jobs[id] = job
        if (!store.transition(id, DownloadStatus.RUNNING)) {
            jobs.remove(id, job)
            job.cancel()
            return
        }
        config.restoreHostLimits()
        log("mulai: #$id")
        job.start()
    }

    private suspend fun runTask(id: Long) {
        val self = coroutineContext[Job]
        try {
            executor.run(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("task #$id berhenti karena kesalahan tak terduga: $e")
            store.transition(id, DownloadStatus.FAILED, "Kesalahan tak terduga: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            if (self != null) jobs.remove(id, self)
            scope.launch { kick() }
        }
    }
}
