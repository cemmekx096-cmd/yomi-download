// app/src/main/java/id/yomi/app/download/storage/StorageTaskFiles.kt
package id.yomi.app.download.storage

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.TaskFiles
import java.io.File

/** [TaskFiles] di atas [StorageManager]: pelaksana dan manager tidak perlu tahu Context. */
class StorageTaskFiles(private val storage: StorageManager) : TaskFiles {

    override fun tempFile(task: DownloadTaskEntity): File = storage.tempMediaFile(task)

    override fun finalize(task: DownloadTaskEntity, source: File): File = storage.finalizeFile(task, source)

    override fun deleteTemp(task: DownloadTaskEntity): Boolean = storage.deleteTemp(task)

    override fun deleteFinal(task: DownloadTaskEntity): Boolean = storage.deleteFinalFile(task)

    override fun freeBytes(task: DownloadTaskEntity): Long =
        minOf(storage.tempFreeBytes(), storage.freeBytes(task.destinationRootUri))
}
