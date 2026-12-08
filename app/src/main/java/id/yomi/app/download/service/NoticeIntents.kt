// app/src/main/java/id/yomi/app/download/service/NoticeIntents.kt
package id.yomi.app.download.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import id.yomi.app.MainActivity

/** Pembuat PendingIntent untuk notifikasi: membuka app, dan menjalankan [NoticeCommand]. */
object NoticeIntents {

    private const val EXTRA_TASK_ID = "id.yomi.app.extra.TASK_ID"

    fun openApp(context: Context): PendingIntent {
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

    /** PendingIntent siaran ke [NoticeActionReceiver] yang membawa [command]. */
    fun command(context: Context, command: NoticeCommand): PendingIntent {
        val intent = Intent(context, NoticeActionReceiver::class.java)
            .setAction(NoticeCommands.actionOf(command))
            .putExtra(EXTRA_TASK_ID, NoticeCommands.taskIdOf(command))
        return PendingIntent.getBroadcast(
            context,
            NoticeCommands.requestCode(command),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Membaca perintah dari siaran yang diterima; null bila tidak dikenal. */
    fun decode(intent: Intent): NoticeCommand? =
        NoticeCommands.decode(intent.action, intent.getLongExtra(EXTRA_TASK_ID, NoticeCommands.NO_TASK))
}
