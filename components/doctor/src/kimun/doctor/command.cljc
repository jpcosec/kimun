(ns kimun.doctor.command
  "The two diagnoses as commands. `kimun doctor` answers for the installation
   (`kimun.doctor.installation`) and exits with 7 when a component is missing or 5 when the
   local database cannot be written, never with 3. `kimun check` with no name answers for
   the knowledge base (`kimun.doctor.base`), its findings by part, and exits with 3 on an
   error, or with 7 when the installation lacks what a part needs. Each brings the text
   `--format text` prints (`:report`), also when it fails."
  (:require [clojure.string :as str]
            [kimun.doctor.base :as base]
            [kimun.doctor.installation :as installation]
            [kimun.envelope.interface :as env]
            [kimun.kernel.interface.err :as err]
            [kimun.proposition.interface :as props]))

(def spec
  "Options of `kimun check` with no name (merged by `kimun.surface.interface`)."
  {:strict {:desc "check: exit with 3 also when there are repairable findings" :coerce :boolean}
   :as-of {:ref "DATE" :desc "check, declare about, declare sharing: as it was on DATE, 2026-06-01 (the whole day, UTC) or an instant 2026-06-01T12:00:00Z: which statements were in force then (default: today)"}
   :only {:ref "SEVERITY" :desc "check: only the findings of one severity: expected, repairable, or error"}
   :full {:desc "Inspect every node/anchor without scope filtering (stores sense, health, heartbeat); check: one finding per case" :coerce :boolean}})

(defn- with-report
  "`data` with its text last, as an answer is read."
  [data text]
  (apply array-map (concat (mapcat identity data) [:report text])))

(defn- finding-lines
  "The lines of finding `f`: its severity and code, where, what, and what repairs it."
  [{:keys [severity code doc detail repair]}]
  (cond-> [(str "  " (format "%-10s" (name severity)) " " code (when doc (str "  " doc)))
           (str "             " detail)]
    repair (conj (str "             repair: " repair))))

;; ---------------------------------------------------------------------------
;; kimun doctor: the installation

(defn- installation-report
  "The text of the diagnosis `rep` of the installation."
  [{:keys [root verdict components findings]}]
  (str/join
   "\n"
   (concat
    [(str "kimun doctor — the installation, seen from " root)
     "It looks at kimun itself and at whether a project is here. It does not read what the project says: `kimun check` does."
     ""]
    (mapcat (fn [{:keys [component state detail repair]}]
              (cond-> [(str "  " (format "%-9s" component) " " (format "%-9s" state) " " detail)]
                repair (conj (str "                      repair: " repair))))
            components)
    (when (seq findings)
      (cons "" (cons "left in the store:" (mapcat finding-lines findings))))
    [""
     (case verdict
       "complete" (str "the installation is complete"
                       (if (some #(and (= "project" (:component %)) (= "absent" (:state %))) components)
                         "; there is no project here"
                         "; a project is here: `kimun check` says how its knowledge base is"))
       "incomplete" (str "the installation is incomplete: "
                         (str/join ", " (map :component (filter #(= "missing" (:state %)) components)))
                         " missing")
       "store" "the installation is complete but the local database cannot be written")])))

(defn doctor
  "Runs `kimun doctor`: no subcommand, no arguments and none of the options of the
   findings of the base, which name `kimun check`."
  [sub args opts {:keys [cwd] :as ctx}]
  (let [moved (seq (concat (when (#{"run" "check"} sub) [(str "doctor " sub)])
                           (for [k [:strict :only :full] :when (contains? opts k)] (str "--" (name k)))))]
    (cond
      moved
      (err/raise :cli/usage
                 (str "`kimun doctor` diagnoses the installation and has no " (str/join ", " moved)
                      ": the findings of the knowledge base are `kimun check [--strict] [--full] [--only SEVERITY]`")
                 {:group "doctor" :moved (vec moved) :replacement "kimun check"})

      (or (some? sub) (seq args))
      (err/raise :cli/usage "`kimun doctor` takes no arguments"
                 {:group "doctor" :args (vec (remove nil? (cons sub args)))})))
  (let [rep (installation/diagnose (or cwd ".") {:env (:env ctx) :service (:service ctx) :pod-opts (:pod-opts ctx)})
        data (with-report rep (installation-report rep))
        named (fn [state] (str/join ", " (map :component (filter #(= state (:state %)) (:components rep)))))]
    (case (:verdict rep)
      "incomplete" (env/failure :doctor/incomplete
                                (str "the installation is incomplete: " (named "missing") " missing")
                                data 7)
      "store" (env/failure :doctor/store "the local database cannot be written" data 5)
      (env/ok "doctor" {:data data}))))

;; ---------------------------------------------------------------------------
;; kimun check: the knowledge base

(defn- base-report
  "The text of the diagnosis `rep` of the knowledge base: its findings by part."
  [{:keys [root project? verdict summary findings unchecked not-in-force links-excluded]}]
  (let [{:keys [error repairable expected]} summary]
    (str/join
     "\n"
     (concat
      [(str "kimun check — the knowledge base of " root)
       "It looks at what the project says. It does not look at the installation: `kimun doctor` does."]
      (when-not project?
        ["There are no declarations here (no kimun/*.clj): `kimun doctor` says whether this is a project."])
      (mapcat (fn [[part question]]
                (let [fs (filter #(= part (:part %)) findings)
                      lacking (filter #(= part (:part %)) unchecked)]
                  (concat
                   ["" (str (name part) " — " question)]
                   (for [{:keys [why see]} lacking]
                     (str "  not checked: " why ". The installation lacks it: `" see "`"))
                   (mapcat finding-lines fs)
                   (when (and (= :backing part) (pos? (or links-excluded 0)))
                     [(str "  " links-excluded " document(s) left out of the link review by :exclude of kimun.include.edn")])
                   (when (and (empty? fs) (empty? lacking)) ["  nothing found"])
                   ;; what the rules did not count, said where the rules are: never in silence
                   (when (= :rules part)
                     (map #(str "  " %) (props/left-out-lines not-in-force))))))
              base/parts)
      [""
       (str (case verdict
              "ok" "nothing to attend to"
              "repairable" "nothing is wrong that kimun cannot repair"
              "error" "there are errors")
            ": " error " error(s), " repairable " repairable, " expected " expected"
            (when (seq unchecked) (str "; " (count unchecked) " part(s) not checked")))]))))

(defn check
  "Runs `kimun check` with no name `[--strict] [--full] [--only expected|repairable|error]
   [--as-of DATE]`: the whole knowledge base. `--context` belongs to `check NAME`. The rules
   leave out the statements not in force on DATE (today without it); the answer says which
   under `:not-in-force` and in its text. The `[[links]]` of a document a `:exclude` glob of
   kimun.include.edn claims are not judged; `:links-excluded` says how many were left out."
  [opts {:keys [cwd]}]
  (when (contains? opts :context)
    (err/raise :cli/usage
               (str "`kimun check --context C` needs a name: `kimun check NAME --context C` judges one term"
                    " under the rules of C. With no name, check looks at the whole base, every rule with"
                    " the facts of all contexts together")
               {:group "check" :option :context}))
  (let [rep (base/check (or cwd ".") (cond-> {}
                                       (:sdk opts) (assoc :sdk (:sdk opts))
                                       (:only opts) (assoc :only (:only opts))
                                       (:as-of opts) (assoc :as-of (:as-of opts))
                                       (:full opts) (assoc :full true)))
        data (with-report rep (base-report rep))
        {:keys [error repairable groups]} (:summary rep)]
    (cond
      (or (pos? error) (and (:strict opts) (pos? repairable)))
      (env/failure :check/failed
                   (str "kimun check found " error " error(s)"
                        (when (:error groups) (str " from " (:error groups) " cause(s)"))
                        " and " repairable " repairable issue(s)")
                   data
                   3)

      (seq (:unchecked rep))
      (env/failure :check/unavailable
                   (str "the " (str/join ", " (map (comp name :part) (:unchecked rep)))
                        " of the base could not be checked, the installation lacks what they need: run `kimun doctor`")
                   data
                   7)

      :else (env/ok "check" {:data data}))))
