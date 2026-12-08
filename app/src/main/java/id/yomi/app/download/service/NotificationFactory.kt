// app/src/main/java/id/yomi/app/download/service/NotificationFactory.kt
package id.yomi.app.download.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import id.yomi.app.MainActivity

/**
 * Membuat objek Notification dari isi yang sudah disusun logika murni ([ProgressNotice]).
 * Tidak ada keputusan di sini; hanya merakit tampilan Android. Tombol aksi menyusul di batch berikutnya.
 */
class NotificationFactory(private val context: Context) {

    fun progress(notice: ProgressNotice): Notification {
        val builder = NotificationCompat.Builder(context, NotificationChannels.PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent())
        // Bar hanya saat ada unduhan; saat menunggu waktu henti, bar kosong tidak berguna.
        if (notice.canPauseAll) {
            builder.setProgress(100, notice.percent, notice.indeterminate)
        }
        return builder.build()
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
