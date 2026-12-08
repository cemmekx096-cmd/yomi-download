// app/src/main/java/id/yomi/app/download/service/AttentionNotifier.kt
package id.yomi.app.download.service

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.yomi.app.download.db.entity.DownloadTaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Menampilkan notifikasi biasa untuk tugas yang butuh keputusan pengguna (audio atau subtitle
 * bermasalah, atau gagal), lengkap dengan tombolnya. Hidup di proses app, tidak bergantung pada
 * layanan: tugas yang dijeda menunggu pilihan tidak menahan layanan. Keputusan apa yang ditampilkan
 * ada di [AttentionNotices] dan [NoticeTracker]; di sini hanya merakit dan mengirim.
 */
class AttentionNotifier(
    context: Context,
    private val tasks: Flow<List<DownloadTaskEntity>>,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)
    private val tracker = NoticeTracker()

    fun start() {
        scope.launch {
            NotificationChannels.ensure(appContext)
            tasks
                .map { list -> AttentionNotices.build(ServiceTaskInfos.fromAll(list) { null }) }
                .distinctUntilChanged()
                .collect { notices -> handle(notices) }
        }
    }

    private fun handle(notices: List<AttentionNotice>) {
        // Notifikasi dimatikan: jangan catat sebagai terkirim, supaya terkirim saat nanti diizinkan.
        if (!manager.areNotificationsEnabled()) return
        val diff = tracker.diff(notices)
        diff.toCancel.forEach { manager.cancel(AttentionNotices.notificationId(it)) }
        diff.toPost.forEach { post(it) }
        if (!diff.isEmpty) log("notifikasi perhatian: kirim ${diff.toPost.size}, hapus ${diff.toCancel.size}")
    }

    @SuppressLint("MissingPermission") // sudah dicek lewat areNotificationsEnabled()
    private fun post(notice: AttentionNotice) {
        val builder = NotificationCompat.Builder(appContext, NotificationChannels.ATTENTION)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notice.text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(NoticeIntents.openApp(appContext))
        notice.actions.forEach { action ->
            builder.addAction(0, action.label, NoticeIntents.command(appContext, NoticeCommands.from(action.type, notice.taskId)))
        }
        manager.notify(AttentionNotices.notificationId(notice.taskId), builder.build())
    }
}
