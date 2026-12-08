// app/src/main/java/id/yomi/app/download/service/NotificationFactory.kt
package id.yomi.app.download.service

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat

/**
 * Membuat objek Notification dari isi yang sudah disusun logika murni ([ProgressNotice]).
 * Tidak ada keputusan di sini; hanya merakit tampilan Android. Tombolnya (Jeda semua, Lanjut semua)
 * menjalankan [NoticeCommand] lewat [NoticeActionReceiver].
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
            .setContentIntent(NoticeIntents.openApp(context))
        // Bar hanya saat ada unduhan; saat menunggu waktu henti, bar kosong tidak berguna.
        if (notice.canPauseAll) {
            builder.setProgress(100, notice.percent, notice.indeterminate)
            builder.addAction(0, "Jeda semua", NoticeIntents.command(context, NoticeCommand.PauseAll))
        }
        if (notice.canResumeAll) {
            builder.addAction(0, "Lanjut semua", NoticeIntents.command(context, NoticeCommand.ResumeAll))
        }
        return builder.build()
    }
}
