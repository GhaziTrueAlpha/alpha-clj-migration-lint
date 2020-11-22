# SQL Migration Safety Lint

> Schema migrations that lock tables or fail on existing rows usually pass code review and break in production. This Clojure CLI masks SQL comments and literals, checks migration statements for unsafe DDL patterns, and reports lock risks, duplicate version prefixes, and inline lint suppressions.

**Stack:** Clojure

**Status:** v0.5.0 development checkpoint (2020-11-22)

## Recent checkpoints
- v0.1.0 (2019-11-10): Scaffold Clojure CLI runner and migration file discovery
- v0.2.0 (2020-06-24): Mask SQL comments and quoted literals while preserving line numbers
- v0.3.0 (2020-07-02): record Split masked SQL into statements with starting line numbers implementation notes in DEVLOG
- v0.4.0 (2020-11-16): Split masked SQL into statements with starting line numbers
- v0.5.0 (2020-11-22): tighten Flag ADD COLUMN NOT NULL statements that omit a DEFAULT implementation notes in DEVLOG

## Next milestone
- v0.6.0: Flag ADD COLUMN NOT NULL statements that omit a DEFAULT
