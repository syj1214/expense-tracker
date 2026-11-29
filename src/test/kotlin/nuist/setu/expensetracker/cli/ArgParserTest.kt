package nuist.setu.expensetracker.cli

import nuist.setu.expensetracker.model.DomainException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ArgParserTest {

    @Test
    fun `parses positional arguments`() {
        val parser = ArgParser(listOf("find", "lunch"))
        assertEquals(listOf("find", "lunch"), parser.positional)
        assertTrue(parser.options.isEmpty())
        assertTrue(parser.flags.isEmpty())
    }

    @Test
    fun `parses key value and key=value forms`() {
        val parser = ArgParser(listOf("--date", "2026-03-05", "--amount=32.50"))
        assertEquals("2026-03-05", parser.option("date"))
        assertEquals("32.50", parser.option("amount"))
    }

    @Test
    fun `boolean flags are detected when no value follows`() {
        val parser = ArgParser(listOf("--all", "--limit", "5"))
        assertTrue(parser.flags.contains("all"))
        assertEquals("5", parser.option("limit"))
    }

    @Test
    fun `unknown shape errors are domain errors`() {
        assertFailsWith<DomainException> { ArgParser(listOf("--")).positional }
        assertFailsWith<DomainException> { ArgParser(listOf("-x")).positional }
        val e = assertFailsWith<DomainException> { ArgParser(listOf("-n")).positional }
        assertTrue(e.message!!.contains("needs a value"))
    }

    @Test
    fun `requireOption names the missing key and command`() {
        val e = assertFailsWith<DomainException> {
            ArgParser(listOf("--date", "2026-03-05")).requireOption("amount", "add ...")
        }
        assertTrue(e.message!!.contains("--amount"))
        assertTrue(e.message!!.contains("add ..."))
    }
}
