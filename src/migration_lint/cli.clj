(ns migration-lint.cli
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [migration-lint.core :as core])
  (:gen-class))

(def usage
  (str "migration-lint - lint SQL migrations for unsafe schema changes\n\n"
       "Usage: clojure -M -m migration-lint.cli [OPTIONS] FILE...\n\n"
       "Options:\n"
       "  --format MODE      text or edn (default text)\n"
       "  --help             show this help\n\n"
       "Suppress a rule with a -- lint:ignore rule-name comment on the same or previous line.\n\n"
       "Exit codes: 0 clean, 1 lint errors, 2 usage or read error\n"))

(defn- parse-args [args]
  (loop [args args opts {:help false :format :text} files []]
    (if-let [arg (first args)]
      (cond
        (contains? #{"--help" "-h"} arg) (recur (rest args) (assoc opts :help true) files)
        (= "--format" arg) (if-let [v (second args)]
                             (if (contains? #{"text" "edn"} v)
                               (recur (drop 2 args) (assoc opts :format (keyword v)) files)
                               {:error (str "unknown format: " v)})
                             {:error "--format requires text or edn"})
        (str/starts-with? arg "--format=")
        (let [v (subs arg 9)]
          (if (contains? #{"text" "edn"} v)
            (recur (rest args) (assoc opts :format (keyword v)) files)
            {:error (str "unknown format: " v)}))
        (str/starts-with? arg "-") {:error (str "unknown option: " arg)}
        :else (recur (rest args) opts (conj files arg)))
      {:options opts :files files})))

(defn run
  "Run the CLI without exiting; returns {:output string :exit code}."
  [args]
  (let [parsed (parse-args args)]
    (cond
      (:error parsed) {:output (str "error: " (:error parsed) "\n" usage) :exit 2}
      (get-in parsed [:options :help]) {:output usage :exit 0}
      (empty? (:files parsed)) {:output (str "error: no migration files supplied\n" usage) :exit 2}
      :else
      (let [files (:files parsed)
            missing (remove #(.exists (io/file %)) files)]
        (if (seq missing)
          {:output (str "error: cannot read " (str/join ", " missing) "\n") :exit 2}
          (let [results (core/lint-files files)
                findings (mapcat :findings results)
                has-errors? (some #(= :error (:severity %)) findings)
                output (if (= :edn (get-in parsed [:options :format]))
                         (core/format-edn results)
                         (core/format-text results))]
            {:output output :exit (if has-errors? 1 0)}))))))

(defn -main [& args]
  (let [{:keys [output exit]} (run args)]
    (print output)
    (flush)
    (when (pos? exit) (System/exit exit))))
