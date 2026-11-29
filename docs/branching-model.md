# Branching model

This repository uses a lightweight trunk-based model:

- `main` always builds and passes tests. Every change reaches it through a
  pull request, never by direct push.
- Each feature or fix gets a short-lived branch named `feature/<what>` or
  `fix/<what>`, merged into `main` with a pull request (at least four feature
  branches are required by the brief).
- Commit messages are written as a narrative of the work: one logical change
  per commit, imperative subject line, body explaining *why* when it is not
  obvious.

Why this model: the project is small and single-developer, so a heavy
GitFlow-style setup would add ceremony without benefit. Trunk-based with PR
merges keeps history linear and reviewable while still demonstrating branch,
merge and review workflow — which is exactly what the toolchain part of the
assessment looks for.
