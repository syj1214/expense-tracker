package nuist.setu.expensetracker.storage

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nuist.setu.expensetracker.model.Category
import nuist.setu.expensetracker.model.DomainException
import nuist.setu.expensetracker.model.Expense
import nuist.setu.expensetracker.model.Input
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** One persisted expense. Amount and date are strings to keep exact decimal and ISO semantics. */
@Serializable
data class ExpenseDto(
    val id: String,
    val date: String,
    val amount: String,
    val category: String,
    val note: String? = null,
)

/**
 * The whole ledger on disk. Budgets are keyed by "YYYY-MM:category".
 * Keeping a single file keeps the persistence layer simple and transactional.
 */
@Serializable
data class LedgerDto(
    val expenses: MutableList<ExpenseDto> = mutableListOf(),
    val budgets: MutableMap<String, String> = mutableMapOf(),
) {
    fun budgetKey(month: String, category: String): String = "$month:$category"
}

/** Rehydrates a persisted record, validating every field the same way the CLI does. */
fun ExpenseDto.expense(): Expense = Expense(
    id = id,
    date = Input.parseDate(date),
    amount = Input.parseAmount(amount),
    category = Category.from(category),
    note = note,
)

/**
 * JSON file store. Writes are atomic-ish: the new content goes to a temp file
 * in the same directory which then replaces the target, so a crash mid-write
 * cannot corrupt the ledger.
 */
class JsonExpenseStore(private val path: Path) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun load(): LedgerDto =
        if (!Files.exists(path)) {
            LedgerDto()
        } else {
            val text = Files.readString(path, StandardCharsets.UTF_8)
            if (text.isBlank()) LedgerDto() else decode(text)
        }

    private fun decode(text: String): LedgerDto =
        try {
            json.decodeFromString<LedgerDto>(text)
        } catch (e: SerializationException) {
            throw DomainException("cannot read ledger at $path: ${e.message}", e)
        }

    fun save(ledger: LedgerDto) {
        val parent = path.toAbsolutePath().parent
        if (parent != null) Files.createDirectories(parent)
        val tmp = path.resolveSibling(path.fileName.toString() + ".tmp")
        Files.writeString(
            tmp,
            json.encodeToString(ledger),
            StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
        )
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
