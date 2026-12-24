(ns kimun.detector.heartbeat
  "The loop of observations of a resident detector: `started`, one `beat` or `error` per
   observation, `stopped`."
  (:require [kimun.detector.detector :as detector]
            [kimun.git.interface :as git]
            [kimun.seen.interface :as seen]))

(defn- beat-data
  "Computes one heartbeat observation from the resident `detector` (`tick!`)
   plus optional git change summary, keeping `stores sense` `:data` identical."
  [sdk detector root sdir full?]
  (let [t (detector/tick! detector {:full? full?})
        chg (seen/safe-git-changed sdk root sdir)]
    {:data (cond-> {:mode :once
                    :observed-at (:observed-at t)
                    :certainty (:certainty t)
                    :consequences (:consequences t)}
             (some? chg) (assoc :changed chg))
     :detector {:mode (:mode t)
                :ticks (:ticks t)
                :events (:events t)
                :actions (:actions t)}}))

(defn run-heartbeat!
  "Observes the project at `root` every `:interval-ms`, `:beats` times (nil: until the process
   is interrupted), handing each event map to `:emit!`. `:guard` runs one observation thunk and
   returns `{:value v}`, or `{:error e}` for the `error` event; `:turn` runs the opening of the
   detector. An interrupt ends the loop. Returns `{:beats :errors}`."
  [{:keys [sdk root sdir interval-ms beats full? emit! guard turn]
    :or {turn (fn [thunk] (thunk))}}]
  (let [detector-box (atom nil)
        stop (promise)
        done (promise)
        hook (Thread. (fn [] (deliver stop true) (deref done 2000 nil)))
        runtime (Runtime/getRuntime)]
    (.addShutdownHook runtime hook)
    (try
      (emit! {:event "started" :started-at (git/now-iso) :interval-ms interval-ms :beats beats})
      (let [det (turn #(detector/open-detector root {:tolerant? true :memory? true :sdk sdk}))]
        (reset! detector-box det)
        (loop [n 0 errors 0]
          (if (or (realized? stop) (and beats (>= n beats)))
            (do
              (emit! {:event "stopped" :stopped-at (git/now-iso) :beats n :errors errors :reason "completed"})
              {:beats n :errors errors})
            (let [{b :value err :error} (guard #(beat-data sdk det root sdir full?))
                  _ (emit! (if err
                             {:event "error" :beat (inc n) :at (git/now-iso) :error err}
                             {:event "beat"
                              :beat (inc n)
                              :at (git/now-iso)
                              :data (:data b)
                              :detector (:detector b)}))
                  errs' (if err (inc errors) errors)
                  n' (inc n)]
              (when-not (and beats (>= n' beats))
                (try (deref stop interval-ms false)
                     (catch InterruptedException _ (deliver stop true))))
              (recur n' errs')))))
      (finally
        (when-let [d @detector-box]
          (try (detector/close-detector! d) (catch Throwable _ nil)))
        (deliver done true)
        (try (.removeShutdownHook runtime hook) (catch IllegalStateException _ nil))))))
