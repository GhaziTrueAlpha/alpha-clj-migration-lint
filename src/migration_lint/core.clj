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

(defn lint-sources
  "Return a lint result map for each {:file path :sql text} source."
  [sources]
  (mapv (fn [{:keys [file]}] {:file file :findings []}) sources))

(defn lint-files
  "Read migration files and return lint results in input order."
  [paths]
  (lint-sources (mapv (fn [path] {:file path :sql (slurp (io/file path))}) paths)))
