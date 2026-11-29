// app/src/main/java/id/yomi/app/download/manager/QueueOrder.kt
package id.yomi.app.download.manager

/** Satu task beserta nomor urutnya di antrean. Nomor lebih kecil = lebih dulu. */
data class OrderedItem(val id: Long, val queueOrder: Long)

/** Perubahan nomor urut yang harus ditulis ke database (idealnya dalam satu transaksi). */
data class OrderChange(val id: Long, val newOrder: Long)

/**
 * Perhitungan urutan antrean unduhan. Murni: hanya menghitung, tidak menyimpan.
 *
 * Default: task yang dikirim lebih dulu didahulukan ([nextOrder]). Pengguna bisa menaikkan,
 * menurunkan, atau memindahkan ke paling atas/bawah. Hasil tiap fungsi pindah adalah DAFTAR PERUBAHAN
 * (kosong bila tidak ada yang perlu berubah), bukan daftar baru.
 *
 * Nilai nomor yang sudah ada dipakai ulang: yang bertukar hanya pemiliknya, jadi sedikit baris
 * database yang berubah. Bila ada nomor kembar, semua dinomori ulang 1..n supaya urutannya pasti.
 */
object QueueOrder {

    /** Nomor untuk satu task baru: terbesar yang ada + 1. */
    fun nextOrder(existing: Collection<Long>): Long = (existing.maxOrNull() ?: 0L) + 1L

    /** Nomor berurutan untuk satu batch (mis. 4 episode sekaligus), sesuai urutan kirim. */
    fun nextOrders(existing: Collection<Long>, count: Int): List<Long> {
        require(count >= 0) { "count tidak boleh negatif: $count" }
        val start = nextOrder(existing)
        return List(count) { start + it }
    }

    fun moveUp(items: List<OrderedItem>, id: Long): List<OrderChange> {
        val ids = sortedIds(items)
        val index = ids.indexOf(id)
        if (index <= 0) return emptyList()
        val moved = ids.toMutableList()
        moved[index] = ids[index - 1]
        moved[index - 1] = ids[index]
        return reorder(items, moved)
    }

    fun moveDown(items: List<OrderedItem>, id: Long): List<OrderChange> {
        val ids = sortedIds(items)
        val index = ids.indexOf(id)
        if (index < 0 || index == ids.lastIndex) return emptyList()
        val moved = ids.toMutableList()
        moved[index] = ids[index + 1]
        moved[index + 1] = ids[index]
        return reorder(items, moved)
    }

    fun moveToTop(items: List<OrderedItem>, id: Long): List<OrderChange> {
        val ids = sortedIds(items)
        val index = ids.indexOf(id)
        if (index <= 0) return emptyList()
        return reorder(items, listOf(id) + ids.filter { it != id })
    }

    fun moveToBottom(items: List<OrderedItem>, id: Long): List<OrderChange> {
        val ids = sortedIds(items)
        val index = ids.indexOf(id)
        if (index < 0 || index == ids.lastIndex) return emptyList()
        return reorder(items, ids.filter { it != id } + id)
    }

    // ---------------------------------------------------------------- internal

    private fun sortedIds(items: List<OrderedItem>): List<Long> {
        require(items.map { it.id }.toSet().size == items.size) { "id task harus unik" }
        return items.sortedWith(compareBy<OrderedItem> { it.queueOrder }.thenBy { it.id }).map { it.id }
    }

    /** Memberi nomor pada urutan baru [newSequence] dan mengembalikan hanya yang nomornya berubah. */
    private fun reorder(items: List<OrderedItem>, newSequence: List<Long>): List<OrderChange> {
        val orders = items.map { it.queueOrder }
        val slots: List<Long> = if (orders.toSet().size == orders.size) {
            orders.sorted()
        } else {
            List(items.size) { (it + 1).toLong() }
        }
        val currentById = items.associate { it.id to it.queueOrder }
        return newSequence.mapIndexedNotNull { position, id ->
            if (currentById[id] != slots[position]) OrderChange(id, slots[position]) else null
        }
    }
}
