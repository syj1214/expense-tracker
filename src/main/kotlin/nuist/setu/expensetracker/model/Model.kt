package nuist.setu.expensetracker.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException

/** Thrown for any user-facing validation or domain error. The CLI catches it,
 * prints `error: <message>` and exits with a non-zero status. The optional
 * cause preserves the underlying failure for diagnostics. */
class DomainException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** Spending categories. Names are lowercase single words used directly on the command line. */
enum class Category(val display: String) {
    FOOD("food"),
    TRANSPORT("transport"),
    HOUSING("housing"),
    STUDY("study"),
    ENTERTAINMENT("entertainment"),
    OTHER("other");

    companion object {
        private val byDisplay = entries.associateBy { it.display }

        /** Parses a raw user token into a category, failing with a helpful message. */
        fun from(raw: String): Category =
            byDisplay[raw.trim().lowercase()]
                ?: throw DomainException(
                    "unknown category '$raw'. valid categories: ${entries.joinToString(", ") { it.display }}"
                )
    }
}

/** A single spending record. Amounts are [BigDecimal] to avoid floating point drift. */
data class Expense(
    val id: String,
    val date: LocalDate,
    val amount: BigDecimal,
    val category: Category,
    val note: String? = null,
)

/** Shared input-validation helpers used by the CLI layer. */
object Input {
    private val dateRegex = Regex("""\d{4}-\d{2}-\d{2}""")
    private val monthRegex = Regex("""\d{4}-\d{2}""")
    private val amountRegex = Regex("""\d+(\.\d{1,2})?""")

    fun parseDate(raw: String): LocalDate =
        try {
            if (!dateRegex.matches(raw)) throw DateTimeParseException("bad shape", raw, 0)
            LocalDate.parse(raw)
        } catch (e: DateTimeParseException) {
            throw DomainException("invalid date '$raw', expected ISO format YYYY-MM-DD, e.g. 2026-03-05")
        }

    fun parseMonth(raw: String): YearMonth =
        try {
            if (!monthRegex.matches(raw)) throw DateTimeParseException("bad shape", raw, 0)
            YearMonth.parse(raw)
        } catch (e: DateTimeParseException) {
            throw DomainException("invalid month '$raw', expected format YYYY-MM, e.g. 2026-03")
        }

    /** Parses a positive amount with at most two decimal places. */
    fun parseAmount(raw: String): BigDecimal {
        val trimmed = raw.trim()
        if (!amountRegex.matches(trimmed)) {
            throw DomainException(
                "invalid amount '$raw', expected a positive number " +
                    "with at most 2 decimals, e.g. 32.50"
            )
        }
        return BigDecimal(trimmed).setScale(2)
    }
}
