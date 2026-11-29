package nuist.setu.expensetracker.cli

import nuist.setu.expensetracker.model.DomainException

/**
 * A tiny argument parser for `--key value`, `--key=value` and `--flag` forms.
 * Hand-rolled on purpose: it keeps parsing a pure, fully testable function
 * with no third-party behaviour to negotiate, and its failures are domain
 * errors with actionable messages.
 */
class ArgParser(args: List<String>) {

    val positional: List<String>
    val options: Map<String, String>
    val flags: Set<String>

    init {
        val positionals = ArrayList<String>()
        val opts = LinkedHashMap<String, String>()
        val flagSet = LinkedHashSet<String>()
        var i = 0
        while (i < args.size) {
            val token = args[i]
            when {
                token.startsWith("--") && '=' in token -> {
                    val key = token.substring(2, token.indexOf('='))
                    if (key.isEmpty()) throw DomainException("malformed option '$token'")
                    opts[key] = token.substring(token.indexOf('=') + 1)
                    i++
                }
                token.startsWith("--") -> {
                    val key = token.substring(2)
                    if (key.isEmpty()) throw DomainException("malformed option '$token'")
                    val next = args.getOrNull(i + 1)
                    if (next == null || next.startsWith("--")) {
                        flagSet.add(key)
                        i++
                    } else {
                        opts[key] = next
                        i += 2
                    }
                }
                token.startsWith("-") && token.length > 1 -> {
                    val next = args.getOrNull(i + 1)
                    if (next == null || next.startsWith("-")) {
                        throw DomainException("option '$token' needs a value, e.g. $token 3")
                    }
                    opts[token.substring(1)] = next
                    i += 2
                }
                else -> {
                    positionals.add(token)
                    i++
                }
            }
        }
        positional = positionals
        options = opts
        flags = flagSet
    }

    fun option(key: String): String? = options[key]

    /** Returns [key]'s value or throws, naming the command in the message. */
    fun requireOption(key: String, command: String): String =
        option(key) ?: throw DomainException("missing required option --$key. usage: $command")
}
