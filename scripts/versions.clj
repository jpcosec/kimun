;; Versions of kimun's direct dependencies: declared once in versions.edn, written into
;; every manifest that repeats them.
;;
;;   bb versions check      offline; exits 1 when a manifest disagrees with versions.edn
;;                          (run by `bb lint`)
;;   bb versions sync       writes versions.edn into the manifests and regenerates the
;;                          locks of the ecosystems that changed
;;   bb versions outdated   asks each registry for its latest stable release; exits 1
;;                          when something is behind and not listed in :held
(ns versions
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.string :as str]))

(def root (str (fs/parent (fs/parent (fs/absolutize *file*)))))

(defn- path [& parts] (str (apply fs/path root parts)))

(defn declared
  "The contents of versions.edn."
  []
  (edn/read-string (slurp (path "versions.edn"))))

(defn- quote-re [s] (java.util.regex.Pattern/quote s))

(defn- replace-one
  "`text` with the single match of `re` (groups: prefix, old value, suffix) given
   `value`; raises when `re` does not match, so a manifest that changed shape is not
   silently skipped."
  [text re value what]
  (let [m (re-matcher re text)]
    (when-not (.find m)
      (throw (ex-info (str "versions: no match for " what) {:what what :re (str re)})))
    (str (subs text 0 (.start m)) (.group m 1) value (.group m 3) (subs text (.end m)))))

;; Each target: {:file rel :render (fn [text decl] new-text) :lock {...}}.

(defn- bb-edn [text d]
  (replace-one text #"(:min-bb-version \")([^\"]+)(\")" (get-in d [:babashka :version]) "bb.edn :min-bb-version"))

(defn- release-edn [text d]
  (reduce (fn [t [platform sha]]
            (replace-one t (re-pattern (str "(" (quote-re (str platform)) "\\s+\")([0-9a-f]{64})(\")"))
                         sha (str "release.edn :sha256 " platform)))
          (replace-one text #"(:bb \")([^\"]+)(\")" (get-in d [:babashka :version]) "release.edn :bb")
          (get-in d [:babashka :sha256])))

(defn- datalevin-port [text d]
  (replace-one text #"(\(def pod-version\s+\"[^\"]*\"\s+\")([^\"]+)(\"\))" (:datalevin-pod d)
               "datalevin.cljc pod-version"))

(defn- deps-edn
  "Renders a deps.edn: every `coord {:mvn/version \"…\"}` in it takes its version from
   `:maven`; a coordinate versions.edn does not declare is an error."
  [file]
  (fn [text d]
    (str/replace text #"([\w.\-]+/[\w.\-]+)(\s+\{:mvn/version \")([^\"]+)(\")"
                 (fn [[_ coord pre _ post]]
                   (let [v (get-in d [:maven (symbol coord)])]
                     (when-not v
                       (throw (ex-info (str "versions: " file " uses " coord ", which versions.edn does not declare")
                                       {:file file :coord coord})))
                     (str coord pre v post))))))

(defn- deps-edn-files
  "Every deps.edn of the workspace, relative to `root`."
  []
  (sort (map #(str (fs/relativize root %))
             (cons (path "deps.edn")
                   (mapcat #(fs/glob (path %) "*/deps.edn") ["components" "bases" "projects"])))))

(defn- cargo-toml [dir]
  (fn [text d]
    (reduce (fn [t [crate v]]
              (let [q (quote-re crate)]
                (if (re-find (re-pattern (str "(?m)^" q "\\s*=\\s*\\{")) t)
                  (replace-one t (re-pattern (str "(?m)(^" q "\\s*=\\s*\\{[^}\\n]*version\\s*=\\s*\")([^\"]+)(\")"))
                               v (str dir "/Cargo.toml " crate))
                  (replace-one t (re-pattern (str "(?m)(^" q "\\s*=\\s*\")([^\"]+)(\")"))
                               v (str dir "/Cargo.toml " crate)))))
            text (get-in d [:cargo dir]))))

(defn- requirements-txt [dir]
  (fn [text d]
    (reduce (fn [t [pkg v]]
              (replace-one t (re-pattern (str "(?m)(^" (quote-re pkg) "==)([^\\s#]+)()"))
                           v (str dir "/requirements.txt " pkg)))
            text (get-in d [:pip dir]))))

(defn- package-json [dir]
  (fn [text d]
    (let [sections (get-in d [:npm dir])
          current (json/parse-string text)]
      (doseq [[section deps] sections
              :let [have (set (keys (get current (name section))))
                    want (set (keys deps))]
              :when (not= have want)]
        (throw (ex-info (str "versions: " dir "/package.json " (name section)
                             " lists other packages than versions.edn (add/remove them in versions.edn first)")
                        {:only-in-package (sort (remove want have)) :only-in-versions (sort (remove have want))})))
      (reduce (fn [t [section deps]]
                (reduce (fn [t2 [pkg v]]
                          ;; The key is unique in package.json: a package is in one section.
                          (replace-one t2 (re-pattern (str "(\"" (quote-re pkg) "\":\\s*\")([^\"]+)(\")"))
                                       v (str dir "/package.json " pkg)))
                        t deps))
              text sections))))

(defn targets
  "Every manifest derived from versions.edn `d`, with the lock regeneration of each."
  [d]
  (concat
   [{:file "bb.edn" :render bb-edn}
    {:file "release.edn" :render release-edn}
    {:file "components/datalevin/src/kimun/datalevin/core.cljc" :render datalevin-port}]
   (for [f (deps-edn-files)] {:file f :render (deps-edn f)})
   (for [dir (keys (:cargo d))]
     {:file (str dir "/Cargo.toml") :render (cargo-toml dir)
      ;; Resolves the lock for the new requirements without upgrading the rest.
      :lock {:dir dir :cmd ["cargo" "metadata" "--format-version" "1" "--quiet"]}})
   (for [dir (keys (:pip d))]
     {:file (str dir "/requirements.txt") :render (requirements-txt dir)
      :lock {:dir dir :cmd ["uv" "pip" "compile" "requirements.txt" "-o" "requirements.lock" "--quiet"]}})
   (for [dir (keys (:npm d))]
     {:file (str dir "/package.json") :render (package-json dir)
      :lock {:dir dir :cmd ["npm" "install" "--no-audit" "--no-fund"]}})))

(defn drift
  "`[{:file :expected}]` of the manifests whose text differs from what versions.edn says."
  [d]
  (vec (for [{:keys [file render] :as tg} (targets d)
             :let [text (slurp (path file))
                   expected (render text d)]
             :when (not= text expected)]
         (assoc tg :expected expected))))

(defn- changed-lines [a b]
  (let [la (str/split-lines a) lb (str/split-lines b)]
    (for [[x y] (map vector la lb) :when (not= x y)] (str "    - " (str/trim x) "\n    + " (str/trim y)))))

(defn check []
  (let [ds (drift (declared))]
    (if (empty? ds)
      (println "versions ok: every manifest matches versions.edn")
      (do (println "versions: these manifests disagree with versions.edn (run `bb versions sync`):")
          (doseq [{:keys [file expected]} ds]
            (println " " file)
            (doseq [l (changed-lines (slurp (path file)) expected)] (println l)))
          (System/exit 1)))))

(defn sync! []
  (let [ds (drift (declared))]
    (doseq [{:keys [file expected lock]} ds]
      (spit (path file) expected)
      (println "wrote" file)
      (when lock
        (println "  lock:" (str/join " " (:cmd lock)))
        (let [r @(p/process (:cmd lock) {:dir (path (:dir lock)) :out :string :err :string})]
          (when-not (zero? (:exit r))
            (println (:err r))
            (System/exit 1)))))
    (when (empty? ds) (println "nothing to sync: every manifest matches versions.edn"))))

;; outdated

(defn- http-get [url]
  (let [r @(p/process ["curl" "-sfL" "-A" "kimun-versions" url] {:out :string :err :string})]
    (when (zero? (:exit r)) (:out r))))

(defn- stable? [v] (re-matches #"\d+(\.\d+)*" v))

(defn- vkey [v] (mapv parse-long (str/split v #"\.")))

(defn- newest [vs] (last (sort-by vkey (filter stable? vs))))

(defn- latest-github-release [repo]
  (some-> (http-get (str "https://api.github.com/repos/" repo "/releases/latest"))
          (json/parse-string true) :tag_name (str/replace #"^v" "")))

(defn- latest-pod-registry [coord]
  (some->> (http-get (str "https://api.github.com/repos/babashka/pod-registry/contents/manifests/" coord))
           json/parse-string (map #(get % "name")) newest))

(defn- latest-maven [coord]
  (let [[g a] (str/split (str coord) #"/")]
    (some->> (http-get (str "https://repo1.maven.org/maven2/" (str/replace g "." "/") "/" a "/maven-metadata.xml"))
             (re-seq #"<version>([^<]+)</version>") (map second) newest)))

(defn- latest-crate [crate]
  (some-> (http-get (str "https://crates.io/api/v1/crates/" crate)) (json/parse-string true) :crate :max_stable_version))

(defn- latest-pypi [pkg]
  (some-> (http-get (str "https://pypi.org/pypi/" pkg "/json")) (json/parse-string true) :info :version))

(defn- latest-npm [pkg]
  (some-> (http-get (str "https://registry.npmjs.org/" (str/replace pkg "/" "%2F") "/latest"))
          (json/parse-string true) :version))

(defn- base-version [spec] (str/replace spec #"^[\^~=<>]+" ""))

(defn- current?
  "True when `spec` (a version or a ^/~/= range) already names `latest`: equal, or a
   shorter prefix of it (Cargo's \"0.27\" admits 0.27.2)."
  [spec latest]
  (let [b (base-version spec)]
    (or (= b latest) (str/starts-with? latest (str b ".")))))

(defn- held-reason [held name]
  (or (get held name)
      (some (fn [[k why]] (when (and (str/ends-with? k "/*") (str/starts-with? name (subs k 0 (dec (count k))))) why))
            held)))

(defn rows
  "`[{:name :declared :latest}]` for every entry of versions.edn `d`."
  [d]
  (concat
   [{:name "babashka" :declared (get-in d [:babashka :version]) :latest (latest-github-release "babashka/babashka")}
    {:name "datalevin-pod" :declared (:datalevin-pod d) :latest (latest-pod-registry "huahaiy/datalevin")
     :upstream (latest-github-release "datalevin/datalevin")}]
   (for [[coord v] (:maven d)] {:name (str coord) :declared v :latest (latest-maven coord)})
   (for [[_ crates] (:cargo d) [c v] crates] {:name c :declared v :latest (latest-crate c)})
   (for [[_ pkgs] (:pip d) [pkg v] pkgs] {:name pkg :declared v :latest (latest-pypi pkg)})
   (for [[_ sections] (:npm d) [_ deps] sections [pkg v] deps] {:name pkg :declared v :latest (latest-npm pkg)})))

(defn outdated []
  (let [d (declared)
        rs (vec (pmap identity (rows d)))
        behind (remove #(or (nil? (:latest %)) (current? (:declared %) (:latest %))) rs)
        unknown (filter #(nil? (:latest %)) rs)
        unexplained (remove #(held-reason (:held d) (:name %)) behind)]
    (doseq [{:keys [name declared latest upstream]} behind]
      (println (format "  %-32s %-12s -> %-10s %s" name declared latest
                       (if-let [why (held-reason (:held d) name)] (str "held: " why) "")))
      (when (and upstream (not= upstream latest)) (println (format "  %-32s upstream release %s" "" upstream))))
    (doseq [{:keys [name declared upstream]} rs
            :when (and upstream (not= upstream declared))]
      (println (format "  %-32s %-12s    upstream has %s (not installable yet: %s)" name declared upstream
                       (or (held-reason (:held d) name) "no reason recorded"))))
    (doseq [{:keys [name]} unknown] (println "  " name ": registry did not answer"))
    (println (format "%d entries, %d behind (%d held with a reason), %d unknown"
                     (count rs) (count behind) (- (count behind) (count unexplained)) (count unknown)))
    (when (seq unexplained) (System/exit 1))))

(defn -main [& args]
  (case (first args)
    "check" (check)
    "sync" (sync!)
    "outdated" (outdated)
    (do (println "usage: bb versions check|sync|outdated") (System/exit 2))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
