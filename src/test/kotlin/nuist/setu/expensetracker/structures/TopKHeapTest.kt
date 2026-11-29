package nuist.setu.expensetracker.structures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TopKHeapTest {

    private fun heapOf(k: Int, vararg weights: Int): TopKHeap<Int> {
        val heap = TopKHeap<Int>(k) { it.toDouble() }
        weights.forEach { heap.offer(it) }
        return heap
    }

    @Test
    fun `keeps the k largest of a stream`() {
        val heap = heapOf(3, 5, 1, 9, 3, 7, 2)
        assertEquals(listOf(9, 7, 5), heap.toSortedList())
    }

    @Test
    fun `smaller items never displace larger ones`() {
        val heap = heapOf(2, 10, 20)
        heap.offer(5)
        heap.offer(1)
        assertEquals(listOf(20, 10), heap.toSortedList())
        assertEquals(2, heap.size)
    }

    @Test
    fun `a later larger item replaces the current minimum`() {
        val heap = heapOf(2, 10, 20)
        heap.offer(30)
        assertEquals(listOf(30, 20), heap.toSortedList())
    }

    @Test
    fun `k larger than the number of items keeps everything`() {
        val heap = heapOf(10, 3, 1, 2)
        assertEquals(listOf(3, 2, 1), heap.toSortedList())
        assertEquals(3, heap.size)
    }

    @Test
    fun `k of zero accepts nothing`() {
        val heap = heapOf(0, 1, 2, 3)
        assertEquals(0, heap.size)
        assertTrue(heap.toSortedList().isEmpty())
    }

    @Test
    fun `ties keep both items when capacity allows`() {
        val heap = TopKHeap<String>(2) { it.length.toDouble() }
        heap.offer("aa")
        heap.offer("bb")
        assertEquals(2, heap.size)
        assertNull(TopKHeap<Int>(3) { it.toDouble() }.takeIf { it.size > 0 }?.minWeight())
    }

    @Test
    fun `minWeight reflects the current minimum`() {
        val heap = heapOf(3, 5, 9, 7)
        assertEquals(5.0, heap.minWeight())
    }
}
