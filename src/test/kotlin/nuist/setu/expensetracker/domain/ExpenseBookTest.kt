package nuist.setu.expensetracker.domain

import nuist.setu.expensetracker.model.Category
import nuist.setu.expensetracker.model.Expense
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpenseBookTest {

    private fun expense(
        day: Int,
        amount: String,
        category: Category,
        month: YearMonth = YearMonth.of(2026, 3),
        id: String = "e-$day-$category-$amount",
    ): Expense = Expense(id, month.atDay(day), BigDecimal(amount), category)

    private fun book(vararg expenses: Expense) = ExpenseBook(expenses.toMutableList())

    @Test
    fun `filter selects by month and category`() {
        val b = book(
            expense(1, "10.00", Category.FOOD),
            expense(2, "20.00", Category.TRANSPORT, month = YearMonth.of(2026, 4)),
            expense(3, "5.00", Category.FOOD),
        )
        assertEquals(2, b.filter(YearMonth.of(2026, 3)).size)
        assertEquals(1, b.filter(category = Category.TRANSPORT).size)
        assertEquals(2, b.filter(YearMonth.of(2026, 3), Category.FOOD).size)
    }

    @Test
    fun `filter sorts by date then id`() {
        val b = book(
            expense(5, "10.00", Category.OTHER, id = "b"),
            expense(5, "10.00", Category.OTHER, id = "a"),
            expense(1, "10.00", Category.OTHER, id = "z"),
        )
        assertEquals(listOf("z", "a", "b"), b.filter().map { it.id })
    }

    @Test
    fun `monthly summary aggregates per category with a grand total`() {
        val b = book(
            expense(1, "10.50", Category.FOOD),
            expense(2, "4.50", Category.FOOD),
            expense(3, "30.00", Category.TRANSPORT),
        )
        val summary = b.monthlySummary(YearMonth.of(2026, 3))
        assertEquals(BigDecimal("45.00"), summary.grandTotal)
        assertEquals(BigDecimal("15.00"), summary.byCategory[Category.FOOD])
        assertEquals(BigDecimal("30.00"), summary.byCategory[Category.TRANSPORT])
    }

    @Test
    fun `monthly summary ignores other months`() {
        val b = book(
            expense(1, "10.00", Category.FOOD),
            expense(1, "99.00", Category.FOOD, month = YearMonth.of(2026, 2)),
        )
        assertEquals(BigDecimal("10.00"), b.monthlySummary(YearMonth.of(2026, 3)).grandTotal)
    }

    @Test
    fun `top categories returns the heaviest first`() {
        val b = book(
            expense(1, "10.00", Category.FOOD),
            expense(1, "20.00", Category.FOOD),
            expense(2, "50.00", Category.HOUSING),
            expense(3, "35.00", Category.TRANSPORT),
        )
        val top = b.topCategories(YearMonth.of(2026, 3), 2)
        assertEquals(listOf(Category.HOUSING to BigDecimal("50.00"), Category.TRANSPORT to BigDecimal("35.00")), top)
    }

    @Test
    fun `top categories with n zero or negative returns empty`() {
        val b = book(expense(1, "10.00", Category.FOOD))
        assertTrue(b.topCategories(YearMonth.of(2026, 3), 0).isEmpty())
        assertTrue(b.topCategories(YearMonth.of(2026, 3), -1).isEmpty())
    }

    @Test
    fun `budget report compares spending against budgets`() {
        val b = book(
            expense(1, "60.00", Category.FOOD),
            expense(2, "10.00", Category.STUDY),
        )
        val budgets = mapOf(
            Category.FOOD to BigDecimal("50.00"),
            Category.STUDY to BigDecimal("20.00"),
        )
        val report = b.budgetReport(YearMonth.of(2026, 3), budgets).associate { it.category to it }
        assertEquals(BigDecimal("60.00"), report[Category.FOOD]!!.spent)
        assertEquals(BigDecimal("10.00"), report[Category.FOOD]!!.overBy)
        assertEquals(BigDecimal("-10.00"), report[Category.STUDY]!!.overBy)
    }

    @Test
    fun `budget report treats unbudgeted spending as zero`() {
        val b = book()
        val report = b.budgetReport(YearMonth.of(2026, 3), mapOf(Category.FOOD to BigDecimal("100.00")))
        assertEquals(BigDecimal("0.00"), report.single().spent)
    }

    @Test
    fun `empty book produces zero totals`() {
        val summary = book().monthlySummary(YearMonth.of(2026, 3))
        assertEquals(BigDecimal("0.00"), summary.grandTotal)
        assertTrue(summary.byCategory.isEmpty())
    }
}
