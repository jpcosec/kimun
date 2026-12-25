(ns kimun.host.interface
  "What the platform gives: hashes, text normalization and segmentation, ids and lazy maps,
   together in the `host` value; who is calling, and how this process starts another."
  (:require [kimun.host.cache :as cache]
            [kimun.host.core :as impl]
            [kimun.host.caller :as caller]
            [kimun.host.default :as default]
            [kimun.host.launch :as launch]
            [kimun.host.hash :as hash]))

(defn algorithm "Delegates to `kimun.host.core/algorithm`; see the component interface." [& args] (apply impl/algorithm args))

(defn digest-str "Delegates to `kimun.host.core/digest-str`; see the component interface." [& args] (apply impl/digest-str args))

(defn graphemes "Delegates to `kimun.host.core/graphemes`; see the component interface." [& args] (apply impl/graphemes args))

(defn hasher "Delegates to `kimun.host.core/hasher`; see the component interface." [& args] (apply impl/hasher args))

(defn nfc "Delegates to `kimun.host.core/nfc`; see the component interface." [& args] (apply impl/nfc args))

(defn segmenter "Delegates to `kimun.host.core/segmenter`; see the component interface." [& args] (apply impl/segmenter args))

(defn text "Delegates to `kimun.host.core/text`; see the component interface." [& args] (apply impl/text args))

(def host "Delegates to `kimun.host.default/host`; see the component interface." default/host)

(defn sha256-hex "Delegates to `kimun.host.hash/sha256-hex`; see the component interface." [& args] (apply hash/sha256-hex args))

(defn sha256-str "Delegates to `kimun.host.hash/sha256-str`; see the component interface." [& args] (apply hash/sha256-str args))

(defn sha256-file "Delegates to `kimun.host.hash/sha256-file`; see the component interface." [& args] (apply hash/sha256-file args))

(defn utf8-bytes "Delegates to `kimun.host.hash/utf8-bytes`; see the component interface." [& args] (apply hash/utf8-bytes args))

(defn project-cache-dir "Delegates to `kimun.host.cache/project-cache-dir`; see the component interface." [root env kind] (cache/project-cache-dir root env kind))

(defn getenv "The variable `k` of the caller, or nil." [k] (caller/getenv k))

(defn env-map "Every variable of the caller." [] (caller/env-map))

(defn cwd "The working directory of the caller." [] (caller/cwd))

(defn call-with "Runs `f` with `env` and `dir` as the caller's." [env dir f] (caller/call-with env dir f))

(defn in-turn "Runs `f` holding the execution turn of `service`; without a service, just runs it." [service f] (caller/in-turn service f))

(defn off-turn "Runs `f`, which only waits, with the execution turn of `service` released." [service f] (caller/off-turn service f))

(defn launch-command
  "The command vector that runs `-main` of `main-ns` with `args` in a new process of
   this same runtime and classpath. On Babashka, `:config? true` prefers the `bb.edn`
   this process was started with over its classpath."
  ([main-ns args] (launch/command main-ns args))
  ([main-ns args opts] (launch/command main-ns args opts)))
