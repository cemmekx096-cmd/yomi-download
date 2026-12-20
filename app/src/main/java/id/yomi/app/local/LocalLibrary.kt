// app/src/main/java/id/yomi/app/local/LocalLibrary.kt
package id.yomi.app.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import id.yomi.app.library.LibraryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** Menyambung pilihan folder, pemindaian, dan penyimpanan ke pustaka. Satu pindai pada satu waktu. */
class LocalLibrary(
    private val context: Context,
    private val store: LibraryStore,
    private val prefs: LocalFolderPrefs,
    private val scanner: LocalTreeScanner,
) {
    private val _folder = MutableStateFlow(prefs.get())
    val folder: StateFlow<String?> = _folder

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val lock = Mutex()

    /** Nama folder yang enak dibaca, atau null bila belum dipilih. */
    fun folderLabel(): String? = _folder.value?.let { raw ->
        try {
            LocalFileNames.folderLabel(DocumentsContract.getTreeDocumentId(Uri.parse(raw)))
        } catch (e: Exception) {
            raw
        }
    }

    /** Menyimpan folder baru (izin baca dibuat permanen) lalu memindai. */
    suspend fun setFolder(tree: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            Log.w(TAG, "Izin permanen gagal: $e")
        }
        prefs.set(tree.toString())
        _folder.value = tree.toString()
        rescan()
    }

    /** Memindai ulang folder tersimpan; diabaikan bila sedang memindai atau folder belum dipilih. */
    suspend fun rescan() {
        val raw = _folder.value ?: return
        if (!lock.tryLock()) return
        _scanning.value = true
        try {
            val result = withContext(Dispatchers.IO) {
                val found = LocalScanBuilder.build(scanner.scan(Uri.parse(raw)))
                store.syncLocal(found)
            }
            _message.value = LocalScanText.summary(result)
            Log.i(TAG, "Sinkron lokal: $result")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Pindai gagal: $e")
            _message.value = "Gagal memindai folder: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            _scanning.value = false
            lock.unlock()
        }
    }

    private companion object {
        const val TAG = "YomiLocal"
    }
}
