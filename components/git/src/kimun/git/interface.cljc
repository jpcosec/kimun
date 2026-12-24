(ns kimun.git.interface
  "What git knows of a repo: its files, commits and changes, the pointer to the last commit
   looked at (`.kimun/seen.edn`) and who writes and when."
  (:require [kimun.git.author :as author]
            [kimun.git.core :as impl]
            [kimun.git.pointer :as pointer]))

(defn blob-hashes "Delegates to `kimun.git.core/blob-hashes`; see the component interface." [& args] (apply impl/blob-hashes args))

(defn changed-since "Delegates to `kimun.git.core/changed-since`; see the component interface." [& args] (apply impl/changed-since args))

(defn ignored-paths "Delegates to `kimun.git.core/ignored-paths`; see the component interface." [& args] (apply impl/ignored-paths args))

(defn list-files "Delegates to `kimun.git.core/list-files`; see the component interface." [& args] (apply impl/list-files args))

(defn repo-head "Delegates to `kimun.git.core/repo-head`; see the component interface." [& args] (apply impl/repo-head args))

(defn repo-root "Delegates to `kimun.git.core/repo-root`; see the component interface." [& args] (apply impl/repo-root args))

(defn resolve-commit "Delegates to `kimun.git.core/resolve-commit`; see the component interface." [& args] (apply impl/resolve-commit args))

(defn run "Delegates to `kimun.git.core/run`; see the component interface." [& args] (apply impl/run args))

(defn show "Delegates to `kimun.git.core/show`; see the component interface." [& args] (apply impl/show args))

(defn user-name "Delegates to `kimun.git.core/user-name`; see the component interface." [& args] (apply impl/user-name args))

(defn raw "Delegates to `kimun.git.pointer/raw`; see the component interface." [& args] (apply pointer/raw args))

(defn read-pointer "Delegates to `kimun.git.pointer/read-pointer`; see the component interface." [& args] (apply pointer/read-pointer args))

(defn write-pointer! "Delegates to `kimun.git.pointer/write-pointer!`; see the component interface." [& args] (apply pointer/write-pointer! args))

(defn now-iso "Delegates to `kimun.git.author/now-iso`; see the component interface." [& args] (apply author/now-iso args))

(defn resolve-author "Delegates to `kimun.git.author/resolve-author`; see the component interface." [& args] (apply author/resolve-author args))

(defn sdk-author "Delegates to `kimun.git.author/sdk-author`; see the component interface." [& args] (apply author/sdk-author args))
