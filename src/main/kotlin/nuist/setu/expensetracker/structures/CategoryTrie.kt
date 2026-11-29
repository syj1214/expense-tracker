package nuist.setu.expensetracker.structures

/**
 * A prefix tree over category names, powering incremental autocomplete for
 * the `categories` command. A plain map can only answer exact lookups; a trie
 * answers "what words start with what the user has typed so far?" in time
 * proportional to the prefix length.
 */
class CategoryTrie {

    private class Node {
        val children = HashMap<Char, Node>()
        var terminal = false
    }

    private val root = Node()
    private var wordCount = 0

    val size: Int get() = wordCount

    fun insert(word: String) {
        var node = root
        for (ch in word) {
            node = node.children.getOrPut(ch) { Node() }
        }
        if (!node.terminal) wordCount++
        node.terminal = true
    }

    fun contains(word: String): Boolean {
        val node = walk(word) ?: return false
        return node.terminal
    }

    /** All inserted words starting with [prefix], alphabetically. Empty prefix returns every word. */
    fun complete(prefix: String): List<String> {
        val start = walk(prefix) ?: return emptyList()
        val out = ArrayList<String>()
        collect(start, StringBuilder(prefix), out)
        return out.sorted()
    }

    private fun walk(prefix: String): Node? {
        var node = root
        for (ch in prefix) {
            node = node.children[ch] ?: return null
        }
        return node
    }

    private fun collect(node: Node, prefix: StringBuilder, out: MutableList<String>) {
        if (node.terminal) out.add(prefix.toString())
        for ((ch, child) in node.children) {
            prefix.append(ch)
            collect(child, prefix, out)
            prefix.deleteCharAt(prefix.lastIndex)
        }
    }
}
