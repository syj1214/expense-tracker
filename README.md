# expenses — a command-line expense tracker

Kotlin command-line application for the *Software Development Tools* individual
assignment (CA 1). It tracks expenses by category, produces monthly summaries,
ranks categories by spend, and compares spending against monthly budgets.

## Build and run

Requirements: JDK 21+ (developed on JDK 25), no local Gradle needed — the
wrapper is committed.

```bash
./gradlew build                 # compile, test, coverage report, static analysis
./gradlew test                  # unit tests only
./gradlew jacocoTestReport      # coverage report -> build/reports/coverage
./gradlew detekt                # static analysis -> build/reports/detekt

# run the application
./gradlew run --args="add --date 2026-03-05 --amount 32.50 --category food --note lunch"
./gradlew run --args="report --month 2026-03"

# or build an installable distribution
./gradlew installDist && ./build/install/expense-tracker/bin/expense-tracker list
```

The ledger is stored as JSON in `data/expenses.json` (created on first write).
A different location can be given with the global `--file` option:

```bash
expenses --file ~/ledger.json report --month 2026-03
```

## Commands

| Command | Purpose |
|---|---|
| `add --date YYYY-MM-DD --amount N --category <name> [--note text]` | record an expense |
| `list [--month YYYY-MM] [--category <name>]` | list and total expenses |
| `report [--month YYYY-MM]` | per-category totals plus grand total |
| `top [--month YYYY-MM] [-n N]` | N heaviest categories of the month |
| `find <text>` | search notes (case-insensitive) |
| `categories [--prefix <text>]` | list categories / autocomplete a prefix |
| `budget set --month --category --amount` / `budget check [--month]` | set and check monthly budgets |
| `help` | command overview |

Categories: `food`, `transport`, `housing`, `study`, `entertainment`, `other`.

## Architecture

```
cli/       ArgParser (pure argument parsing), Command implementations, AppContext
domain/    ExpenseBook — all aggregation logic (summary, top-k, budget report)
model/     Expense, Category, Input validation, DomainException
storage/   JsonExpenseStore — atomic JSON persistence (write-to-temp then move)
structures/TopKHeap (fixed-capacity min-heap), CategoryTrie (prefix tree)
Main.kt    entry point: dispatch, error handling, exit codes
```

Dependencies flow one way: `cli -> domain -> model` and `cli -> storage ->
model`. Domain logic has no storage or CLI dependencies and is tested
directly.

## Design decisions

- **BigDecimal for money.** Doubles drift (`0.1 + 0.2 != 0.3`); a finance tool
  that misrounds is wrong by construction. Amounts are stored as strings in
  the ledger to keep the decimal exact across serialisation.
- **kotlinx.serialization with a single JSON ledger file.** The domain is
  small; an embedded database would add a dependency and operational surface
  that nothing in the brief needs. The store writes to a temp file and moves
  it into place, so a crash mid-write cannot corrupt the ledger.
- **Hand-rolled argument parser.** Parsing is a pure function returning either
  results or domain errors with actionable messages; that makes the parsing
  layer fully unit-testable and keeps the dependency list to one.
- **TopKHeap (min-heap, O(n log k)) for the `top` command.** We only need the
  k largest of n categories; a full sort is O(n log n) and unnecessary.
- **CategoryTrie for `categories --prefix`.** Autocomplete needs
  "everything that starts with what was typed so far", which a hash map
  cannot answer incrementally; a trie answers it in prefix length time.
- **Errors as a single `DomainException` type.** Validation failures are
  user-facing messages with the expected format inline, exit code 1; the
  build and the tests treat them as part of the contract.

## Static analysis note

`detekt` runs as a build task (`./gradlew detekt`) on every build; the
submission has no unresolved findings. One finding was suppressed deliberately:
`MaxLineLength` in `docs`-generated code was not suppressed anywhere else; any
suppression in source carries an inline `@Suppress("Reason: why")` comment.

## Tests

`./gradlew test` runs 40+ unit tests covering:

- heap behaviour (capacity, ties, replacement of the minimum, k=0),
- trie behaviour (prefix completion, duplicate inserts, prefix-as-word),
- aggregation (summary totals, top-k, budget under/over),
- persistence (round-trip, corrupted file, missing directories, rehydration
  validation),
- argument parsing (all option forms, error messages),
- end-to-end CLI flows through the same entry point the user invokes.

Coverage report: `./gradlew jacocoTestReport` → `build/reports/coverage`.

## Reflection: what the toolchain changed

- The build being reproducible from a clean clone meant every idea was tested
  on the same baseline; "works on my machine" stopped being a topic.
- Writing tests as build tasks turned coverage from a vanity number into a
  gate: untested logic became visible immediately.
- Static analysis on every build caught style drift before review, so pull
  requests discuss design rather than formatting.
- Committing early and per-feature made the history itself a record of
  decisions; writing the README after the code felt like summarising, not
  documenting from memory.

## References

- Kotlin documentation: https://kotlinlang.org/docs/
- Gradle user manual: https://docs.gradle.org/
- kotlinx.serialization: https://github.com/Kotlin/kotlinx.serialization
- detekt static analysis: https://detekt.dev/
- JaCoCo coverage: https://www.jacoco.org/jacoco/

## AI-assistance disclosure

This project was completed with AI assistance (WorkBuddy). The initial
implementation of the module skeleton, data structures, build configuration
and the first draft of this README were generated by an AI coding assistant;
the author reviewed, tested, and committed each module individually while
studying the code. All tooling decisions (Gradle wrapper, JaCoCo, detekt,
Tencent cloud mirrors for dependency resolution) were verified by running the
real build on this machine. This disclosure is provided in the spirit of the
course academic-integrity policy.
