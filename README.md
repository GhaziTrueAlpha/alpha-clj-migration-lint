# SQL Migration Safety Lint

> Schema migrations that lock tables or fail on existing rows usually pass code review and break in production. This Clojure CLI masks SQL comments and literals, checks migration statements for unsafe DDL patterns, and reports lock risks, duplicate version prefixes, and inline lint suppressions.

**Stack:** Clojure

**Status:** v0.9.0 development checkpoint (2024-05-13)

## Recent checkpoints
- v0.4.0 (2020-11-16): Split masked SQL into statements with starting line numbers
- v0.5.0 (2020-11-22): tighten Flag ADD COLUMN NOT NULL statements that omit a DEFAULT implementation notes in DEVLOG
- v0.6.0 (2021-03-28): Flag ADD COLUMN NOT NULL statements that omit a DEFAULT
- v0.7.0 (2022-04-14): Detect non-concurrent index creation and destructive DROP COLUMN
- v0.8.0 (2024-05-05): Add ALTER TYPE and unvalidated constraint lock-risk rules
- v0.9.0 (2024-05-13): refine Detect duplicate numeric migration versions and unversioned files implementation notes in DEVLOG

## Next milestone
- v0.10.0: Detect duplicate numeric migration versions and unversioned files
