// app/src/test/java/id/yomi/app/download/manager/QueueOrderTest.kt
package id.yomi.app.download.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

class QueueOrderTest {

    private fun items(vararg pairs: Pair<Long, Long>) = pairs.map { OrderedItem(it.first, it.second) }

    /** Menerapkan perubahan lalu mengembalikan id dengan urutan baru (terurut menurut nomor). */
    private fun apply(items: List<OrderedItem>, changes: List<OrderChange>): List<OrderedItem> {
        val byId = changes.associate { it.id to it.newOrder }
        return items.map { OrderedItem(it.id, byId[it.id] ?: it.queueOrder) }
    }

    private fun idsInOrder(items: List<OrderedItem>): List<Long> =
        items.sortedWith(compareBy<OrderedItem> { it.queueOrder }.thenBy { it.id }).map { it.id }

    // ------------------------------------------------------------ nomor baru

    @Test
    fun `nomor pertama adalah satu`() {
        assertEquals(1L, QueueOrder.nextOrder(emptyList()))
    }

    @Test
    fun `nomor baru adalah terbesar ditambah satu`() {
        assertEquals(8L, QueueOrder.nextOrder(listOf(3L, 7L, 5L)))
    }

    @Test
    fun `batch mendapat nomor berurutan sesuai urutan kirim`() {
        assertEquals(listOf(6L, 7L, 8L), QueueOrder.nextOrders(listOf(5L), 3))
        assertEquals(listOf(1L, 2L, 3L, 4L), QueueOrder.nextOrders(emptyList(), 4))
        assertEquals(emptyList<Long>(), QueueOrder.nextOrders(listOf(5L), 0))
    }

    @Test
    fun `jumlah batch negatif ditolak`() {
        try {
            QueueOrder.nextOrders(emptyList(), -1)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    // ------------------------------------------------------------ naik dan turun

    @Test
    fun `naik menukar nomor dengan tetangga di atasnya`() {
        val list = items(1L to 10L, 2L to 20L, 3L to 30L)
        val changes = QueueOrder.moveUp(list, 3L)
        assertEquals(setOf(OrderChange(3L, 20L), OrderChange(2L, 30L)), changes.toSet())
        assertEquals(listOf(1L, 3L, 2L), idsInOrder(apply(list, changes)))
    }

    @Test
    fun `turun menukar nomor dengan tetangga di bawahnya`() {
        val list = items(1L to 10L, 2L to 20L, 3L to 30L)
        val changes = QueueOrder.moveDown(list, 1L)
        assertEquals(setOf(OrderChange(1L, 20L), OrderChange(2L, 10L)), changes.toSet())
        assertEquals(listOf(2L, 1L, 3L), idsInOrder(apply(list, changes)))
    }

    @Test
    fun `naik di paling atas dan turun di paling bawah tidak mengubah apa pun`() {
        val list = items(1L to 10L, 2L to 20L, 3L to 30L)
        assertTrue(QueueOrder.moveUp(list, 1L).isEmpty())
        assertTrue(QueueOrder.moveDown(list, 3L).isEmpty())
    }

    @Test
    fun `id tidak dikenal tidak mengubah apa pun`() {
        val list = items(1L to 10L, 2L to 20L)
        assertTrue(QueueOrder.moveUp(list, 99L).isEmpty())
        assertTrue(QueueOrder.moveDown(list, 99L).isEmpty())
        assertTrue(QueueOrder.moveToTop(list, 99L).isEmpty())
        assertTrue(QueueOrder.moveToBottom(list, 99L).isEmpty())
    }

    @Test
    fun `urutan daftar masukan tidak mempengaruhi hasil`() {
        val list = items(3L to 30L, 1L to 10L, 2L to 20L)
        assertEquals(listOf(1L, 3L, 2L), idsInOrder(apply(list, QueueOrder.moveUp(list, 3L))))
    }

    // ------------------------------------------------------------ paling atas dan paling bawah

    @Test
    fun `ke paling atas memakai ulang nilai nomor yang ada`() {
        val list = items(1L to 10L, 2L to 20L, 3L to 30L)
        val changes = QueueOrder.moveToTop(list, 3L)
        assertEquals(
            setOf(OrderChange(3L, 10L), OrderChange(1L, 20L), OrderChange(2L, 30L)),
            changes.toSet(),
        )
        assertEquals(listOf(3L, 1L, 2L), idsInOrder(apply(list, changes)))
    }

    @Test
    fun `ke paling bawah memakai ulang nilai nomor yang ada`() {
        val list = items(1L to 10L, 2L to 20L, 3L to 30L)
        val changes = QueueOrder.moveToBottom(list, 1L)
        assertEquals(listOf(2L, 3L, 1L), idsInOrder(apply(list, changes)))
        assertEquals(listOf(10L, 20L, 30L), apply(list, changes).map { it.queueOrder }.sorted())
    }

    @Test
    fun `ke paling atas saat sudah di atas dan ke bawah saat sudah di bawah tidak mengubah apa pun`() {
        val list = items(1L to 10L, 2L to 20L, 3L to 30L)
        assertTrue(QueueOrder.moveToTop(list, 1L).isEmpty())
        assertTrue(QueueOrder.moveToBottom(list, 3L).isEmpty())
    }

    // ------------------------------------------------------------ nomor kembar dan celah

    @Test
    fun `nomor kembar dinomori ulang satu sampai n`() {
        val list = items(1L to 5L, 2L to 5L, 3L to 5L)
        val result = apply(list, QueueOrder.moveUp(list, 3L))
        assertEquals(listOf(1L, 3L, 2L), idsInOrder(result))
        assertEquals(3, result.map { it.queueOrder }.toSet().size)
    }

    @Test
    fun `celah pada nomor dipertahankan`() {
        val list = items(1L to 100L, 2L to 200L, 3L to 900L)
        val result = apply(list, QueueOrder.moveUp(list, 2L))
        assertEquals(listOf(100L, 200L, 900L), result.map { it.queueOrder }.sorted())
        assertEquals(listOf(2L, 1L, 3L), idsInOrder(result))
    }

    @Test
    fun `id kembar ditolak`() {
        try {
            QueueOrder.moveUp(items(1L to 10L, 1L to 20L), 1L)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    // ------------------------------------------------------------ uji acak dengan benih tetap

    @Test
    fun `hasil acak selalu sama dengan operasi daftar biasa dan nomor tetap unik`() {
        val random = Random(42)
        repeat(300) {
            val n = 1 + random.nextInt(8)
            val orders = (1..n).map { it * 10L }.shuffled(random)
            val list = (1..n).map { OrderedItem(it.toLong(), orders[it - 1]) }
            val before = idsInOrder(list).toMutableList()
            val target = (1 + random.nextInt(n)).toLong()
            val index = before.indexOf(target)

            val expected = before.toMutableList()
            val changes = when (random.nextInt(4)) {
                0 -> {
                    if (index > 0) java.util.Collections.swap(expected, index, index - 1)
                    QueueOrder.moveUp(list, target)
                }
                1 -> {
                    if (index < expected.lastIndex) java.util.Collections.swap(expected, index, index + 1)
                    QueueOrder.moveDown(list, target)
                }
                2 -> {
                    expected.remove(target)
                    expected.add(0, target)
                    QueueOrder.moveToTop(list, target)
                }
                else -> {
                    expected.remove(target)
                    expected.add(target)
                    QueueOrder.moveToBottom(list, target)
                }
            }

            val after = apply(list, changes)
            assertEquals(expected, idsInOrder(after))
            assertEquals(n, after.map { it.queueOrder }.toSet().size)
            assertEquals(list.map { it.queueOrder }.sorted(), after.map { it.queueOrder }.sorted())
        }
    }
}
