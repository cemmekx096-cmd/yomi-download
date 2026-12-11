// app/src/main/java/id/yomi/app/download/mux/FfmpegMuxer.kt
package id.yomi.app.download.mux

import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * [Muxer] berbasis FFmpegKitNext. Argumen dari [FfmpegArgs]; semua file lokal (build ffmpeg tanpa TLS).
 *
 * Perilaku:
 *  - Sukses (return code 0 dan file hasil ada, tidak kosong): [MuxResult.Done].
 *  - Gagal: file hasil dihapus, pesan berisi ekor log ffmpeg.
 *  - Koroutine dibatalkan: ffmpeg dibatalkan dan file hasil dihapus. Catatan: FFmpegKit.cancel() membatalkan
 *    SEMUA sesi ffmpeg; sekarang hanya mux ini yang memakainya, jadi aman.
 *  - Library native tidak ada (AAR tidak ikut build): dilaporkan sebagai gagal, bukan crash.
 *
 * Nama API (getReturnCode, getOutput, executeWithArgumentsAsync, cancel) mengikuti README yomi-ffmpeg
 * bagian 6.3, yang terverifikasi dari compile APK uji. Kelas ini sendiri belum pernah dikompilasi.
 */
class FfmpegMuxer : Muxer {

    override suspend fun mux(request: MuxRequest): MuxResult {
        val out = request.output
        out.parentFile?.mkdirs()
        if (out.exists()) out.delete()
        val args = FfmpegArgs.build(request)
        Log.i(TAG, "mux mulai: ${args.joinToString(" ")}")

        return try {
            val result = suspendCancellableCoroutine<MuxResult> { cont ->
                try {
                    FFmpegKit.executeWithArgumentsAsync(
                        args.toTypedArray(),
                        { session ->
                            val rc = session.getReturnCode()
                            val ok = rc != null && ReturnCode.isSuccess(rc)
                            val cancelled = rc != null && ReturnCode.isCancel(rc)
                            val tail = tailOf(session.getOutput())
                            Log.i(TAG, "mux selesai: rc=$rc sukses=$ok batal=$cancelled")
                            val outcome = when {
                                ok && out.isFile && out.length() > 0 -> MuxResult.Done
                                cancelled -> MuxResult.Failed("Penggabungan dibatalkan")
                                ok -> MuxResult.Failed("ffmpeg selesai tetapi file hasil kosong")
                                else -> MuxResult.Failed("ffmpeg gagal (kode $rc). $tail")
                            }
                            if (cont.isActive) cont.resume(outcome)
                        },
                        { },
                        { },
                    )
                } catch (t: Throwable) {
                    Log.e(TAG, "gagal memulai ffmpeg", t)
                    if (cont.isActive) cont.resume(MuxResult.Failed("Tidak bisa memulai ffmpeg: ${t.message}"))
                }
                cont.invokeOnCancellation {
                    try {
                        FFmpegKit.cancel()
                    } catch (t: Throwable) {
                        Log.w(TAG, "cancel gagal: $t")
                    }
                }
            }
            if (result !is MuxResult.Done) out.delete()
            result
        } catch (e: CancellationException) {
            out.delete()
            throw e
        } catch (t: Throwable) {
            out.delete()
            MuxResult.Failed("Galat saat menggabung: ${t.message}")
        }
    }

    private fun tailOf(output: String?): String {
        val lines = output.orEmpty().lines().filter { it.isNotBlank() }
        return lines.takeLast(TAIL_LINES).joinToString(" | ")
    }

    private companion object {
        const val TAG = "YomiMux"
        const val TAIL_LINES = 4
    }
}
