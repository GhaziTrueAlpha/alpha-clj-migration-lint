# SQL Migration Safety Lint

Schema migrations that lock tables or fail on existing rows usually pass code review and break in production. This Clojure CLI masks SQL comments and literals, checks migration statements for unsafe DDL patterns, and reports lock risks, duplicate version prefixes, and inline lint suppressions.

**Stack:** Clojure  
**Edition:** Public  
**Maintainer:** Alpha Insiders

## Features
- Masks line comments, nested block comments, quoted literals, and dollar-quoted bodies before matching rules
- Flags NOT NULL columns without defaults, non-concurrent indexes, destructive drops, type rewrites, and unvalidated constraints
- Detects CREATE INDEX CONCURRENTLY inside explicit transaction blocks and parse filename version collisions
- Supports inline lint ignore comments plus text and EDN reports with strict CI exit codes

## Quick start
```bash
clojure -M -m migration-lint.cli examples/migrations/001_create_invoices.sql examples/migrations/002_add_customer_email.sql examples/migrations/003_add_status_index.sql ; clojure -M:test -m migration-lint.core-test
```

## Project layout
- `CHANGELOG.md`
- `LICENSE`
- `README.md`
- `VERSION`
- `deps.edn`
- `docs/DEVLOG.md`
- `examples/migrations/001_create_invoices.sql`
- `examples/migrations/002_add_customer_email.sql`
- `examples/migrations/003_add_status_index.sql`
- `examples/migrations/004_rewrite_amounts.sql`
- `src/migration_lint/cli.clj`
- `src/migration_lint/core.clj`
- `test/migration_lint_test.clj`

## Versioning
This repository follows a versioned commit timeline: each commit in the history records a concrete milestone, starting from 0.1.0 up to v1.0.0. See `CHANGELOG.md` for the full release timeline.

## License
MIT © 2026 Alpha Insiders
