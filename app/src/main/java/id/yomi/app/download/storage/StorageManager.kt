// app/src/main/java/id/yomi/app/download/storage/StorageManager.kt
package id.yomi.app.download.storage

import android.content.Context
import android.util.Log
import id.yomi.app.download.db.entity.DownloadTaskEntity
import java.io.File
import java.io.IOException

/**
 * Semua urusan folder dan file unduhan di perangkat. Logika murni (nama, JSON, pemindahan file)
 * ada di StoragePaths, SeriesMetaJson, dan FileMover; kelas ini hanya menyambungkannya ke Android.
 *
 * Susunan (root adalah folder "Yomi"):
 *   <root>/download/<Judul>/<Judul - E01.ext>, .nomedia, .yomi.json
 *   <root>/localanime, <root>/autobackup, <root>/config
 * Folder sementara: <filesDir>/tmp/<taskId>/ (folder privat app).
 *
 * Saat ini root hanya bisa berupa path biasa (diawali "/") atau, bila kosong, folder khusus app di
 * penyimpanan eksternal (tanpa izin tambahan). Pemilih folder (SAF) belum didukung.
 */
class StorageManager(private val context: Context) {

    // ------------------------------------------------------------ root dan susunan folder

    /** Folder Yomi. [rootUri] kosong atau bukan path biasa berarti folder khusus app. */
    fun yomiRoot(rootUri: String?): File {
        if (rootUri != null && rootUri.startsWith("/")) return File(rootUri)
        if (rootUri != null) Log.w(TAG, "Root bukan path biasa (SAF belum didukung), memakai folder app: $rootUri")
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, YOMI_DIR)
    }

    fun downloadDir(rootUri: String?): File = File(yomiRoot(rootUri), DOWNLOAD_DIR)

    /** Membuat download, localanime, autobackup, config, dan .nomedia di folder video. */
    fun ensureLayout(rootUri: String?) {
        val root = yomiRoot(rootUri)
        listOf(DOWNLOAD_DIR, LOCAL_DIR, AUTOBACKUP_DIR, CONFIG_DIR).forEach { makeDir(File(root, it)) }
        createNoMedia(File(root, DOWNLOAD_DIR))
        createNoMedia(File(root, LOCAL_DIR))
        Log.i(TAG, "Susunan folder siap: ${root.path}")
    }

    /** Folder judul untuk satu task. Dibuat bila belum ada, lengkap dengan .nomedia. */
    fun seriesDir(rootUri: String?, seriesFolder: String): File {
        val dir = File(downloadDir(rootUri), seriesFolder)
        makeDir(dir)
        createNoMedia(dir)
        return dir
    }

    /** Sisa ruang kosong (byte) di volume tempat folder Yomi berada. */
    fun freeBytes(rootUri: String?): Long {
        var dir: File? = yomiRoot(rootUri)
        while (dir != null && !dir.exists()) dir = dir.parentFile
        return dir?.usableSpace ?: 0L
    }

    /** Sisa ruang kosong (byte) di volume folder sementara (penyimpanan internal app). */
    fun tempFreeBytes(): Long = context.filesDir.usableSpace

    // ------------------------------------------------------------ folder sementara

    /** Folder sementara task, dibuat bila belum ada. tempDir kosong berarti task belum selesai dibuat. */
    fun tempDir(task: DownloadTaskEntity): File {
        require(task.tempDir.isNotBlank()) { "tempDir task #${task.id} kosong" }
        val dir = File(context.filesDir, task.tempDir)
        makeDir(dir)
        return dir
    }

    /** File sementara untuk unduhan satu file utuh (HTTP). */
    fun tempMediaFile(task: DownloadTaskEntity): File =
        File(tempDir(task), StoragePaths.TEMP_MEDIA_FILE_NAME)

    /** Menghapus folder sementara task. Hanya menghapus di dalam <filesDir>/tmp, apa pun isi tempDir. */
    fun deleteTemp(task: DownloadTaskEntity): Boolean {
        if (task.tempDir.isBlank()) return true
        val dir = File(context.filesDir, task.tempDir)
        val allowedRoot = File(context.filesDir, TEMP_ROOT).canonicalPath + File.separator
        if (!dir.canonicalPath.startsWith(allowedRoot)) {
            Log.e(TAG, "deleteTemp ditolak, di luar folder sementara: ${task.tempDir}")
            return false
        }
        val ok = !dir.exists() || dir.deleteRecursively()
        Log.i(TAG, "deleteTemp: ${task.tempDir} ok=$ok")
        return ok
    }

    // ------------------------------------------------------------ hasil akhir

    /**
     * Memindahkan [source] ke folder judul dengan nama yang dijamin belum dipakai di disk.
     * Mengembalikan file akhir (namanya bisa berbeda dari rencana bila ada bentrok).
     */
    fun finalizeFile(task: DownloadTaskEntity, source: File): File {
        val dir = seriesDir(task.destinationRootUri, task.seriesFolder)
        val target = FileMover.uniqueTarget(dir, task.fileName)
        if (target.name != task.fileName) {
            Log.w(TAG, "Nama ${task.fileName} sudah dipakai di disk, memakai ${target.name}")
        }
        FileMover.move(source, target)
        Log.i(TAG, "Selesai dipindah: ${target.path} (${target.length()} byte)")
        return target
    }

    /** Menulis ulang .yomi.json untuk satu folder judul. Ditulis ke file sementara lalu di-rename. */
    fun writeSeriesMeta(rootUri: String?, seriesFolder: String, meta: SeriesMeta) {
        val dir = seriesDir(rootUri, seriesFolder)
        val target = File(dir, SeriesMetaJson.FILE_NAME)
        val partial = File(dir, SeriesMetaJson.FILE_NAME + ".tmp")
        partial.writeText(SeriesMetaJson.encode(meta), Charsets.UTF_8)
        if (!partial.renameTo(target)) {
            target.delete()
            if (!partial.renameTo(target)) {
                partial.delete()
                throw IOException("Gagal menulis ${target.path}")
            }
        }
    }

    fun fileExists(finalUri: String?): Boolean = finalUri != null && File(finalUri).isFile

    /**
     * Menghapus file video hasil unduhan. Hanya bila berada di dalam folder download. Bila folder
     * judul tinggal berisi penanda, folder ikut dihapus. Mengembalikan true bila file sudah tidak ada.
     */
    fun deleteFinalFile(task: DownloadTaskEntity): Boolean {
        val path = task.finalUri ?: return true
        val file = File(path)
        val downloadRoot = downloadDir(task.destinationRootUri).canonicalPath
        if (!file.canonicalPath.startsWith(downloadRoot + File.separator)) {
            Log.e(TAG, "deleteFinalFile ditolak, di luar folder download: $path")
            return false
        }
        val ok = !file.exists() || file.delete()
        // Folder judul ikut dihapus bila tinggal penanda; folder download itu sendiri tidak pernah disentuh.
        val parent = file.parentFile
        if (parent != null && parent.canonicalPath != downloadRoot) removeIfOnlyMarkers(parent)
        Log.i(TAG, "deleteFinalFile: $path ok=$ok")
        return ok
    }

    // ---------------------------------------------------------------- internal

    private fun removeIfOnlyMarkers(dir: File) {
        val names = dir.list()?.toSet() ?: return
        val markers = setOf(NOMEDIA, SeriesMetaJson.FILE_NAME, SeriesMetaJson.FILE_NAME + ".tmp")
        if (names.all { it in markers }) dir.deleteRecursively()
    }

    private fun makeDir(dir: File) {
        if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
            throw IOException("Tidak bisa membuat folder: ${dir.path}")
        }
    }

    private fun createNoMedia(dir: File) {
        val marker = File(dir, NOMEDIA)
        if (!marker.exists() && !marker.createNewFile() && !marker.exists()) {
            Log.w(TAG, "Gagal membuat .nomedia di ${dir.path}")
        }
    }

    private companion object {
        const val TAG = "StorageManager"
        const val YOMI_DIR = "Yomi"
        const val DOWNLOAD_DIR = "download"
        const val LOCAL_DIR = "localanime"
        const val AUTOBACKUP_DIR = "autobackup"
        const val CONFIG_DIR = "config"
        const val NOMEDIA = ".nomedia"
        const val TEMP_ROOT = "tmp"
    }
}
