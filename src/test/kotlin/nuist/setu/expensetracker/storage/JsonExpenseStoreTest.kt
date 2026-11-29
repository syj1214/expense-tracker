package nuist.setu.expensetracker.storage

import nuist.setu.expensetracker.model.DomainException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonExpenseStoreTest {

    private fun tempPath(): java.nio.file.Path =
        Files.createTempFile("ledger", ".json")

    @Test
    fun `missing file loads as an empty ledger`() {
        val store = JsonExpenseStore(tempPath().resolveSibling("never-created.json"))
        val ledger = store.load()
        assertTrue(ledger.expenses.isEmpty())
        assertTrue(ledger.budgets.isEmpty())
    }

    @Test
    fun `save then load round-trips expenses and budgets`() {
        val path = tempPath()
        val store = JsonExpenseStore(path)
        val ledger = LedgerDto(
            expenses = mutableListOf(
                ExpenseDto("id-1", "2026-03-05", "32.50", "food", "lunch"),
            ),
            budgets = mutableMapOf("2026-03:food" to "500.00"),
        )
        store.save(ledger)
        val loaded = store.load()
        assertEquals(1, loaded.expenses.size)
        assertEquals("id-1", loaded.expenses[0].id)
        assertEquals("32.50", loaded.expenses[0].amount)
        assertEquals("500.00", loaded.budgets["2026-03:food"])
    }

    @Test
    fun `save creates missing parent directories`() {
        val dir = Files.createTempDirectory("ledger-dir")
        val path = dir.resolve("nested/deeper/ledger.json")
        JsonExpenseStore(path).save(LedgerDto())
        assertTrue(Files.exists(path))
    }

    @Test
    fun `blank file loads as empty ledger`() {
        val path = tempPath()
        Files.writeString(path, "")
        assertTrue(JsonExpenseStore(path).load().expenses.isEmpty())
    }

    @Test
    fun `corrupted json raises a domain error, not a serializer crash`() {
        val path = tempPath()
        Files.writeString(path, "{ not json ")
        val error = assertFailsWith<DomainException> { JsonExpenseStore(path).load() }
        assertTrue(error.message!!.contains("cannot read ledger"))
    }

    @Test
    fun `expense dto rehydrates into a validated expense`() {
        val e = ExpenseDto("id-1", "2026-03-05", "7.00", "FOOD", "snack").expense()
        assertEquals(nuist.setu.expensetracker.model.Category.FOOD, e.category)
        assertEquals("7.00", e.amount.toPlainString())
    }

    @Test
    fun `rehydration rejects a corrupted stored record`() {
        val dto = ExpenseDto("id-1", "2026-13-99", "7.00", "food")
        assertFailsWith<DomainException> { dto.expense() }
    }
}
