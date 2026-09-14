# SQL Migration Safety Lint

> Schema migrations that lock tables or fail on existing rows usually pass code review and break in production. This Clojure CLI masks SQL comments and literals, checks migration statements for unsafe DDL patterns, and reports lock risks, duplicate version prefixes, and inline lint suppressions.

**Stack:** Clojure

**Status:** v0.15.0 development checkpoint (2026-09-14)

## Recent checkpoints
- v0.10.0 (2024-09-19): Detect duplicate numeric migration versions and unversioned files
- v0.11.0 (2025-09-10): Add lint ignore comments and text or EDN report formats
- v0.12.0 (2025-09-14): outline Split multi-action ALTER TABLE statements at top-level commas implementation notes in DEVLOG
- v0.13.0 (2025-09-26): expand Split multi-action ALTER TABLE statements at top-level commas implementation notes in DEVLOG
- v0.14.0 (2026-09-11): Split multi-action ALTER TABLE statements at top-level commas
- v0.15.0 (2026-09-14): expand Detect CREATE INDEX CONCURRENTLY inside explicit transaction blocks implementation notes in DEVLOG

## Next milestone
- v0.16.0: Detect CREATE INDEX CONCURRENTLY inside explicit transaction blocks
