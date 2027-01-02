// app/src/main/java/id/yomi/app/work/UpdateScheduler.kt
package id.yomi.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import id.yomi.app.settings.UpdateSchedulePlan
import java.util.concurrent.TimeUnit

/** Jenis jaringan yang disyaratkan jadwal: Wi-Fi (tak berkuota) bila "Hanya Wi-Fi" aktif, selain itu koneksi apa pun. */
private fun UpdateSchedulePlan.Every.requiredNetwork(): NetworkType =
    if (unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

/** Menjadwalkan cek episode baru berkala di latar belakang sesuai pengaturan pengguna. */
object UpdateScheduler {
    const val WORK_NAME = "yomi-cek-episode-baru"

    /**
     * Menerapkan [plan]: mati = batalkan jadwal; tiap N jam = buat atau perbarui jadwal tunggal.
     * Aman dipanggil berulang (tiap app dibuka dan tiap pengaturan berubah).
     */
    fun apply(context: Context, plan: UpdateSchedulePlan) {
        val wm = WorkManager.getInstance(context)
        when (plan) {
            UpdateSchedulePlan.Disabled -> wm.cancelUniqueWork(WORK_NAME)
            is UpdateSchedulePlan.Every -> {
                val request = PeriodicWorkRequestBuilder<UpdateWorker>(plan.hours.toLong(), TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(plan.requiredNetwork()).build())
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
            }
        }
    }
}
