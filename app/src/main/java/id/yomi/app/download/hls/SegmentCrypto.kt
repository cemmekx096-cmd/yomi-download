// app/src/main/java/id/yomi/app/download/hls/SegmentCrypto.kt
package id.yomi.app.download.hls

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Dekripsi segmen gagal: kunci salah atau data rusak. Tidak berguna untuk diulang. */
class SegmentDecryptException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Dekripsi segmen HLS AES-128 (CBC, padding PKCS7) memakai javax.crypto bawaan platform, tanpa pustaka
 * tambahan. Kuncinya harus disediakan playlist sendiri (EXT-X-KEY); kelas ini tidak mencari cara
 * lain untuk mendapatkan kunci. Murni, bisa dites di JVM.
 */
object SegmentCrypto {
    private const val KEY_BYTES = 16

    fun decrypt(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        if (key.size != KEY_BYTES) throw SegmentDecryptException("Kunci enkripsi harus 16 byte, dapat ${key.size}.")
        if (iv.size != HlsKey.IV_BYTES) throw SegmentDecryptException("IV harus 16 byte, dapat ${iv.size}.")
        if (data.isEmpty() || data.size % 16 != 0) {
            throw SegmentDecryptException("Ukuran segmen terenkripsi (${data.size} byte) bukan kelipatan 16.")
        }
        return try {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            cipher.doFinal(data)
        } catch (e: java.security.GeneralSecurityException) {
            throw SegmentDecryptException("Dekripsi segmen gagal (kunci salah atau data rusak).", e)
        }
    }
}
