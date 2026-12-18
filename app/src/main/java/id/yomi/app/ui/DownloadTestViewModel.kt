// app/src/main/java/id/yomi/app/ui/DownloadTestViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.download.manager.EngineConfig
import id.yomi.app.download.manager.EngineSettings
import id.yomi.app.download.manager.TestInputBuilder
import id.yomi.app.download.manager.TestInputResult
import id.yomi.app.download.manager.TestMode
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.progress.DownloadFormat
import id.yomi.app.download.progress.SpeedLimitParse
import id.yomi.app.download.progress.TestRow
import id.yomi.app.download.progress.TestRows
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Penghubung layar uji unduhan ke mesin. Semua logika (membaca isian, menyusun baris) ada di
 * TestInputBuilder, TestRows, dan DownloadFormat yang sudah teruji; kelas ini hanya menyimpan isian
 * layar dan meneruskan perintah. Pengaturan uji hanya berlaku selama app hidup (belum disimpan).
 */
class DownloadTestViewModel(app: Application) : AndroidViewModel(app) {

    private val engine = getApplication<App>().engine

    // ------------------------------------------------------------ isian
    var urlText by mutableStateOf("")
    var headersText by mutableStateOf("")
    var mode by mutableStateOf(TestMode.AUTO)

    /** Pesan galat singkat di bawah isian, null bila tidak ada. */
    var message by mutableStateOf<String?>(null)
        private set

    // ------------------------------------------------------------ pengaturan uji
    var maxTasks by mutableIntStateOf(engine.config.settings.maxConcurrentTasks)
        private set
    var connections by mutableIntStateOf(engine.config.settings.connectionsPerFile)
        private set
    var limitText by mutableStateOf("")
    var limitMbps by mutableStateOf(false)
    var appliedLimitKbps by mutableStateOf<Int?>(engine.config.settings.speedLimitKbps)
        private set

    /** Daftar unduhan: yang belum selesai dulu, lalu yang selesai. Diperbarui dua kali per detik. */
    val rows: StateFlow<List<TestRow>> = combine(
        engine.repository.observeQueue(),
        engine.repository.observeCompleted(),
        ticker(),
    ) { queue, completed, _ ->
        (queue + completed).mapNotNull { TestRows.build(it, engine.live.snapshot(it.id)) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun ticker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(TICK_MS)
        }
    }

    // ------------------------------------------------------------ aksi
    fun addDownload() {
        when (val result = TestInputBuilder.build(urlText, headersText, mode, System.currentTimeMillis())) {
            is TestInputResult.Invalid -> message = result.message
            is TestInputResult.Ok -> {
                message = null
                viewModelScope.launch {
                    try {
                        result.tasks.forEach { engine.add(it) }
                        urlText = ""
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Gagal menambah unduhan", e)
                        message = "Gagal menambah unduhan: ${e.message ?: e.javaClass.simpleName}"
                    }
                }
            }
        }
    }

    fun pause(id: Long) = launchCommand { engine.manager.pause(id) }
    fun resume(id: Long) = launchCommand { engine.manager.resume(id) }
    fun retry(id: Long) = launchCommand { engine.manager.retry(id) }
    fun cancel(id: Long) = launchCommand { engine.manager.cancel(id) }

    /** Pilihan "Lanjut tanpa audio/subtitle" untuk tugas yang dijeda menunggu keputusan. */
    fun continueWithout(id: Long) = launchCommand { engine.manager.continueWithoutTrack(id) }

    /** Menghapus baris yang sudah selesai dari daftar. File hasil di penyimpanan tidak dihapus. */
    fun clearFinished() {
        val ids = rows.value.filter { it.status == DownloadStatus.COMPLETED }.map { it.id }
        launchCommand { engine.repository.removeCompleted(ids) }
    }

    fun changeMaxTasks(delta: Int) {
        maxTasks = (maxTasks + delta).coerceIn(1, EngineConfig.MAX_TASKS)
        applyToEngine()
    }

    fun changeConnections(delta: Int) {
        connections = (connections + delta).coerceIn(1, EngineConfig.MAX_CONNECTIONS)
        applyToEngine()
    }

    fun applyLimit() {
        when (val parsed = DownloadFormat.parseSpeedLimit(limitText, limitMbps)) {
            is SpeedLimitParse.Invalid -> message = parsed.message
            is SpeedLimitParse.Ok -> {
                message = null
                appliedLimitKbps = parsed.kbps
                applyToEngine()
            }
        }
    }

    private fun applyToEngine() {
        val settings = EngineSettings(
            maxConcurrentTasks = maxTasks,
            connectionsPerFile = connections,
            speedLimitKbps = appliedLimitKbps,
            connectionsPerHost = engine.config.settings.connectionsPerHost,
        )
        launchCommand {
            engine.manager.applySettings(settings)
            // Simpan juga ke pengaturan app supaya bertahan setelah app ditutup.
            getApplication<App>().settings.update {
                it.copy(
                    downloads = it.downloads.copy(
                        maxConcurrentTasks = settings.maxConcurrentTasks,
                        connectionsPerFile = settings.connectionsPerFile,
                        speedLimitKbps = settings.speedLimitKbps,
                    ),
                )
            }
        }
    }

    /** Menjalankan perintah di viewModelScope; galat dicatat dan ditampilkan, tidak menutup app. */
    private fun launchCommand(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Perintah gagal", e)
                message = "Perintah gagal: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    private companion object {
        const val TAG = "DownloadTestVM"
        const val TICK_MS = 500L
    }
}
