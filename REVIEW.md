# Review checklist

Review only the diff. Note problems in older code as a separate ticket.

## Blockers
- No secrets in code, tests, logs or commit messages.
- No `INTERNET` permission in the merged manifest.
- No ads, tracking, analytics, Firebase, or Play Services SDKs.
- No watermarks added to exported media.
- Tests pass, and every bug fix has a unit regression test, a Maestro E2E flow where applicable, and an entry in `docs/fix-log.md`.
- No `!!` in production code, no `GlobalScope`, no `runBlocking`, no bare `Log.d()` or `println()`.
- Text/icons on Trans Blue (`#55CDFC`) or Trans Pink (`#F7A8B8`) fills use Warm Dark (`#1F1B2E`).

## Known traps in this codebase
- Android `Media3` `CompositionPlayer` is experimental: verify multi-sequence/PIP behaviour on real hardware before relying on it blindly.
- All user-facing strings belong in `res/values/strings.xml`.
- `ktlint` checks trailing commas and 100-column line limits; run `ktlintCheck` before committing.

## Not worth flagging
- Style the linter does not enforce.
- Naming preferences outside `Kotlin coding standards & style specification.md`.
