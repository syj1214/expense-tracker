package nuist.setu.expensetracker.cli

import nuist.setu.expensetracker.model.DomainException
import nuist.setu.expensetracker.runCommand
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** End-to-end tests: every case runs through the same [runCommand] entry point the user hits. */
class AppTest {

    private fun tempLedger(): java.nio.file.Path =
        Files.createTempFile("ledger-test", ".json")

    private fun run(vararg argv: String, ledger: java.nio.file.Path = tempLedger()) =
        runCommand(argv.toList(), ledger)

    @Test
    fun `add then list then report tracks one expense`() {
        val ledger = tempLedger()
        val added = runCommand(
            listOf("add", "--date", "2026-03-05", "--amount", "32.50", "--category", "food", "--note", "lunch"),
            ledger,
        )
        assertTrue(added.startsWith("added: 2026-03-05 32.50 food"))
        val listed = runCommand(listOf("list"), ledgerPath = ledger)
        assertTrue(listed.contains("2026-03-05"))
        assertTrue(listed.contains("lunch"))
        assertTrue(listed.contains("total: 32.50"))
        val report = runCommand(listOf("report", "--month", "2026-03"), ledgerPath = ledger)
        assertTrue(report.contains("TOTAL"))
        assertTrue(report.contains("32.50"))
    }

    @Test
    fun `data persists across separate invocations`() {
        val ledger = tempLedger()
        runCommand(listOf("add", "--date", "2026-04-01", "--amount", "10", "--category", "transport"), ledger)
        runCommand(listOf("add", "--date", "2026-04-02", "--amount", "5", "--category", "food"), ledger)
        val list = runCommand(listOf("list", "--month", "2026-04", "--category", "food"), ledgerPath = ledger)
        assertTrue(list.contains("2026-04-02"))
        assertTrue(!list.contains("2026-04-01"))
    }

    @Test
    fun `top ranks categories by monthly spend`() {
        val ledger = tempLedger()
        runCommand(listOf("add", "--date", "2026-03-01", "--amount", "50", "--category", "housing"), ledger)
        runCommand(listOf("add", "--date", "2026-03-02", "--amount", "30", "--category", "food"), ledger)
        runCommand(listOf("add", "--date", "2026-03-03", "--amount", "20", "--category", "transport"), ledger)
        val top = runCommand(listOf("top", "--month", "2026-03", "-n", "2"), ledgerPath = ledger)
        assertTrue(top.indexOf("housing") < top.indexOf("food"))
    }

    @Test
    fun `find searches notes case-insensitively`() {
        val ledger = tempLedger()
        runCommand(listOf("add", "--date", "2026-03-05", "--amount", "12", "--category", "food", "--note", "Team Lunch"), ledger)
        val found = runCommand(listOf("find", "lunch"), ledgerPath = ledger)
        assertTrue(found.contains("Team Lunch"))
        val none = runCommand(listOf("find", "dinner"), ledgerPath = ledger)
        assertTrue(none.contains("no matches"))
    }

    @Test
    fun `categories completes prefixes through the trie`() {
        val out = run("categories", "--prefix", "tr")
        assertEquals("transport", out)
        val all = run("categories")
        assertTrue(all.contains("food") && all.contains("entertainment"))
        assertTrue(run("categories", "--prefix", "z").contains("no categories"))
    }

    @Test
    fun `budget set then check reports over and under`() {
        val ledger = tempLedger()
        runCommand(listOf("add", "--date", "2026-03-01", "--amount", "60", "--category", "food"), ledger)
        runCommand(
            listOf("budget", "set", "--month", "2026-03", "--category", "food", "--amount", "50"),
            ledger,
        )
        val check = runCommand(listOf("budget", "check", "--month", "2026-03"), ledgerPath = ledger)
        assertTrue(check.contains("OVER by 10.00"))
        assertTrue(check.contains("spent"))
    }

    @Test
    fun `budget survives adding more expenses afterwards`() {
        val ledger = tempLedger()
        runCommand(listOf("budget", "set", "--month", "2026-03", "--category", "food", "--amount", "100"), ledger)
        runCommand(listOf("add", "--date", "2026-03-09", "--amount", "40", "--category", "food"), ledger)
        val check = runCommand(listOf("budget", "check", "--month", "2026-03"), ledgerPath = ledger)
        assertTrue(check.contains("40.00"))
        assertTrue(check.contains("under by 60.00"))
    }

    @Test
    fun `help lists every command`() {
        val help = run("help")
        listOf("add", "list", "report", "top", "find", "categories", "budget").forEach {
            assertTrue(help.contains(it), "help should mention '$it'")
        }
    }

    @Test
    fun `unknown command is a domain error`() {
        val e = assertFailsWith<DomainException> { run("frobnicate") }
        assertTrue(e.message!!.contains("unknown command"))
    }

    @Test
    fun `invalid inputs produce actionable domain errors`() {
        assertFailsWith<DomainException> {
            run("add", "--date", "2026-03-05", "--amount", "-3", "--category", "food")
        }
        assertFailsWith<DomainException> {
            run("add", "--date", "05/03/2026", "--amount", "3", "--category", "food")
        }
        assertFailsWith<DomainException> {
            run("add", "--date", "2026-03-05", "--amount", "3", "--category", "jewels")
        }
        val e = assertFailsWith<DomainException> {
            run("add", "--date", "2026-03-05", "--amount", "3")
        }
        assertTrue(e.message!!.contains("--category"))
    }

    @Test
    fun `unknown options are rejected`() {
        val e = assertFailsWith<DomainException> {
            run("list", "--colour", "red")
        }
        assertTrue(e.message!!.contains("unknown option"))
    }
}
