package nuist.setu.expensetracker.cli

import nuist.setu.expensetracker.domain.BudgetLine
import nuist.setu.expensetracker.domain.ExpenseBook
import nuist.setu.expensetracker.model.Category
import nuist.setu.expensetracker.model.DomainException
import nuist.setu.expensetracker.model.Expense
import nuist.setu.expensetracker.model.Input
import nuist.setu.expensetracker.storage.LedgerDto
import nuist.setu.expensetracker.storage.expense
import nuist.setu.expensetracker.structures.CategoryTrie
import java.math.BigDecimal
import java.time.YearMonth
import java.util.UUID

/** Context handed to every command: where the ledger lives and how to reload it. */
class AppContext(val ledgerPath: java.nio.file.Path) {

    private val store = nuist.setu.expensetracker.storage.JsonExpenseStore(ledgerPath)

    fun load(): Pair<ExpenseBook, LedgerDto> {
        val ledger = store.load()
        val book = ExpenseBook(ledger.expenses.map { it.expense() }.toMutableList())
        return book to ledger
    }

    fun save(book: ExpenseBook, ledger: LedgerDto) {
        ledger.expenses.clear()
        ledger.expenses.addAll(book.all.map { it.toDto() })
        store.save(ledger)
    }

    private fun Expense.toDto() = nuist.setu.expensetracker.storage.ExpenseDto(
        id = id,
        date = date.toString(),
        amount = amount.toPlainString(),
        category = category.display,
        note = note,
    )
}

/** A subcommand. Returns the text to print; throws [DomainException] on bad input. */
interface Command {
    val name: String
    val usage: String
    fun run(args: List<String>, ctx: AppContext): String
}

private fun money(value: BigDecimal): String = value.setScale(2).toPlainString()

/** Locale-stable formatting so output does not shift between machines. */
private fun fmt(format: String, vararg args: Any?): String =
    String.format(java.util.Locale.ROOT, format, *args)

private const val SEPARATOR_WIDTH = 25

private fun rejectUnrecognizedOptions(parser: ArgParser, known: Set<String>, usage: String) {
    val unknown = parser.options.keys.filter { it !in known } + parser.flags.filter { it !in known }
    if (unknown.isNotEmpty()) {
        throw DomainException("unknown option(s) --${unknown.joinToString(", --")}. usage: $usage")
    }
    if (parser.positional.isNotEmpty()) {
        throw DomainException("unexpected argument(s) '${parser.positional.joinToString(" ")}'. usage: $usage")
    }
}

/** add --date YYYY-MM-DD --amount N --category <name> [--note text] */
class AddCommand : Command {
    override val name = "add"
    override val usage = "add --date YYYY-MM-DD --amount N --category <name> [--note text]"

    override fun run(args: List<String>, ctx: AppContext): String {
        val parser = ArgParser(args)
        rejectUnrecognizedOptions(parser, setOf("date", "amount", "category", "note"), usage)
        val date = Input.parseDate(parser.requireOption("date", usage))
        val amount = Input.parseAmount(parser.requireOption("amount", usage))
        val category = Category.from(parser.requireOption("category", usage))
        val note = parser.option("note")
        val (book, ledger) = ctx.load()
        val expense = Expense(UUID.randomUUID().toString(), date, amount, category, note)
        book.add(expense)
        ctx.save(book, ledger)
        return "added: ${expense.date} ${money(expense.amount)} ${expense.category.display}" +
            (expense.note?.let { " ($it)" } ?: "")
    }
}

/** list [--month YYYY-MM] [--category name] */
class ListCommand : Command {
    override val name = "list"
    override val usage = "list [--month YYYY-MM] [--category <name>]"

    override fun run(args: List<String>, ctx: AppContext): String {
        val parser = ArgParser(args)
        rejectUnrecognizedOptions(parser, setOf("month", "category"), usage)
        val month = parser.option("month")?.let { Input.parseMonth(it) }
        val category = parser.option("category")?.let { Category.from(it) }
        val (book, _) = ctx.load()
        val items = book.filter(month, category)
        if (items.isEmpty()) return "(no expenses)"
        val header = fmt("%-12s %10s  %-14s %s", "date", "amount", "category", "note")
        val lines = items.map { e ->
            fmt("%-12s %10s  %-14s %s", e.date, money(e.amount), e.category.display, e.note ?: "")
        }
        return (listOf(header) + lines + listOf("total: ${money(items.sumOf { it.amount })}")).joinToString("\n")
    }
}

/** report [--month YYYY-MM] */
class ReportCommand : Command {
    override val name = "report"
    override val usage = "report [--month YYYY-MM]"

    override fun run(args: List<String>, ctx: AppContext): String {
        val parser = ArgParser(args)
        rejectUnrecognizedOptions(parser, setOf("month"), usage)
        val month = parser.option("month")?.let { Input.parseMonth(it) } ?: YearMonth.now()
        val (book, _) = ctx.load()
        val summary = book.monthlySummary(month)
        if (summary.byCategory.isEmpty()) return "no expenses in $month"
        val lines = summary.byCategory.entries
            .sortedByDescending { it.value }
            .map { (category, total) -> fmt("%-14s %10s", category.display, money(total)) }
        return "monthly report $month\n" + lines.joinToString("\n") +
            "\n" + "-".repeat(SEPARATOR_WIDTH) + fmt("\n%-14s %10s", "TOTAL", money(summary.grandTotal))
    }
}

/** top [--month YYYY-MM] [-n N] */
class TopCommand : Command {
    override val name = "top"
    override val usage = "top [--month YYYY-MM] [-n N]"

    override fun run(args: List<String>, ctx: AppContext): String {
        val parser = ArgParser(args)
        rejectUnrecognizedOptions(parser, setOf("month", "n"), usage)
        val month = parser.option("month")?.let { Input.parseMonth(it) } ?: YearMonth.now()
        val n = (parser.option("n") ?: "3").let {
            it.toIntOrNull()?.takeIf { v -> v > 0 }
                ?: throw DomainException("-n must be a positive integer, got '$it'")
        }
        val (book, _) = ctx.load()
        val top = book.topCategories(month, n)
        if (top.isEmpty()) return "no expenses in $month"
        return top.mapIndexed { i, (category, total) ->
            fmt("%d. %-14s %10s", i + 1, category.display, money(total))
        }.joinToString("\n")
    }
}

/** find <text> — case-insensitive substring search over notes. */
class FindCommand : Command {
    override val name = "find"
    override val usage = "find <text>"

    override fun run(args: List<String>, ctx: AppContext): String {
        if (args.any { it.startsWith("-") }) throw DomainException("find takes one plain argument. usage: $usage")
        val needle = args.singleOrNull()?.trim()
            ?: throw DomainException("expected exactly one search term. usage: $usage")
        val (book, _) = ctx.load()
        val hits = book.all.filter { e -> e.note?.contains(needle, ignoreCase = true) == true }
            .sortedWith(compareBy({ it.date }, { it.id }))
        if (hits.isEmpty()) return "(no matches for '$needle')"
        return hits.joinToString("\n") { e ->
            fmt("%-12s %10s  %-14s %s", e.date, money(e.amount), e.category.display, e.note)
        }
    }
}

/** categories [--prefix x] — trie-backed autocomplete over known category names. */
class CategoriesCommand : Command {
    override val name = "categories"
    override val usage = "categories [--prefix <text>]"

    override fun run(args: List<String>, ctx: AppContext): String {
        val parser = ArgParser(args)
        rejectUnrecognizedOptions(parser, setOf("prefix"), usage)
        val trie = CategoryTrie()
        Category.entries.forEach { trie.insert(it.display) }
        val prefix = parser.option("prefix") ?: ""
        val matches = trie.complete(prefix)
        return if (matches.isEmpty()) "(no categories start with '$prefix')" else matches.joinToString("\n")
    }
}

/** budget set --month YYYY-MM --category <name> --amount N  |  budget check [--month YYYY-MM] */
class BudgetCommand : Command {
    override val name = "budget"
    override val usage = "budget set --month YYYY-MM --category <name> --amount N | budget check [--month YYYY-MM]"

    override fun run(args: List<String>, ctx: AppContext): String {
        val (verb, rest) = args.firstOrNull()?.let { it to args.drop(1) }
            ?: throw DomainException("usage: $usage")
        val parser = ArgParser(rest)
        return when (verb) {
            "set" -> setBudget(parser, ctx)
            "check" -> checkBudget(parser, ctx)
            else -> throw DomainException("unknown budget action '$verb'. usage: $usage")
        }
    }

    private fun setBudget(parser: ArgParser, ctx: AppContext): String {
        rejectUnrecognizedOptions(parser, setOf("month", "category", "amount"), usage)
        val month = Input.parseMonth(parser.requireOption("month", usage))
        val category = Category.from(parser.requireOption("category", usage))
        val amount = Input.parseAmount(parser.requireOption("amount", usage))
        val (book, ledger) = ctx.load()
        ledger.budgets[ledger.budgetKey(month.toString(), category.display)] = amount.toPlainString()
        ctx.save(book, ledger)
        return "budget set: $month ${category.display} = ${money(amount)}/month"
    }

    private fun checkBudget(parser: ArgParser, ctx: AppContext): String {
        rejectUnrecognizedOptions(parser, setOf("month"), usage)
        val month = parser.option("month")?.let { Input.parseMonth(it) } ?: YearMonth.now()
        val (book, ledger) = ctx.load()
        val budgets = HashMap<Category, BigDecimal>()
        for ((key, raw) in ledger.budgets) {
            val (m, c) = key.split(":").let { it[0] to it[1] }
            if (m == month.toString()) budgets[Category.from(c)] = BigDecimal(raw)
        }
        if (budgets.isEmpty()) return "no budgets set for $month"
        val report = book.budgetReport(month, budgets)
        return report.joinToString("\n") { line ->
            fmt("%-14s spent %10s / budget %10s  %s",
                line.category.display, money(line.spent), money(line.budget), status(line))
        }
    }

    private fun status(line: BudgetLine): String = when (line.overBy.signum()) {
        1 -> "OVER by ${money(line.overBy)}"
        -1 -> "under by ${money(line.overBy.abs())}"
        else -> "exactly at budget"
    }
}
