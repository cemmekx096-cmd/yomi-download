// app/src/main/java/id/yomi/app/player/PlayerPhaseMapper.kt
package id.yomi.app.player

import id.yomi.app.contract.PlayerPhase

/**
 * Menerjemahkan keadaan pemutaran Media3 menjadi [PlayerPhase] yang dibaca UI. Murni dan teruji;
 * nilai Int dikirim dari lapisan Android (Player.STATE_*), supaya logika ini tidak butuh Media3.
 */
object PlayerPhaseMapper {

    // Nilai yang sama dengan Player.STATE_IDLE, STATE_BUFFERING, STATE_READY, STATE_ENDED di Media3.
    const val STATE_IDLE = 1
    const val STATE_BUFFERING = 2
    const val STATE_READY = 3
    const val STATE_ENDED = 4

    /**
     * @param playbackState salah satu STATE_* di atas.
     * @param hasError true bila player melaporkan kesalahan; menang atas keadaan lain.
     * @param hasSource true bila sudah ada sumber yang dimuat (IDLE tanpa sumber = belum mulai).
     */
    fun phase(playbackState: Int, hasError: Boolean, hasSource: Boolean): PlayerPhase = when {
        hasError -> PlayerPhase.ERROR
        playbackState == STATE_BUFFERING -> PlayerPhase.LOADING
        playbackState == STATE_READY -> PlayerPhase.READY
        playbackState == STATE_ENDED -> PlayerPhase.ENDED
        // IDLE setelah sumber dimuat tetap dianggap memuat (Media3 melapor IDLE sebelum prepare selesai).
        hasSource -> PlayerPhase.LOADING
        else -> PlayerPhase.IDLE
    }

    /** Lingkaran memuat: hanya saat benar-benar menunggu data. */
    fun isBuffering(playbackState: Int, hasError: Boolean): Boolean = !hasError && playbackState == STATE_BUFFERING
}
