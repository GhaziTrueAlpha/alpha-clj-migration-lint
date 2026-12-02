# Changelog

All notable milestones for this project. Versions match the commit timeline.

## v0.1.0 — 2019-11-10

- Scaffold Clojure CLI runner and migration file discovery

## v0.2.0 — 2020-06-24

- Mask SQL comments and quoted literals while preserving line numbers

## v0.3.0 — 2020-07-02

- record Split masked SQL into statements with starting line numbers implementation notes in DEVLOG

## v0.4.0 — 2020-11-16

- Split masked SQL into statements with starting line numbers

## v0.5.0 — 2020-11-22

- tighten Flag ADD COLUMN NOT NULL statements that omit a DEFAULT implementation notes in DEVLOG

## v0.6.0 — 2021-03-28

- Flag ADD COLUMN NOT NULL statements that omit a DEFAULT

## v0.7.0 — 2022-04-14

- Detect non-concurrent index creation and destructive DROP COLUMN

## v0.8.0 — 2024-05-05

- Add ALTER TYPE and unvalidated constraint lock-risk rules

## v0.9.0 — 2024-05-13

- refine Detect duplicate numeric migration versions and unversioned files implementation notes in DEVLOG

## v0.10.0 — 2024-09-19

- Detect duplicate numeric migration versions and unversioned files

## v0.11.0 — 2025-09-10

- Add lint ignore comments and text or EDN report formats

## v0.12.0 — 2025-09-14

- outline Split multi-action ALTER TABLE statements at top-level commas implementation notes in DEVLOG

## v0.13.0 — 2025-09-26

- expand Split multi-action ALTER TABLE statements at top-level commas implementation notes in DEVLOG

## v0.14.0 — 2026-09-11

- Split multi-action ALTER TABLE statements at top-level commas

## v0.15.0 — 2026-09-14

- expand Detect CREATE INDEX CONCURRENTLY inside explicit transaction blocks implementation notes in DEVLOG

## v0.16.0 — 2026-10-16

- Detect CREATE INDEX CONCURRENTLY inside explicit transaction blocks

## v0.17.0 — 2026-11-17

- Add clojure.test suite for masking, rules, ignores, and versions

## v1.0.0 — 2026-12-02

- Finalize strict exit codes, CLI help, and end-to-end checks

## License

MIT © 2026 Alpha Insiders
