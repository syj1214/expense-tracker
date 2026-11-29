package nuist.setu.expensetracker.structures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategoryTrieTest {

    private fun trieWith(vararg words: String): CategoryTrie {
        val trie = CategoryTrie()
        words.forEach { trie.insert(it) }
        return trie
    }

    @Test
    fun `contains finds inserted words only`() {
        val trie = trieWith("food", "transport")
        assertTrue(trie.contains("food"))
        assertTrue(trie.contains("transport"))
        assertFalse(trie.contains("foo"))
        assertFalse(trie.contains("foodie"))
    }

    @Test
    fun `complete returns all words sharing the prefix`() {
        val trie = trieWith("food", "transport", "housing", "study", "entertainment")
        assertEquals(listOf("transport"), trie.complete("tr"))
        assertEquals(listOf("food"), trie.complete("foo"))
    }

    @Test
    fun `empty prefix returns every word alphabetically`() {
        val trie = trieWith("study", "food", "other")
        assertEquals(listOf("food", "other", "study"), trie.complete(""))
    }

    @Test
    fun `unknown prefix returns empty list`() {
        val trie = trieWith("food")
        assertTrue(trie.complete("z").isEmpty())
    }

    @Test
    fun `inserting a word twice does not duplicate it`() {
        val trie = trieWith("food", "food")
        assertEquals(1, trie.size)
        assertEquals(listOf("food"), trie.complete(""))
    }

    @Test
    fun `a prefix that is also a word counts as both`() {
        val trie = trieWith("study", "street")
        assertEquals(listOf("street", "study"), trie.complete("st"))
        assertTrue(trie.contains("study"))
    }
}
