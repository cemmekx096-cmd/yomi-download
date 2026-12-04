// app/src/test/java/id/yomi/app/download/hls/SegmentCryptoTest.kt
package id.yomi.app.download.hls

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SegmentCryptoTest {

    private val key = ByteArray(16) { (it * 7 + 1).toByte() }
    private val iv = ByteArray(16) { (it + 100).toByte() }

    private fun encrypt(plain: ByteArray, k: ByteArray = key, v: ByteArray = iv): ByteArray {
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(k, "AES"), IvParameterSpec(v))
        return c.doFinal(plain)
    }

    private fun expectFailure(block: () -> Unit): SegmentDecryptException {
        try {
            block()
        } catch (e: SegmentDecryptException) {
            return e
        }
        fail("diharapkan SegmentDecryptException")
        throw IllegalStateException()
    }

    @Test fun `enkripsi lalu dekripsi kembali ke aslinya`() {
        for (size in listOf(1, 15, 16, 17, 188, 100_000)) {
            val plain = ByteArray(size) { (it * 13).toByte() }
            assertArrayEquals("ukuran $size", plain, SegmentCrypto.decrypt(encrypt(plain), key, iv))
        }
    }

    @Test fun `kunci salah gagal`() {
        val plain = ByteArray(1000) { it.toByte() }
        val wrong = ByteArray(16) { 9 }
        // Kunci salah hampir selalu menghasilkan padding rusak; bila kebetulan lolos, isinya pasti beda.
        try {
            val out = SegmentCrypto.decrypt(encrypt(plain), wrong, iv)
            assertTrue(!out.contentEquals(plain))
        } catch (e: SegmentDecryptException) {
            assertTrue(e.message!!.contains("Dekripsi"))
        }
    }

    @Test fun `IV salah merusak blok pertama saja`() {
        val plain = ByteArray(64) { it.toByte() }
        val out = SegmentCrypto.decrypt(encrypt(plain), key, ByteArray(16))
        assertTrue(!out.copyOfRange(0, 16).contentEquals(plain.copyOfRange(0, 16)))
        assertArrayEquals(plain.copyOfRange(16, 64), out.copyOfRange(16, 64))
    }

    @Test fun `panjang kunci tidak 16 ditolak`() {
        expectFailure { SegmentCrypto.decrypt(ByteArray(16), ByteArray(8), iv) }
        expectFailure { SegmentCrypto.decrypt(ByteArray(16), ByteArray(32), iv) }
    }

    @Test fun `panjang IV tidak 16 ditolak`() {
        expectFailure { SegmentCrypto.decrypt(ByteArray(16), key, ByteArray(8)) }
    }

    @Test fun `data bukan kelipatan 16 atau kosong ditolak`() {
        expectFailure { SegmentCrypto.decrypt(ByteArray(17), key, iv) }
        expectFailure { SegmentCrypto.decrypt(ByteArray(0), key, iv) }
    }

    @Test fun `IV dari nomor urut cocok dengan HlsKey`() {
        val hlsKey = HlsKey("AES-128", "k", null, null)
        val ivSeq = hlsKey.ivFor(5)
        val plain = ByteArray(300) { (it % 251).toByte() }
        assertArrayEquals(plain, SegmentCrypto.decrypt(encrypt(plain, key, ivSeq), key, hlsKey.ivFor(5)))
    }
}
