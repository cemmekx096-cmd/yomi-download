package id.yomi.app.contract

import kotlinx.coroutines.flow.StateFlow

/**
 * Satu-satunya pintu UI ke Player. Dibuat per layar putar lewat YomiServices.createPlayer().
 * Implementasi nyata memakai Media3. Fungsi bertanda [SULIT] boleh no-op dulu.
 *
 * Mode penyamaran: implementasi tidak menyimpan posisi bila AppSettings.incognito aktif.
 */
interface PlayerController {
    val state: StateFlow<PlayerState>
    val stats: StateFlow<PlaybackStats>

    /**
     * UI memberi objek permukaan video (misalnya SurfaceView atau Surface), implementasi nyata
     * mengubahnya ke tipe Android yang dibutuhkan. Dipanggil lagi dengan null saat layar ditutup.
     */
    fun attachSurface(surface: Any?)

    suspend fun load(request: PlaybackRequest)

    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun seekBy(deltaMs: Long)
    fun setSpeed(speed: Float)
    fun next()
    fun previous()

    /** null = Otomatis. */
    fun selectVideo(id: String?)
    /** null = Matikan. */
    fun selectAudio(id: String?)
    /** null = Matikan. */
    fun selectSubtitle(id: String?)

    suspend fun addExternalSubtitle(source: ExternalTrackSource): Result<TrackOption>
    suspend fun addExternalAudio(source: ExternalTrackSource): Result<TrackOption>
    fun removeExternalTrack(id: String)

    fun setSubtitleDelay(ms: Long)
    /** [SULIT] Tidak ada di Media3, boleh no-op. */
    fun setAudioDelay(ms: Long)

    fun setAspect(mode: AspectMode)
    fun setSubtitleStyle(style: SubtitleStyle)
    /** [SULIT] Efek video Media3 (eksperimental). Boleh no-op dulu. */
    fun setVideoFilters(filters: VideoFilters)

    /** null = matikan pengatur waktu tidur. */
    fun setSleepTimer(minutes: Int?)
    fun enterPictureInPicture()

    fun release()
}
