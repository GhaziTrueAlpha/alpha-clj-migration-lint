(ns migration-lint.core
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(defn- dollar-tag
  "Return a dollar-quote tag starting at i, such as $tag$ or $$, or nil."
  [sql i n]
  (when (= \$ (.charAt sql i))
    (loop [j (inc i)]
      (cond
        (>= j n) nil
        (= \$ (.charAt sql j)) (subs sql i (inc j))
        (or (Character/isLetterOrDigit (.charAt sql j)) (= \_ (.charAt sql j))) (recur (inc j))
        :else nil))))

(defn mask-sql
  "Replace comments and quoted literal contents with spaces, preserving newlines."
  [sql]
  (let [n (.length sql)
        sb (StringBuilder.)]
    (loop [i 0 state :normal depth 0 tag nil]
      (if (>= i n)
        (.toString sb)
        (let [c (.charAt sql i)
              nxt (when (< (inc i) n) (.charAt sql (inc i)))]
          (cond
            (= state :normal)
            (cond
              (and (= c \-) (= nxt \-)) (do (.append sb \space) (recur (+ i 2) :line-comment depth nil))
              (and (= c \/) (= nxt \*)) (do (.append sb \space) (recur (+ i 2) :block-comment 1 nil))
              (= c \') (do (.append sb \') (recur (inc i) :single-quote depth nil))
              (= c \") (do (.append sb \") (recur (inc i) :double-quote depth nil))
              (= c \$) (if-let [found (dollar-tag sql i n)]
                         (do (.append sb \') (recur (+ i (.length found)) :dollar depth found))
                         (do (.append sb \$) (recur (inc i) state depth nil)))
              :else (do (.append sb c) (recur (inc i) state depth nil)))

            (= state :line-comment)
            (if (= c \newline)
              (do (.append sb \newline) (recur (inc i) :normal depth nil))
              (recur (inc i) state depth nil))

            (= state :block-comment)
            (cond
              (and (= c \/) (= nxt \*)) (recur (+ i 2) state (inc depth) nil)
              (and (= c \*) (= nxt \/)) (if (= depth 1)
                                          (do (.append sb \space) (recur (+ i 2) :normal 0 nil))
                                          (recur (+ i 2) state (dec depth) nil))
              (= c \newline) (do (.append sb \newline) (recur (inc i) state depth nil))
              :else (recur (inc i) state depth nil))

            (= state :single-quote)
            (cond
              (and (= c \') (= nxt \')) (recur (+ i 2) state depth nil)
              (= c \') (do (.append sb \') (recur (inc i) :normal depth nil))
              (= c \newline) (do (.append sb \newline) (recur (inc i) state depth nil))
              :else (recur (inc i) state depth nil))

            (= state :double-quote)
            (cond
              (and (= c \") (= nxt \")) (recur (+ i 2) state depth nil)
              (= c \") (do (.append sb \") (recur (inc i) :normal depth nil))
              (= c \newline) (do (.append sb \newline) (recur (inc i) state depth nil))
              :else (recur (inc i) state depth nil))

            :else
            (let [tag-length (.length tag)]
              (if (and (>= (- n i) tag-length) (= tag (subs sql i (+ i tag-length))))
                (do (.append sb \') (recur (+ i tag-length) :normal 0 nil))
                (if (= c \newline)
                  (do (.append sb \newline) (recur (inc i) state depth tag))
                  (recur (inc i) state depth tag))))))))))

(defn split-statements
  "Split masked SQL on semicolons outside literals and record the start line of each statement."
  [masked]
  (let [n (.length masked)]
    (loop [i 0 line 1 start nil sb (StringBuilder.) stmts []]
      (if (>= i n)
        (let [text (str/trim (.toString sb))]
          (if (and start (not (str/blank? text)))
            (conj stmts {:line start :sql text})
            stmts))
        (let [c (.charAt masked i)]
          (cond
            (= c \;)
            (let [text (str/trim (.toString sb))
                  stmts (if (and start (not (str/blank? text)))
                          (conj stmts {:line start :sql text})
                          stmts)]
              (recur (inc i) line nil (StringBuilder.) stmts))

            (= c \newline)
            (do (.append sb c) (recur (inc i) (inc line) start sb stmts))

            (and (nil? start) (not (Character/isWhitespace c)))
            (do (.append sb c) (recur (inc i) line line sb stmts))

            :else
            (do (.append sb c) (recur (inc i) line start sb stmts))))))))

(defn- normalize [sql]
  (-> sql (str/replace #"\s+" " ") str/upper-case str/trim))

(defn- finding [file line severity rule message]
  {:file file :line line :severity severity :rule rule :message message})

(defn top-level-parts
  "Split a statement on commas outside parentheses."
  [sql]
  (let [n (.length sql)]
    (loop [i 0 depth 0 sb (StringBuilder.) parts []]
      (if (>= i n)
        (conj parts (str/trim (.toString sb)))
        (let [c (.charAt sql i)]
          (cond
            (= c \() (do (.append sb c) (recur (inc i) (inc depth) sb parts))
            (= c \)) (do (.append sb c) (recur (inc i) (max 0 (dec depth)) sb parts))
            (and (= c \,) (zero? depth))
            (let [parts (conj parts (str/trim (.toString sb)))]
              (recur (inc i) depth (StringBuilder.) parts))
            :else (do (.append sb c) (recur (inc i) depth sb parts))))))))

(defn- add-column-part? [part]
  (and (re-find #"\bADD\b" part)
       (not (re-find #"\bADD\s+(?:CONSTRAINT|PRIMARY|UNIQUE|FOREIGN|CHECK|EXCLUDE)\b" part))
       (re-find #"\bADD\s+(?:COLUMN\s+)?[A-Z_][A-Z0-9_$]*\b" part)))

(defn- rule-findings [file {:keys [line sql]}]
  (let [norm (normalize sql)
        parts (map normalize (top-level-parts sql))
        add-parts (filter add-column-part? parts)
        not-null (for [part add-parts
                       :when (and (re-find #"\bNOT NULL\b" part)
                                  (not (re-find #"\bDEFAULT\b" part)))]
                   (finding file line :error "no-not-null-default"
                            "ADD COLUMN ... NOT NULL without DEFAULT fails or rewrites existing rows"))
        index (when (and (re-find #"^CREATE\s+(?:UNIQUE\s+)?INDEX\b" norm)
                         (not (str/includes? norm "CONCURRENTLY")))
                [(finding file line :warning "index-not-concurrently"
                          "CREATE INDEX takes a write lock; use CREATE INDEX CONCURRENTLY")])
        drop (when (re-find #"\bDROP\s+COLUMN\b" norm)
               [(finding file line :warning "drop-column"
                         "DROP COLUMN is destructive and breaks rolling deploys")])
        type (when (re-find #"\bALTER\s+COLUMN\s+\S+\s+(?:SET\s+DATA\s+)?TYPE\b" norm)
               [(finding file line :warning "type-rewrite"
                         "changing a column type may rewrite the table under an exclusive lock")])
        constraint (when (and (re-find #"\bADD\s+(?:CONSTRAINT\s+\S+\s+)?(?:CHECK|FOREIGN\s+KEY)\b" norm)
                              (not (str/includes? norm "NOT VALID")))
                     [(finding file line :warning "constraint-not-valid"
                               "add CHECK or FOREIGN KEY constraints with NOT VALID, then VALIDATE CONSTRAINT")])]
    (vec (concat not-null index drop type constraint))))

(defn- concurrent-index? [stmt]
  (let [norm (normalize (:sql stmt))]
    (and (re-find #"^CREATE\s+(?:UNIQUE\s+)?INDEX\b" norm)
         (str/includes? norm "CONCURRENTLY"))))

(defn- transaction-findings [file statements]
  (loop [stmts statements in-tx? false acc []]
    (if-let [{:keys [line sql] :as stmt} (first stmts)]
      (let [norm (normalize sql)
            begins? (re-find #"^(?:BEGIN|START\s+TRANSACTION)\b" norm)
            ends? (re-find #"^(?:COMMIT|END|ROLLBACK)\b" norm)]
        (cond
          (concurrent-index? stmt)
          (recur (rest stmts) in-tx?
                 (if in-tx?
                   (conj acc (finding file line :error "concurrent-in-transaction"
                                      "CREATE INDEX CONCURRENTLY cannot run inside a transaction block"))
                   acc))

          begins? (recur (rest stmts) true acc)
          ends? (recur (rest stmts) false acc)
          :else (recur (rest stmts) in-tx? acc)))
      acc)))

(defn parse-ignores
  "Return a map of 1-based line numbers to sets of ignored rule names."
  [sql]
  (reduce-kv
    (fn [m idx line]
      (if-let [[_ rules] (re-find #"(?i)--\s*lint:ignore\s+([a-z0-9_,\s-]+)" line)]
        (let [rs (->> (str/split (str/lower-case rules) #"[,\s]+")
                      (remove str/blank?)
                      set)]
          (assoc m (inc idx) rs))
        m))
    {}
    (vec (str/split-lines sql))))

(defn- suppressed? [ignores rule line]
  (let [rule (str/lower-case rule)]
    (or (contains? (get ignores line) rule)
        (contains? (get ignores (dec line)) rule))))

(defn lint-sql
  "Lint one SQL migration string and return {:file path :findings [...]}."
  [file sql]
  (let [statements (split-statements (mask-sql sql))
        ignores (parse-ignores sql)
        findings (->> (concat (mapcat #(rule-findings file %) statements)
                              (transaction-findings file statements))
                      (remove #(suppressed? ignores (:rule %) (:line %)))
                      (sort-by (juxt :line :rule))
                      vec)]
    {:file file :findings findings}))

(defn migration-version
  "Return the normalized numeric migration prefix from a path, or nil."
  [path]
  (let [base (last (str/split path #"[/\\]"))]
    (when-let [[_ version] (re-find #"^(\d+)[_-]" base)]
      (str/replace version #"^0+(?=\d)" ""))))

(defn lint-sources
  "Lint {:file path :sql text} sources and add duplicate or missing version findings."
  [sources]
  (let [results (mapv (fn [{:keys [file sql]}] (lint-sql file sql)) sources)
        grouped (->> sources
                     (map (fn [{:keys [file]}] [file (migration-version file)]))
                     (filter second)
                     (group-by second))
        names-for (fn [version] (->> (get grouped version) (map first) sort))]
    (mapv
      (fn [{:keys [file findings]}]
        (let [version (migration-version file)
              extra (cond
                      (nil? version)
                      [(finding file 1 :warning "unversioned-file"
                                "filename has no numeric migration prefix (expected like 001_name.sql)")]

                      (> (count (get grouped version)) 1)
                      [(finding file 1 :error "duplicate-version"
                                (str "duplicate migration version " version " shared by "
                                     (str/join ", " (names-for version))))]

                      :else [])]
          {:file file
           :findings (->> (concat findings extra) (sort-by (juxt :line :rule)) vec)}))
      results)))

(defn lint-files
  "Read migration files and return lint results in input order."
  [paths]
  (lint-sources (mapv (fn [path] {:file path :sql (slurp (io/file path))}) paths)))

(defn- findings-summary [results]
  (let [findings (mapcat :findings results)
        errors (count (filter #(= :error (:severity %)) findings))]
    {:errors errors :warnings (- (count findings) errors)}))

(defn format-text
  "Render findings as file:line diagnostics followed by a summary line."
  [results]
  (let [{:keys [errors warnings]} (findings-summary results)
        lines (for [{:keys [file line severity rule message]} (mapcat :findings results)]
                (str file ":" line ": " (name severity) " " rule ": " message))]
    (str (when (seq lines) (str (str/join "\n" lines) "\n"))
         "Summary: " (count results) " file(s), " errors " error(s), " warnings " warning(s)\n")))

(defn format-edn
  "Render results as an EDN map suitable for CI tooling."
  [results]
  (let [{:keys [errors warnings]} (findings-summary results)
        payload {:ok (zero? errors)
                 :errors errors
                 :warnings warnings
                 :files (mapv (fn [r] {:file (:file r) :findings (vec (:findings r))}) results)}]
    (str (pr-str payload) "\n")))
