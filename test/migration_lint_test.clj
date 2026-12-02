(ns migration-lint.core-test
  (:require [clojure.test :refer [deftest is run-tests]]
            [migration-lint.core :as core]
            [migration-lint.cli :as cli])
  (:gen-class))

(defn- rules [findings] (set (map :rule findings)))

(defn- lint-one [sql]
  (:findings (core/lint-sql "001_test.sql" sql)))

(deftest masking-and-splitting
  (let [sql (str "SELECT 'DROP COLUMN'; -- CREATE INDEX nope\n"
                 "/* DROP COLUMN /* nested */ still */\n"
                 "ALTER TABLE t ADD COLUMN a text NOT NULL;\n")
        masked (core/mask-sql sql)
        stmts (core/split-statements masked)]
    (is (not (re-find #"DROP COLUMN" masked)))
    (is (= 2 (count stmts)))
    (is (= [1 3] (mapv :line stmts)))
    (is (re-find #"ALTER TABLE" (:sql (second stmts))))))

(deftest not-null-default-and-comma-actions
  (is (= #{"no-not-null-default"}
         (rules (lint-one "ALTER TABLE t ADD COLUMN a text NOT NULL;"))))
  (is (empty? (lint-one "ALTER TABLE t ADD COLUMN a text NOT NULL DEFAULT '';")))
  (let [stmt "ALTER TABLE t ADD COLUMN a numeric(10, 2) NOT NULL, ADD COLUMN b text NOT NULL DEFAULT 'x', ADD COLUMN c text;"
        findings (lint-one stmt)]
    (is (= 1 (count (filter #(= "no-not-null-default" (:rule %)) findings))))))

(deftest index-drop-type-and-constraint-rules
  (let [sql (str "CREATE INDEX idx ON t (a);\n"
                 "ALTER TABLE t DROP COLUMN old_col;\n"
                 "ALTER TABLE t ALTER COLUMN c TYPE bigint;\n"
                 "ALTER TABLE t ADD CONSTRAINT ck CHECK (c > 0);\n")
        findings (lint-one sql)]
    (is (= #{"index-not-concurrently" "drop-column" "type-rewrite" "constraint-not-valid"}
           (rules findings)))
    (is (= [1 2 3 4] (mapv :line findings)))
    (is (empty? (lint-one "CREATE INDEX CONCURRENTLY idx ON t (a);")))
    (is (empty? (lint-one "ALTER TABLE t ADD CONSTRAINT ck CHECK (c > 0) NOT VALID;")))))

(deftest concurrent-index-transaction-scan
  (is (contains? (rules (lint-one "BEGIN;\nCREATE INDEX CONCURRENTLY idx ON t (a);\nCOMMIT;"))
                 "concurrent-in-transaction"))
  (is (empty? (lint-one "BEGIN;\nCOMMIT;\nCREATE INDEX CONCURRENTLY idx ON t (a);")))
  (is (empty? (lint-one "CREATE INDEX CONCURRENTLY idx ON t (a);"))))

(deftest ignore-comments
  (is (empty? (lint-one "-- lint:ignore index-not-concurrently\nCREATE INDEX idx ON t (a);")))
  (is (empty? (lint-one "CREATE INDEX idx ON t (a); -- lint:ignore index-not-concurrently")))
  (is (contains? (rules (lint-one "-- lint:ignore drop-column\nCREATE INDEX idx ON t (a);"))
                 "index-not-concurrently")))

(deftest version-collisions-and-unversioned-files
  (let [results (core/lint-sources
                  [{:file "db/001_init.sql" :sql "CREATE TABLE a (id int);"}
                   {:file "db/1_second.sql" :sql "CREATE TABLE b (id int);"}
                   {:file "db/init.sql" :sql "CREATE TABLE c (id int);"}])
        by-file (into {} (map (juxt :file :findings) results))]
    (is (contains? (rules (get by-file "db/001_init.sql")) "duplicate-version"))
    (is (contains? (rules (get by-file "db/1_second.sql")) "duplicate-version"))
    (is (contains? (rules (get by-file "db/init.sql")) "unversioned-file"))
    (is (= "1" (core/migration-version "db/001_init.sql")))))

(deftest example-migrations
  (is (empty? (:findings (core/lint-files ["examples/migrations/001_create_invoices.sql"]))))
  (is (empty? (:findings (core/lint-files ["examples/migrations/002_add_customer_email.sql"]))))
  (is (= #{"index-not-concurrently" "constraint-not-valid"}
         (rules (:findings (core/lint-files ["examples/migrations/003_add_status_index.sql"]))))))

(deftest cli-exit-codes-and-formats
  (let [file "examples/migrations/003_add_status_index.sql"
        text (cli/run [file])
        strict (cli/run ["--strict" file])
        edn (cli/run ["--format" "edn" file])]
    (is (= 0 (:exit text)))
    (is (re-find #"warning index-not-concurrently" (:output text)))
    (is (= 1 (:exit strict)))
    (is (= 0 (:exit edn)))
    (is (re-find #":ok true" (:output edn)))
    (is (re-find #":warnings 2" (:output edn)))
    (is (= 2 (:exit (cli/run []))))
    (is (= 2 (:exit (cli/run ["--bogus"]))))
    (is (= 2 (:exit (cli/run ["--format" "xml" file]))))))

(defn -main [& _]
  (let [{:keys [fail error]} (run-tests 'migration-lint.core-test)]
    (when (pos? (+ fail error))
      (System/exit 1))))
