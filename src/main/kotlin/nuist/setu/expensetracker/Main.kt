package nuist.setu.expensetracker

import nuist.setu.expensetracker.cli.AddCommand
import nuist.setu.expensetracker.cli.AppContext
import nuist.setu.expensetracker.cli.BudgetCommand
import nuist.setu.expensetracker.cli.CategoriesCommand
import nuist.setu.expensetracker.cli.Command
import nuist.setu.expensetracker.cli.FindCommand
import nuist.setu.expensetracker.cli.ListCommand
import nuist.setu.expensetracker.cli.ReportCommand
import nuist.setu.expensetracker.cli.TopCommand
import nuist.setu.expensetracker.model.DomainException
import java.nio.file.Path
import kotlin.system.exitProcess

private val commands: Map<String, Command> = listOf(
    AddCommand(),
    ListCommand(),
    ReportCommand(),
    TopCommand(),
    FindCommand(),
    CategoriesCommand(),
    BudgetCommand(),
).associateBy { it.name }

fun helpText(): String = buildString {
    appendLine("expenses — command-line expense tracker")
    appendLine()
    appendLine("usage: expenses [--file <ledger.json>] <command> [options]")
    appendLine()
    appendLine("commands:")
    for (command in commands.values) appendLine("  ${command.usage}")
    appendLine()
    appendLine("categories: food, transport, housing, study, entertainment, other")
}

/**
 * Runs one command line against a ledger at [ledgerPath] and returns the text
 * to print. Pure in/out so it is directly unit-testable; [main] only wires it
 * to stdout/stderr and exit codes.
 */
/** Number of tokens for the --file global option: "--file", <path>, <command>. */
private const val FILE_OPTION_TOKENS = 3

fun runCommand(argv: List<String>, ledgerPath: Path = Path.of("data", "expenses.json")): String {
    if (argv.isEmpty() || argv.first() in setOf("help", "--help", "-h")) return helpText()

    val rest = if (argv.first() == "--file") {
        if (argv.size < FILE_OPTION_TOKENS) throw DomainException("--file needs a path argument")
        argv.drop(2)
    } else argv

    val command = commands[rest.first()]
        ?: throw DomainException("unknown command '${rest.first()}'. run 'expenses help' to list commands")
    return command.run(rest.drop(1), AppContext(ledgerPath))
}

fun main(args: Array<String>) {
    try {
        println(runCommand(args.toList()))
    } catch (e: DomainException) {
        System.err.println("error: ${e.message}")
        exitProcess(1)
    }
}
