(ns kimun.command.commands.languages
  "The `kimun languages` command: runs the battery of formal languages
   (`kimun.language-battery.interface.battery`) and answers its table. It brings its own
   cases, so it reads nothing of the project it is run in."
  (:require [clojure.string :as str]
            [kimun.envelope.interface :as env]
            [kimun.language-battery.interface.battery :as battery]))

(defn- plain
  "`s` in lower case without what is not a letter or a digit: how a language is recognized."
  [s]
  (str/replace (str/lower-case (str s)) #"[^a-z0-9]" ""))

(defn- named
  "The language of `known` that `word` names: its name in any case, with or without its
   spaces, or its first word (`owl` for OWL RL); nil when none."
  [known word]
  (let [w (plain word)]
    (first (filter #(or (= w (plain %)) (= w (plain (first (str/split % #" "))))) known))))

(def spec
  "Options of the `languages` group: none of its own."
  {})

(defn dispatch
  "Runs `kimun languages [LANGUAGE…]`: the whole battery, or only the languages named. The
   answer is `{:rows :summary :levels :oracles :report …}`; `--format text` prints `:report`.
   A failed row is an answer, not an error: the command exits 0 whenever the battery ran."
  [sub args _opts _ctx]
  (let [asked (vec (remove nil? (cons sub args)))
        known (battery/language-names)
        unknown (first (remove #(named known %) asked))]
    (if unknown
      (env/failure :cli/usage
                   (str "the battery has no language `" unknown "`; it has: " (str/join ", " known))
                   {:group "languages" :subcommand unknown :known known}
                   6)
      (let [answer (battery/run {:languages (mapv #(named known %) asked)})]
        (env/ok "languages" {:data (assoc answer :report (battery/text answer))})))))
