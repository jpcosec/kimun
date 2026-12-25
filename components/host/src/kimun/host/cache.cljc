(ns kimun.host.cache
  "Where what kimun derives from a project is kept."
  (:require [babashka.fs :as fs]
            [kimun.host.caller :as caller]
            [kimun.host.hash :as hash]))

(defn- cache-home
  "The user's cache directory: `$XDG_CACHE_HOME` when absolute, else `~/.cache`. A
   caller that says neither that nor `HOME` gets the one of this process."
  [env]
  (let [of #(not-empty (or (get env %) (caller/getenv %)))
        said [(of "XDG_CACHE_HOME") (of "HOME")]
        [xdg home] (if (some identity said)
                     said
                     [(not-empty (System/getenv "XDG_CACHE_HOME")) (System/getenv "HOME")])]
    (if (and xdg (fs/absolute? xdg))
      (fs/path xdg)
      (fs/path (or home (System/getProperty "user.home")) ".cache"))))

(defn user-project-dir
  "The directory of its own the `kind` of the project at `root` has outside its tree,
   `<cache-home>/kimun/<kind>/<hash of the real root>`: one per real root, however
   it is named. `env` wins over the caller's variables."
  [root env kind]
  (str (fs/path (cache-home env) "kimun" kind
                (subs (hash/sha256-str (str (fs/canonicalize root))) 0 16))))

(defn project-cache-dir
  "Where the `kind` of the project at `root` is kept: `<root>/.kimun/<kind>` when the
   project has a `.kimun/`, else its `user-project-dir`, so that nothing creates
   `.kimun/` in it."
  [root env kind]
  (let [store (fs/path root ".kimun")]
    (if (fs/directory? store)
      (str (fs/path store kind))
      (user-project-dir root env kind))))
