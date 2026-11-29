package nuist.setu.expensetracker.structures

/**
 * A fixed-capacity min-heap that keeps the k heaviest elements of a stream.
 *
 * Offering an item is O(log k) and testing membership of the current minimum
 * is O(1), so extracting the top-k of n items costs O(n log k) instead of the
 * O(n log n) a full sort would need. Used by the `top` command to rank
 * spending categories.
 */
class TopKHeap<T : Any>(
    private val k: Int,
    private val weight: (T) -> Double,
) : Iterable<T> {

    private val heap = ArrayList<T>(maxOf(k, 1))

    val size: Int get() = heap.size

    /** Current smallest weight kept in the heap (null when not yet full). */
    fun minWeight(): Double? = heap.firstOrNull()?.let(weight)

    fun offer(item: T) {
        if (k <= 0) return
        if (heap.size < k) {
            heap.add(item)
            siftUp(heap.lastIndex)
        } else if (weight(item) > weight(heap[0])) {
            heap[0] = item
            siftDown(0)
        }
    }

    fun offerAll(items: Iterable<T>) = items.forEach(::offer)

    /** All kept items, heaviest first. Ties keep arbitrary order. */
    fun toSortedList(): List<T> = heap.sortedByDescending(weight)

    private fun swap(a: Int, b: Int) {
        val tmp = heap[a]
        heap[a] = heap[b]
        heap[b] = tmp
    }

    private fun siftUp(i: Int) {
        var child = i
        while (child > 0) {
            val parent = (child - 1) / 2
            if (weight(heap[child]) < weight(heap[parent])) {
                swap(child, parent)
                child = parent
            } else break
        }
    }

    private fun siftDown(i: Int) {
        var parent = i
        while (true) {
            val left = 2 * parent + 1
            val right = left + 1
            var smallest = parent
            if (left < heap.size && weight(heap[left]) < weight(heap[smallest])) smallest = left
            if (right < heap.size && weight(heap[right]) < weight(heap[smallest])) smallest = right
            if (smallest == parent) return
            swap(parent, smallest)
            parent = smallest
        }
    }

    override fun iterator(): Iterator<T> = heap.iterator()
}
