// app/src/main/java/id/yomi/app/player/MediaErrorMapper.kt
package id.yomi.app.player

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import id.yomi.app.contract.PlayerError

/**
 * Menerjemahkan [PlaybackException] Media3 ke golongan di [PlayerFailures]. Ini lapisan Android
 * (tidak ada tesnya); pesan dan aturan coba-lagi ada di PlayerFailures yang sudah teruji.
 */
object MediaErrorMapper {

    fun map(e: PlaybackException, isLocal: Boolean): PlayerError {
        val http = findHttpStatus(e)
        val kind = when {
            http != null -> PlayerFailures.kindOfHttp(http) ?: FailureKind.UNKNOWN
            else -> when (e.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> FailureKind.NO_NETWORK
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> FailureKind.TIMEOUT
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> FailureKind.FILE_MISSING
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                -> FailureKind.UNSUPPORTED_FORMAT
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                -> FailureKind.DECODER
                else -> FailureKind.UNKNOWN
            }
        }
        return PlayerFailures.describe(kind, http, isLocal)
    }

    /** Status HTTP dari rantai penyebab, bila kegagalan berasal dari respons server. */
    private fun findHttpStatus(e: Throwable): Int? {
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 8) {
            if (cur is HttpDataSource.InvalidResponseCodeException) return cur.responseCode
            cur = cur.cause
            depth++
        }
        return null
    }
}
