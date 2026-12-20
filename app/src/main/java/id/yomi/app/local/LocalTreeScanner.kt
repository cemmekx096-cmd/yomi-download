// app/src/main/java/id/yomi/app/local/LocalTreeScanner.kt
package id.yomi.app.local

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log

/**
 * Memindai folder pilihan pengguna lewat Storage Access Framework (tanpa izin penyimpanan luas):
 * satu tingkat subfolder, dan file di dalam tiap subfolder. Subfolder bersarang tidak dibaca.
 */
class LocalTreeScanner(private val context: Context) {

    fun scan(tree: Uri): List<ScannedFolder> {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val folders = ArrayList<ScannedFolder>()
        // Bila yang dipilih folder root Yomi, anime ada di subfolder "localanime"; selain itu dianggap
        // folder yang langsung berisi subfolder anime.
        val top = children(tree, rootId)
        val base = top.firstOrNull { it.isDir && LocalFileNames.isLocalAnimeFolder(it.name) }
        val entries = if (base != null) children(tree, base.id) else top
        Log.i(TAG, if (base != null) "Memakai subfolder localanime" else "Memakai folder terpilih langsung")
        for (child in entries) {
            if (!child.isDir) continue
            if (LocalFileNames.isHidden(child.name)) continue
            val files = children(tree, child.id)
                .filter { !it.isDir }
                .map { ScannedFile(it.name, DocumentsContract.buildDocumentUriUsingTree(tree, it.id).toString(), it.modified) }
            folders += ScannedFolder(child.name, files)
        }
        Log.i(TAG, "Pindai selesai: ${folders.size} subfolder")
        return folders
    }

    private class Child(val id: String, val name: String, val isDir: Boolean, val modified: Long)

    private fun children(tree: Uri, parentId: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val out = ArrayList<Child>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    out += Child(
                        id = c.getString(0) ?: continue,
                        name = name,
                        isDir = c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                        modified = if (c.isNull(3)) 0L else c.getLong(3),
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca isi folder $parentId: $e")
        }
        return out
    }

    private companion object {
        const val TAG = "YomiLocal"
    }
}
