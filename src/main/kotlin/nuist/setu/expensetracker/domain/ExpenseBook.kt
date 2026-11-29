package nuist.setu.expensetracker.domain

import nuist.setu.expensetracker.model.Category
import nuist.setu.expensetracker.model.Expense
import nuist.setu.expensetracker.structures.TopKHeap
import java.math.BigDecimal
import java.time.YearMonth

/** Per-category totals plus the grand total for one month. */
data class MonthlySummary(
    val month: YearMonth,
    val grandTotal: BigDecimal,
    val byCategory: Map<Category, BigDecimal>,
)

/** The result of comparing one month's spending against a budget. */
data class BudgetLine(
    val category: Category,
    val spent: BigDecimal,
    val budget: BigDecimal,
) {
    val overBy: BigDecimal get() = spent.subtract(budget)
}

/**
 * The in-memory ledger. All aggregation logic lives here so it can be tested
 * independently of storage and CLI plumbing.
 */
class ExpenseBook(private val expenses: MutableList<Expense> = mutableListOf()) : Iterable<Expense> {

    val all: List<Expense> get() = expenses.toList()

    fun add(expense: Expense) {
        expenses.add(expense)
    }

    override fun iterator(): Iterator<Expense> = expenses.iterator()

    /** Expenses sorted by date then id, optionally filtered by month and/or category. */
    fun filter(month: YearMonth? = null, category: Category? = null): List<Expense> =
        expenses.asSequence()
            .filter { month == null || YearMonth.from(it.date) == month }
            .filter { category == null || it.category == category }
            .sortedWith(compareBy({ it.date }, { it.id }))
            .toList()

    /** Totals per category for [month]. Categories with no spending are omitted. */
    fun monthlySummary(month: YearMonth): MonthlySummary {
        val totals = HashMap<Category, BigDecimal>()
        for (e in expenses) {
            if (YearMonth.from(e.date) != month) continue
            totals.merge(e.category, e.amount, BigDecimal::add)
        }
        val grand = totals.values.fold(BigDecimal.ZERO, BigDecimal::add).setScale(2)
        return MonthlySummary(month, grand, totals.toSortedMap(compareBy { it.display }))
    }

    /**
     * The n heaviest categories of [month], computed with the [TopKHeap]
     * min-heap (O(n log k) over the category totals) instead of a full sort.
     */
    fun topCategories(month: YearMonth, n: Int): List<Pair<Category, BigDecimal>> {
        if (n <= 0) return emptyList()
        val summary = monthlySummary(month)
        val heap = TopKHeap<Category>(n) { c -> summary.byCategory.getValue(c).toDouble() }
        heap.offerAll(summary.byCategory.keys)
        return heap.toSortedList().map { it to summary.byCategory.getValue(it) }
    }

    /** Spending per category of [month] that has a budget, with over/under status. */
    fun budgetReport(month: YearMonth, budgets: Map<Category, BigDecimal>): List<BudgetLine> {
        val summary = monthlySummary(month)
        return budgets.map { (category, budget) ->
            BudgetLine(category, (summary.byCategory[category] ?: BigDecimal.ZERO).setScale(2), budget)
        }.sortedBy { it.category.display }
    }
}
