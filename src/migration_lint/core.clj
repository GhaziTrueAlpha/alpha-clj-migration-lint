(ns migration-lint.core
  (:require [clojure.java.io :as io]))

(defn lint-sources
  "Return a lint result map for each {:file path :sql text} source."
  [sources]
  (mapv (fn [{:keys [file]}] {:file file :findings []}) sources))

(defn lint-files
  "Read migration files and return lint results in input order."
  [paths]
  (lint-sources (mapv (fn [path] {:file path :sql (slurp (io/file path))}) paths)))
