// app/src/main/java/id/yomi/app/player/YomiPlayer.kt
package id.yomi.app.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import id.yomi.app.contract.PlayerError
import id.yomi.app.contract.PlayerPhase
import id.yomi.app.contract.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pembungkus ExoPlayer: memutar satu [PlayerSource] dan menerbitkan [PlayerState] untuk UI.
 * Semua keputusan (fase, pesan galat, posisi mulai) diserahkan ke objek murni di paket ini.
 * Harus dipakai dari thread utama. Ini belum seluruh kontrak PlayerController (P1-b: baru dasar).
 */
@UnstableApi
class YomiPlayer(context: Context, private val store: WatchStore? = null) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null
    private var source: PlayerSource? = null
    private var error: PlayerError? = null
    private var progressKey: String? = null
    private val throttle = SaveThrottle()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    /** Dipakai PlayerView di layar. */
    val exo: ExoPlayer = ExoPlayer.Builder(appContext).build().also { it.addListener(Listener()) }

    /**
     * Mulai memutar. [startPositionMs] menang bila ada; bila null dan [progressKey] punya catatan,
     * lanjut dari catatan; selain itu dari awal. Mengembalikan posisi mulai yang dipakai (ms).
     */
    fun load(src: PlayerSource, title: String, startPositionMs: Long? = null, progressKey: String? = null): Long {
        saveNow()
        this.progressKey = progressKey
        throttle.reset()
        source = src
        error = null
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(src.headers)
        val factory = DefaultMediaSourceFactory(DefaultDataSource.Factory(appContext, http))
        val item = MediaItem.Builder()
            .setUri(Uri.parse(src.uri))
            .apply { src.mimeTypeHint?.let { setMimeType(it) } }
            .setSubtitleConfigurations(
                src.subtitles.mapIndexed { i, s ->
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.uri))
                        .setMimeType(s.mimeType)
                        .setLanguage(s.language)
                        .setLabel(s.label)
                        .setSelectionFlags(if (i == 0) C.SELECTION_FLAG_DEFAULT else 0)
                        .build()
                },
            )
            .build()
        setSubtitlesEnabled(true)
        exo.setMediaSource(factory.createMediaSource(item))
        exo.prepare()
        val saved = if (startPositionMs == null && progressKey != null) store?.get(progressKey) else null
        val start = startPositionMs?.let { ResumePosition.start(it, null, 0L) } ?: WatchRules.startFrom(saved)
        if (start > 0L) exo.seekTo(start)
        exo.playWhenReady = true
        Log.i(TAG, "load ${src.kind} lokal=${src.isLocal} subtitle=${src.subtitles.size} uri=${src.uri} mulai=$start")
        _state.value = PlayerState(title = title, isLocalFile = src.isLocal, phase = PlayerPhase.LOADING)
        startTicker()
        return start
    }

    /** Pindah ke posisi tertentu (ms). */
    fun seekTo(positionMs: Long) {
        exo.seekTo(positionMs.coerceAtLeast(0L))
    }

    /** Menyalakan atau mematikan teks subtitle (semua jenis teks sekaligus). */
    fun setSubtitlesEnabled(enabled: Boolean) {
        exo.trackSelectionParameters = exo.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
    }

    fun play() { exo.play() }
    fun pause() { exo.pause() }
    fun seekBy(deltaMs: Long) {
        val dur = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        exo.seekTo((exo.currentPosition + deltaMs).coerceIn(0L, dur))
    }

    /** Coba lagi sumber terakhir dari posisi sekarang (untuk galat yang boleh dicoba lagi). */
    fun retry() {
        val s = source ?: return
        val pos = exo.currentPosition.coerceAtLeast(0L)
        load(s, _state.value.title, pos, progressKey)
    }

    fun release() {
        saveNow()
        ticker?.cancel()
        scope.cancel()
        exo.release()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                publish()
                delay(TICK_MS)
            }
        }
    }

    /** Menyimpan catatan tontonan sekarang (jeda, selesai, ganti video, tutup). */
    private fun saveNow(ended: Boolean = false) {
        val key = progressKey ?: return
        val st = store ?: return
        if (source == null || error != null) return
        val dur = exo.duration.takeIf { it > 0 } ?: 0L
        val p = WatchRules.toStore(exo.currentPosition.coerceAtLeast(0L), dur, System.currentTimeMillis(), ended)
        if (p == null) st.remove(key) else st.put(key, p)
        throttle.reset()
    }

    private fun saveIfDue() {
        if (progressKey == null || store == null || error != null) return
        if (throttle.shouldSave(exo.currentPosition, exo.isPlaying, System.currentTimeMillis())) saveNow()
    }

    private fun publish() {
        val s = source ?: return
        saveIfDue()
        val st = exo.playbackState
        val dur = exo.duration.takeIf { it > 0 } ?: 0L
        val err = error
        val phase = PlayerPhaseMapper.phase(st, hasError = err != null, hasSource = true)
        _state.value = _state.value.copy(
            phase = phase,
            isPlaying = exo.isPlaying,
            isBuffering = PlayerPhaseMapper.isBuffering(st, err != null),
            positionMs = exo.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            bufferedMs = exo.bufferedPosition.coerceAtLeast(0L),
            isLocalFile = s.isLocal,
            error = err,
        )
    }

    private inner class Listener : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) saveNow(ended = true)
            publish()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying && exo.playbackState != Player.STATE_ENDED) saveNow()
            publish()
        }
        override fun onPlayerError(e: PlaybackException) {
            Log.w(TAG, "galat pemutaran: ${e.errorCodeName}", e)
            error = MediaErrorMapper.map(e, source?.isLocal == true)
            publish()
        }
    }

    private companion object {
        const val TAG = "YomiPlayer"
        const val TICK_MS = 500L
    }
}
