// path: app/src/main/java/id/yomi/app/ui/component/VideoFrameImage.kt
package id.yomi.app.ui.component

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Satu frame dari video LOKAL (offline) sebagai gambar kecil. Hanya dipakai untuk episode yang sudah
 * punya berkas di perangkat: frame diambil langsung dari berkasnya, tidak ada gambar yang diunduh dari
 * internet dan tidak ada cache disk. Hasilnya disimpan di memori dalam jumlah kecil supaya menggulir
 * daftar tidak mengambil ulang frame yang sama.
 *
 * Selama frame belum siap, atau bila berkas tidak bisa dibaca (hilang atau rusak), yang tampil adalah
 * kotak netral berikon film, bukan ruang kosong.
 *
 * Alamat yang dikenali: `file:///...` (berkas biasa), `file:///android_asset/...` (aset APK, dipakai data
 * uji), `content://...`, dan path biasa.
 * TODO(core): engine nyata boleh menyimpan thumbnail sendiri saat mengunduh; komponen ini cukup diganti.
 */
@Composable
fun VideoFrameImage(
    videoUri: String,
    modifier: Modifier = Modifier,
) {
    val appContext = LocalContext.current.applicationContext
    val frame by produceState<ImageBitmap?>(initialValue = VideoFrameCache.get(videoUri), key1 = videoUri) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                VideoFrameLoader.load(appContext, videoUri)?.also { VideoFrameCache.put(videoUri, it) }
            }
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = frame
        if (bitmap != null) {
            // Dekoratif: judul dan nomor episode sudah dibacakan oleh teks baris.
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Cache memori kecil: sekitar 48 gambar berukuran 320 px lebar. */
private object VideoFrameCache {
    private val cache = LruCache<String, ImageBitmap>(MAX_ENTRIES)

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, value: ImageBitmap) {
        cache.put(key, value)
    }

    private const val MAX_ENTRIES = 48
}

/** Mengambil satu frame dari berkas video lokal. Dipanggil dari thread IO. */
private object VideoFrameLoader {
    private const val ASSET_PREFIX = "file:///android_asset/"
    private const val FRAME_TIME_US = 1_000_000L
    private const val TARGET_WIDTH_PX = 320

    /** Null bila berkas tidak ada, tidak bisa dibaca, atau tidak punya gambar. */
    fun load(context: Context, uri: String): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            when {
                uri.startsWith(ASSET_PREFIX) -> context.assets
                    .openFd(uri.removePrefix(ASSET_PREFIX))
                    .use { fd -> retriever.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
                uri.startsWith("content://") -> retriever.setDataSource(context, Uri.parse(uri))
                uri.startsWith("file://") -> retriever.setDataSource(Uri.parse(uri).path ?: return null)
                else -> retriever.setDataSource(uri)
            }
            // Detik pertama dipilih supaya tidak mendapat frame hitam di awal video; bila video lebih
            // pendek, ambil frame paling awal.
            val raw = retriever.getFrameAtTime(FRAME_TIME_US, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            raw?.let { scaleDown(it).asImageBitmap() }
        } catch (e: Exception) {
            // Berkas hilang, format tidak didukung, atau izin ditolak: tampilkan kotak netral saja.
            null
        } finally {
            try {
                retriever.release()
            } catch (e: Exception) {
                // Diabaikan: pelepasan gagal tidak mengubah hasil.
            }
        }
    }

    private fun scaleDown(source: Bitmap): Bitmap {
        if (source.width <= TARGET_WIDTH_PX) return source
        val height = (source.height.toLong() * TARGET_WIDTH_PX / source.width).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, TARGET_WIDTH_PX, height, true)
        if (scaled !== source) source.recycle()
        return scaled
    }
}
