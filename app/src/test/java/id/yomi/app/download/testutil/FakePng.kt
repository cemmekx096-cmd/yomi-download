// app/src/test/java/id/yomi/app/download/testutil/FakePng.kt
package id.yomi.app.download.testutil

/** Data uji: aliran TS buatan dan pembungkus PNG palsu yang mengikuti aturan deteksi PngMaskStripper. */
object FakePng {
    private val magic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    /** [packets] paket 188 byte, masing-masing diawali 0x47. */
    fun ts(packets: Int, seed: Int = 0): ByteArray {
        val out = ByteArray(packets * 188)
        for (p in 0 until packets) {
            out[p * 188] = 0x47
            for (i in 1 until 188) out[p * 188 + i] = ((p * 31 + i * 7 + seed) and 0x7F).toByte() // tidak pernah 0x47 berulang
        }
        return out
    }

    /**
     * Bungkus [payload]: tanda tangan PNG, isi gambar [imageBytes] byte, "IEND" + CRC 4 byte,
     * lalu [ffPadding] byte 0xFF, lalu [junk] byte penyela (bukan 0xFF, bukan 0x47), lalu payload.
     */
    fun wrap(payload: ByteArray, imageBytes: Int = 300, ffPadding: Int = 0, junk: Int = 0): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(magic)
        out.write(ByteArray(imageBytes) { (it % 60 + 1).toByte() }) // nilai 1..60: tidak mengandung 'IEND'
        out.write("IEND".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0xAE.toByte(), 0x42, 0x60, 0x82.toByte()))
        repeat(ffPadding) { out.write(0xFF) }
        repeat(junk) { out.write(0x10) }
        out.write(payload)
        return out.toByteArray()
    }
}
