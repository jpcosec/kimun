(ns kimun.cli.main
  "Entry point of the `kimun` CLI (docs/v2/06 §1), a client: it answers `--help`, `--version`
   and `resident` by itself and forwards everything else to the service of the project
   (`help forms` too: the forms of eval are the ones of the SDK), printing what comes back. It
   runs no command of its own."
  (:require [kimun.cli.client :as client]
            [kimun.cli.lifecycle :as lifecycle]
            [kimun.cli.line :as line]
            [kimun.envelope.interface :as envelope]
            [kimun.out.interface.out :as out]
            [kimun.surface.interface :as surface]))

(defn answered-here
  "`{:envelope :fmt}` for a command line that needs no service (help, version and
   `resident`), else nil: one that does not stand goes to the service, which says why, and so
   does `help forms`."
  [argv env cwd]
  (let [{:keys [args opts bad]} (line/parse argv)
        [group sub] args
        fmt (get opts :format "json")]
    (cond
      (= "resident" group)
      {:envelope (if (seq bad)
                   (envelope/failure :cli/usage (first bad) {:group "resident"} 6)
                   (lifecycle/dispatch sub (vec (drop 2 args)) opts {:env env :cwd cwd}))
       :fmt (if (surface/formats fmt) fmt "json")}

      (seq bad) nil

      ;; the forms of eval are listed by who holds the SDK
      (and (= "help" group) (= surface/forms-topic sub)) nil

      (or (empty? argv) (:help opts) (= "help" group))
      {:envelope (envelope/ok "help" {:data {:usage (surface/help args)}}) :fmt "text"}

      ;; in `pod`, `--version V` names a release
      (or (and (:version opts) (not= "pod" group)) (= "version" group))
      {:envelope (envelope/ok "version" {:data (surface/version-data)}) :fmt fmt})))

(defn- finish!
  "Prints `:output` and `:err` of `{:output :err :exit}` and exits."
  [{:keys [output err exit streamed]}]
  (when (and (not streamed) (some? output))
    (println output)
    (flush))
  (when err
    (binding [*out* *err*]
      (print err)
      (flush)))
  (System/exit exit))

(defn -main
  "Answers `argv` here or through the service of the project, prints and exits with the code
   of the answer. What a stream command wrote was already printed as it arrived."
  [& argv]
  (let [env (into {} (System/getenv))
        cwd (System/getProperty "user.dir")]
    (if-let [{:keys [envelope fmt]} (answered-here argv env cwd)]
      (finish! {:output (when-not (:streamed (meta envelope)) (out/emit envelope fmt))
                :exit (envelope/exit-code envelope)})
      (finish! (client/forward argv env cwd)))))
