// app/src/main/java/id/yomi/app/library/SeriesIds.kt
package id.yomi.app.library

/**
 * Id anime di pustaka: "<kunci sumber>:<alamat anime di sumber>" (sesuai kontrak). Satu tempat untuk
 * membentuk dan membacanya. Alamat boleh memuat tanda titik dua; yang dipisah hanya yang pertama.
 */
object SeriesIds {
    fun of(sourceKey: String, ref: String): String = "$sourceKey:$ref"

    /** Memecah id menjadi (kunci sumber, alamat di sumber); null bila bentuknya tidak cocok. */
    fun parse(seriesId: String): Pair<String, String>? {
        val colon = seriesId.indexOf(':')
        if (colon <= 0 || colon == seriesId.length - 1) return null
        return seriesId.substring(0, colon) to seriesId.substring(colon + 1)
    }
}
