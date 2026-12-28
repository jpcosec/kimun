(ns kimun.command.core
  "The commands of kimun: `run` takes argv, environment and working directory and
   returns the envelope. It knows no base: what only a base has (the SDK groups of
   its sessions, the command groups that need it) comes in the `base` argument."
  (:require [clojure.string :as str]
            [kimun.command.args :as args]
            [kimun.errors.interface.errors :as errors]
            [kimun.envelope.interface :as env]
            [kimun.surface.interface :as surface]))

(defn- lazy-call
  "Resolves `sym` lazily on demand and invokes it with `args`."
  [sym & call-args]
  (apply (requiring-resolve sym) call-args))

(defn sdk-of
  "The `:sdk` function of the sessions, from `sym`, the var a base names its SDK
   with; the var is loaded on first use."
  [sym]
  (fn [ctx] ((requiring-resolve sym) ctx)))

(def groups
  "First token → group dispatch `(fn [subcommand args opts ctx] envelope)`,
   where `args` are the positional tokens after the subcommand. Command
   namespaces are loaded lazily so `--help` and single commands avoid loading
   unrelated groups. The groups that need a base (`serve`, `mcp`,
   `resident`) are not here: the calling base adds them (`run`)."
  {"eval"     (fn [sub args opts ctx]
                (lazy-call 'kimun.session-command.interface/eval-command (if (some? sub) (vec (cons sub args)) (vec args)) opts ctx))
   "repl"     (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/repl-dispatch sub args opts ctx))
   "plugins"  (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/plugins-dispatch sub args opts ctx))
   "types"    (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/types-dispatch sub args opts ctx))
   "view"     (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/view-dispatch sub args opts ctx))
   "stores"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.stores/dispatch sub args opts ctx))
   "declare"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.declare/dispatch sub args opts ctx))
   "fields"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.fields/dispatch sub args opts ctx))
   "history"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.history/dispatch sub args opts ctx))
   "publications" (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.publications/dispatch sub args opts ctx))
   "edit"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.edit/dispatch sub args opts ctx))
   "sparql"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.sparql/dispatch sub args opts ctx))
   "graph"    (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.graph/dispatch sub args opts ctx))
   "search"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.search/dispatch sub args opts ctx))
   ;; the anchored evaluator's verbs (docs/v2/drafts/diseno-evaluador-anclado.md): `sub` is the
   ;; first symbol, so it is put back in front of the rest
   "related"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/related-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "rel"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/rel-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "common"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/common-cmd (vec (remove nil? (cons sub args))) opts ctx))
   ;; with no name it is the whole knowledge base, which the component of the diagnoses owns
   "check"    (fn [sub args opts ctx] (if (some? sub)
                                         (lazy-call 'kimun.command.commands.evaluate/check-cmd (vec (cons sub args)) opts ctx)
                                         (lazy-call 'kimun.doctor.interface/check-command opts ctx)))
   "next"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/next-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "anchors"  (fn [sub args opts ctx] ((lazy-call 'kimun.command.commands.evaluate/retired-cmd "anchors") args opts ctx))
   "anchor"   (fn [sub args opts ctx] ((lazy-call 'kimun.command.commands.evaluate/retired-cmd "anchor") args opts ctx))
   "derive"   (fn [sub args opts ctx] ((lazy-call 'kimun.command.commands.evaluate/retired-cmd "derive") args opts ctx))
   "grep"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.grep/dispatch sub args opts ctx))
   "models"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.models/dispatch sub args opts ctx))
   "vocab"    (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.vocab/dispatch sub args opts ctx))
   "languages" (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.languages/dispatch sub args opts ctx))
   "code"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.code/dispatch sub args opts ctx))
   "pkg"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.pkg/dispatch sub args opts ctx))
   "pod"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.pod/dispatch sub args opts ctx))
   "pdf"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.pdf/dispatch sub args opts ctx))
   "include"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.include/dispatch sub args opts ctx))
   "doctor"   (fn [sub args opts ctx] (lazy-call 'kimun.doctor.interface/doctor-command sub args opts ctx))
   "extract"  (fn [sub args opts ctx] (((requiring-resolve 'kimun.command.commands.direct/dispatcher) "extract") sub args opts ctx))
   "render"   (fn [sub args opts ctx] (((requiring-resolve 'kimun.command.commands.direct/dispatcher) "render") sub args opts ctx))
   "validate" (fn [sub args opts ctx] (((requiring-resolve 'kimun.command.commands.direct/dispatcher) "validate") sub args opts ctx))})

(def group-specs
  "The option spec of every group, defined in `kimun.surface.interface` so option
   parsing never requires loading all command namespaces."
  surface/group-specs)

(def usage
  "The first screen of the help: what `kimun`, `kimun help` and `--help` show."
  surface/usage)

(defn version-data
  "`{:version :kernel :bb :git}` of the running product (`kimun.surface.interface`)."
  []
  (surface/version-data))

(defn group-names
  "Every command group of `base`: the ones of `groups` and the ones `base` adds."
  [base]
  (keys (merge groups (:groups base))))

(defn- forms-help
  "The help of `help forms [WORD]`: the forms of eval the sessions of `sdk` offer, as text."
  [sdk cwd word]
  (let [catalog (get ((sdk-of sdk) {:root cwd :session-box (atom nil)}) 'sdk-catalog)]
    (lazy-call 'kimun.sdk.interface/catalog-text (if word (catalog word) (catalog)) word)))

(def ^:private starting-words
  "What one types looking for the command that starts a project."
  #{"init" "start" "setup" "new" "create" "bootstrap" "begin" "iniciar" "empezar"})

(defn- route [{:keys [args opts]} ctx argv groups]
  (let [[group sub] args]
    (cond
      (and (= "help" group) (= surface/forms-topic sub) (:sdk-var ctx))
      (env/ok "help" {:data {:usage (forms-help (:sdk-var ctx) (:cwd ctx) (get args 2))}})

      (or (empty? argv) (:help opts) (= "help" group))
      (env/ok "help" {:data {:usage (surface/help args)}})

      (or (:version opts) (= "version" group))
      (env/ok "version" {:data (version-data)})

      (contains? groups group)
      ((groups group) sub (vec (drop 2 args)) opts ctx)

      (and (string? group) (str/starts-with? (str/triml group) "("))
      (lazy-call 'kimun.session-command.interface/eval-command (vec args) opts ctx)

      :else
      (or (lazy-call 'kimun.session-command.interface/dispatch-governed group sub (vec (drop 2 args)) opts ctx)
          (env/failure :eval/not-available
                       (str "the evaluator surface (kimun " (str/join " " args) ") is not a known group or governed plugin; known groups: " (str/join ", " (sort (keys groups)))
                            (when (starting-words group)
                              ". There is no command to create a project: run `kimun help start`"))
                       {:tokens (vec args)}
                       6)))))

(defn- rewrite-pod-version
  "`--version` means this CLI's version everywhere except inside the `pod`
   group, where `pod install --version V` names the release to install from
   (docs/v2/06 pod group): rewrite it to `--pod-version` before parsing so
   the global boolean `--version` does not swallow it. Tokens after `--`
   are positional and pass through untouched."
  [argv]
  (if (not= "pod" (first argv))
    argv
    (loop [xs (seq argv) out [] sep? false]
      (if-not xs
        out
        (let [t (first xs)]
          (cond
            sep? (recur (next xs) (conj out t) true)
            (= "--" t) (recur (next xs) (conj out t) true)
            (= "--version" t) (recur (next xs) (conj out "--pod-version") false)
            (str/starts-with? t "--version=") (recur (next xs) (conj out (str "--pod-version=" (subs t 10))) false)
            :else (recur (next xs) (conj out t) false)))))))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting. Every error becomes a
   failure envelope through `kimun.errors.interface.errors/wrap`. `base` is what the
   calling base adds: `:sdk`, the symbol of the var with the SDK of its sessions,
   `:service`, what the process that runs the command shares with it (nil: none),
   and `:groups`, its own command groups (same shape as `groups`)."
  [argv env cwd base]
  (let [argv (rewrite-pod-version (vec argv))
        parsed (errors/wrap #(args/parse argv env group-specs))]
    (if (false? (:ok parsed))
      {:envelope parsed :fmt (surface/format-of argv)}
      (let [ctx {:env env :cwd cwd :sdk-var (:sdk base) :service (:service base)}
            envelope (env/collecting-notices
                      (fn [] (errors/wrap #(route (assoc-in parsed [:opts :sdk] (sdk-of (:sdk base)))
                                                  ctx argv (merge groups (:groups base))))))
            help? (= "help" (:command envelope))]
        {:envelope envelope
         :fmt (if help? "text" (get-in parsed [:opts :format]))
         :debug (boolean (get-in parsed [:opts :debug]))}))))
