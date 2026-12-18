// app/src/main/java/id/yomi/app/work/UpdateWorker.kt
package id.yomi.app.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.yomi.app.App
import kotlinx.coroutines.CancellationException

/** Pekerja latar belakang: memeriksa episode baru untuk semua anime yang disukai. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as App
        return try {
            val report = app.refresher.checkAll()
            Log.i(TAG, "Selesai: ${report ?: "dilewati, sudah berjalan"}")
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal (percobaan ${runAttemptCount + 1}): $e")
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val TAG = "YomiUpdates"
        const val MAX_RETRIES = 2
    }
}
