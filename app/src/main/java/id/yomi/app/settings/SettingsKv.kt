// app/src/main/java/id/yomi/app/settings/SettingsKv.kt
package id.yomi.app.settings

/** Penanda "null" untuk nilai yang sengaja dikosongkan (beda dengan kunci yang belum pernah ditulis). */
internal const val NULL_MARK = "~null"

/** Pemisah elemen daftar; baris baru tak mungkin ada di dalam kode bahasa atau id penyedia. */
internal const val LIST_SEP = "\n"

/**
 * Pembaca pengaturan dari peta teks (kunci -> nilai). Toleran: kunci hilang, salah ketik, atau di luar
 * rentang selalu jatuh ke nilai bawaan atau dipangkas, tidak pernah melempar galat.
 */
internal class KvReader(private val m: Map<String, String>) {

    fun bool(key: String, default: Boolean): Boolean = when (m[key]) {
        "true" -> true
        "false" -> false
        else -> default
    }

    fun int(key: String, default: Int, range: IntRange): Int =
        (m[key]?.toIntOrNull() ?: default).coerceIn(range)

    /** Kunci hilang -> [default]; [NULL_MARK] -> null; angka di luar [range] dipangkas. */
    fun intOrNull(key: String, default: Int?, range: IntRange): Int? {
        val raw = m[key] ?: return default
        if (raw == NULL_MARK) return null
        val n = raw.toIntOrNull() ?: return default
        return n.coerceIn(range)
    }

    fun long(key: String, default: Long): Long = m[key]?.toLongOrNull() ?: default

    fun float(key: String, default: Float, min: Float, max: Float): Float {
        val n = m[key]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: default
        return n.coerceIn(min, max)
    }

    fun stringOrNull(key: String, default: String?): String? {
        val raw = m[key] ?: return default
        return if (raw == NULL_MARK) null else raw
    }

    inline fun <reified E : Enum<E>> enum(key: String, default: E): E {
        val raw = m[key] ?: return default
        return enumValues<E>().firstOrNull { it.name == raw } ?: default
    }

    fun list(key: String, default: List<String>): List<String> {
        val raw = m[key] ?: return default
        return raw.split(LIST_SEP).map { it.trim() }.filter { it.isNotEmpty() }
    }
}

/** Penulis pengaturan ke peta teks; pasangan [KvReader]. */
internal class KvWriter {
    val map = LinkedHashMap<String, String>()

    fun put(key: String, value: Boolean) { map[key] = value.toString() }
    fun put(key: String, value: Int) { map[key] = value.toString() }
    fun put(key: String, value: Long) { map[key] = value.toString() }
    fun put(key: String, value: Float) { map[key] = value.toString() }
    fun put(key: String, value: Enum<*>) { map[key] = value.name }
    fun putInt(key: String, value: Int?) { map[key] = value?.toString() ?: NULL_MARK }
    fun putString(key: String, value: String?) { map[key] = value ?: NULL_MARK }
    fun putList(key: String, value: List<String>) { map[key] = value.joinToString(LIST_SEP) }
}
