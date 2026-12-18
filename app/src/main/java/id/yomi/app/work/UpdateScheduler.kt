// app/src/main/java/id/yomi/app/work/UpdateScheduler.kt
package id.yomi.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Menjadwalkan cek episode baru berkala di latar belakang (minimal 15 menit menurut WorkManager). */
object UpdateScheduler {
    const val WORK_NAME = "yomi-cek-episode-baru"
    const val INTERVAL_HOURS = 6L

    /** Aman dipanggil tiap app dibuka: jadwal yang sudah ada dipertahankan (KEEP). */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
