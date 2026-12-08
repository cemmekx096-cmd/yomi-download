// app/src/main/java/id/yomi/app/download/service/NotificationChannels.kt
package id.yomi.app.download.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Saluran notifikasi (Android 8 ke atas). Dua saluran terpisah supaya pengguna bisa mengatur
 * sendiri di pengaturan sistem: progres unduhan (senyap) dan pertanyaan yang butuh perhatian.
 * Aman dipanggil berulang.
 */
object NotificationChannels {
    const val PROGRESS = "download_progress"
    const val ATTENTION = "download_attention"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(PROGRESS, "Unduhan berjalan", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progres unduhan yang sedang berjalan"
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(ATTENTION, "Perlu perhatian", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Unduhan yang menunggu pilihanmu atau gagal"
            },
        )
    }
}
