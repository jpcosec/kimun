(ns kimun.cli.line
  "The little the client reads of a command line: its group and the few options that change
   how it talks to the service. The options of each group are data of `kimun.surface.interface`; the
   command line itself is judged by the commands, in the service."
  (:require [clojure.string :as str]
            [kimun.surface.interface :as surface]))

(def ^:private specs
  "Every option by its key."
  (merge surface/group-specs surface/global-specs))

(def ^:private aliases
  "Short name → key of the options that have one."
  (into {} (for [[k v] specs :when (:alias v)] [(name (:alias v)) k])))

(defn- option-of
  "`[key inline-value]` when token `t` names an option (`--k`, `--k=v`, `-a`), else nil."
  [t]
  (cond
    (str/starts-with? t "--") (let [[k v] (str/split (subs t 2) #"=" 2)]
                                [(keyword k) v])
    (re-matches #"-[A-Za-z]" t) [(get aliases (subs t 1) (keyword (subs t 1))) nil]))

(defn parse
  "`argv` as `{:args [positionals] :opts {key value} :bad [reasons]}`: a flag is true and any
   other option takes the next token; `:bad` says why the line does not stand (an unknown
   option, a missing value, a format that does not exist)."
  [argv]
  (loop [xs (seq argv), args [], opts {}, bad []]
    (if-not xs
      {:args args
       :opts opts
       :bad (cond-> bad
              (and (contains? opts :format) (not (surface/formats (:format opts))))
              (conj (str "no such format: " (:format opts))))}
      (let [t (first xs)
            [k v] (option-of t)
            spec (get specs k)]
        (cond
          (= "--" t) (recur nil (into args (next xs)) opts bad)
          (nil? k) (recur (next xs) (conj args t) opts bad)
          (nil? spec) (recur (next xs) args opts (conj bad (str "unknown option " t)))
          (= :boolean (:coerce spec)) (recur (next xs) args (assoc opts k (not= "false" v)) bad)
          v (recur (next xs) args (assoc opts k v) bad)
          (and (next xs) (not (option-of (second xs))))
          (recur (nnext xs) args (assoc opts k (second xs)) bad)
          :else (recur (next xs) args opts (conj bad (str "option " t " needs a value"))))))))
