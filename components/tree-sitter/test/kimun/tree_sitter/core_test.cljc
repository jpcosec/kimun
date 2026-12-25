(ns kimun.tree-sitter.core-test
  "The supported pod lookup and install (docs/v2/08 §4, docs/v2/18 §5): the
   order `$KIMUN_POD` → user cache → checkout dev build → bundle `lib/`, the
   missing-pod message naming every place looked, and `install-pod!` against
   a local fake release (no network: the fetch is injected or served from a
   release dir), including its verification failures."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.tree-sitter.interface :as ts]
            [kimun.tree-sitter.core :as core]
            [kimun.test-util.interface :as ktu]))

(defn- touch!
  "Creates the file at `path` (with content) and returns its path."
  [path content]
  (fs/create-dirs (fs/parent path))
  (spit (str path) content)
  (str path))

(defn- raised-type
  "The `:type` of the ExceptionInfo `f` raises, or nil when it does not."
  [f]
  (try (f) nil
       (catch #?(:clj clojure.lang.ExceptionInfo :cljs :default) e
         (:type (ex-data e)))))

(deftest lookup-order-is-env-cache-dev-bundle
  (let [root (ktu/temp-dir "pod-lookup-")
        home (str (fs/path root "home"))
        repo (str (fs/path root "repo"))
        bbdir (str (fs/path root "bundle" "bin"))
        exe "pod-kimun-treesitter"
        env-pod (touch! (fs/path root "env" exe) "env")
        cache-pod (touch! (ts/cache-pod-path {:home home :version "9.9.9" :platform "linux-amd64"}) "cache")
        dev-pod (touch! (fs/path repo "pods" "treesitter" "target" "release" exe) "dev")
        bundle-pod (touch! (fs/path root "bundle" "lib" exe) "bundle")
        _bb (touch! (fs/path bbdir "bb") "bb")
        base {:home home :root repo :bb (str (fs/path bbdir "bb"))
              :version "9.9.9" :platform "linux-amd64"}]
    (testing "every candidate exists: the environment wins, and the order is env, cache, dev, bundle"
      (let [r (ts/resolved-pod (assoc base :env {"KIMUN_POD" env-pod}))]
        (is (= env-pod (:path r)))
        (is (= :env (:source r)))
        (is (= [:env :cache :dev :bundle] (mapv :source (:candidates r))))
        (is (every? :exists? (:candidates r)))))
    (testing "without KIMUN_POD the user cache wins over dev and bundle"
      (let [r (ts/resolved-pod (assoc base :env {}))]
        (is (= cache-pod (:path r)))
        (is (= :cache (:source r)))))
    (testing "without a cached pod the checkout dev build wins over the bundle"
      (fs/delete cache-pod)
      (let [r (ts/resolved-pod (assoc base :env {}))]
        (is (= dev-pod (:path r)))
        (is (= :dev (:source r)))))
    (testing "without a dev build the bundle lib/ is the last resort"
      (fs/delete dev-pod)
      (let [r (ts/resolved-pod (assoc base :env {}))]
        (is (= bundle-pod (:path r)))
        (is (= :bundle (:source r)))))
    (testing "with nothing installed nothing resolves, but every place is still named"
      (fs/delete bundle-pod)
      (let [r (ts/resolved-pod (assoc base :env {"KIMUN_POD" (str (fs/path root "nowhere" exe))}))]
        (is (nil? (:path r)))
        (is (false? (:found? r)))
        (is (= [:env :cache :dev :bundle] (mapv :source (:candidates r))))))))

(deftest missing-pod-names-every-place-and-the-install-command
  (let [opts {:env {"KIMUN_POD" "/nowhere/env-pod"}
              :home (ktu/temp-dir "pod-home-")
              :root (ktu/temp-dir "pod-repo-")
              :bb "/nowhere/bin/bb"
              :version "9.9.9" :platform "linux-amd64"}
        msg (ts/missing-pod-message opts)
        data (ts/unavailable-data opts)]
    (doseq [needle ["/nowhere/env-pod"
                    (ts/cache-pod-path opts)
                    "pods/treesitter/target/release/pod-kimun-treesitter"
                    "/nowhere/lib/pod-kimun-treesitter"
                    "kimun pod install"
                    "KIMUN_POD"]]
      (is (str/includes? msg needle) (str "the message names " needle)))
    (is (= [:env :cache :dev :bundle] (mapv :source (:looked data))))
    (is (str/includes? (:hint data) "kimun pod install"))))

(defn- fake-release
  "A local fake GitHub release in a temp dir: the bundle tarball of `version`
   for `platform` carrying a fake pod and a MANIFEST.edn, plus SHA256SUMS.
   Options corrupt one piece each: `:sums` `:manifest-sha` `:pod-sha`
   `:with-pod?` `:with-manifest?`."
  [{:keys [version platform pod-content sums manifest-sha with-pod? with-manifest?]
    :or {version "9.9.9" platform "linux-amd64" pod-content "fake pod binary\n"
         with-pod? true with-manifest? true}}]
  (let [exe (if (str/starts-with? platform "windows") "pod-kimun-treesitter.exe" "pod-kimun-treesitter")
        work (ktu/temp-dir "pod-fake-")
        bundle-name (str "kimun-" version "-" platform)
        bundle-dir (fs/path work "src" bundle-name)
        lib (fs/path bundle-dir "lib")
        pod (fs/path lib exe)]
    (fs/create-dirs lib)
    (when with-pod? (touch! pod pod-content))
    (when with-manifest?
      (spit (str (fs/path bundle-dir "MANIFEST.edn"))
            (pr-str {:version version :platform (keyword platform)
                     :pod (when with-pod?
                            {:bin exe :sha256 (or manifest-sha (:sha256 (meta pod-content)) (host/sha256-file pod))
                             :origin :local-build :pinned false :smoked false})})))
    (let [rel (fs/path work "release")
          archive-name (str bundle-name (if (str/starts-with? platform "windows") ".zip" ".tar.gz"))
          archive (fs/path rel archive-name)]
      (fs/create-dirs rel)
      (if (str/ends-with? archive-name ".zip")
        (fs/zip archive [(str bundle-dir)] {:root (str (fs/path work "src"))})
        (process/shell "tar" "-czf" (str archive) "-C" (str (fs/path work "src")) bundle-name))
      (spit (str (fs/path rel "SHA256SUMS"))
            (str (or sums (host/sha256-file archive)) "  " archive-name "\n"))
      {:release-dir (str rel) :archive-name archive-name :pod-content pod-content :exe exe})))

(deftest install-from-a-local-fake-release
  (let [home (ktu/temp-dir "pod-install-home-")
        {:keys [release-dir exe]} (fake-release {})]
    (testing "the pod lands in the versioned cache, byte for byte, executable"
      (let [r (ts/install-pod! {:version "9.9.9" :platform "linux-amd64"
                                :home home :release-dir release-dir})
            dest (ts/cache-pod-path {:home home :version "9.9.9" :platform "linux-amd64"})]
        (is (= dest (:path r)))
        (is (= "9.9.9" (:version r)))
        (is (= "fake pod binary\n" (slurp dest)))
        (is (= (host/sha256-file dest) (:sha256 r)))
        (is (fs/executable? dest))))
    (testing "and the lookup then resolves it from the cache"
      (is (= (ts/cache-pod-path {:home home :version "9.9.9" :platform "linux-amd64"})
             (core/pod-file {:env {} :home home :version "9.9.9" :platform "linux-amd64"
                           :root (str (fs/path home "no-repo")) :bb nil}))))))

(deftest install-with-an-injected-fetcher
  (let [home (ktu/temp-dir "pod-install-home-")
        {:keys [release-dir]} (fake-release {})
        fetched (atom [])]
    (ts/install-pod! {:version "9.9.9" :platform "linux-amd64" :home home
                      :fetcher (fn [asset dest]
                                 (swap! fetched conj asset)
                                 (fs/create-dirs (fs/parent dest))
                                 (fs/copy (fs/path release-dir asset) dest {:replace-existing true}))})
    (is (= ["kimun-9.9.9-linux-amd64.tar.gz" "SHA256SUMS"] @fetched)
        "the bundle and its SHA256SUMS are fetched, in that order")))

(deftest install-verification-failures-install-nothing
  (let [cache-dest (fn [home] (ts/cache-pod-path {:home home :version "9.9.9" :platform "linux-amd64"}))]
    (testing "a SHA256SUMS mismatch is :pod/verify-failed and installs nothing"
      (let [home (ktu/temp-dir "pod-home-")
            {:keys [release-dir]} (fake-release {:sums "0000000000000000000000000000000000000000000000000000000000000000"})]
        (is (= :pod/verify-failed
               (raised-type #(ts/install-pod! {:version "9.9.9" :platform "linux-amd64" :home home :release-dir release-dir}))))
        (is (not (fs/exists? (cache-dest home))))))
    (testing "a pod whose sha256 disagrees with MANIFEST.edn is :pod/verify-failed"
      (let [home (ktu/temp-dir "pod-home-")
            {:keys [release-dir]} (fake-release {:manifest-sha "1111111111111111111111111111111111111111111111111111111111111111"})]
        (is (= :pod/verify-failed
               (raised-type #(ts/install-pod! {:version "9.9.9" :platform "linux-amd64" :home home :release-dir release-dir}))))
        (is (not (fs/exists? (cache-dest home))))))
    (testing "a bundle without a pod (or without MANIFEST.edn) cannot be verified"
      (is (= :pod/verify-failed
             (raised-type #(ts/install-pod! {:version "9.9.9" :platform "linux-amd64"
                                             :home (ktu/temp-dir "pod-home-")
                                             :release-dir (:release-dir (fake-release {:with-pod? false}))}))))
      (is (= :pod/verify-failed
             (raised-type #(ts/install-pod! {:version "9.9.9" :platform "linux-amd64"
                                             :home (ktu/temp-dir "pod-home-")
                                             :release-dir (:release-dir (fake-release {:with-manifest? false}))})))))))

(deftest install-usage-and-download-failures-are-typed
  (is (= :pod/usage
         (raised-type #(ts/install-pod! {:version "" :platform "linux-amd64"
                                         :home (ktu/temp-dir "pod-home-")}))))
  (is (= :pod/unsupported-platform
         (raised-type #(ts/install-pod! {:version "9.9.9" :platform "plan9-amd64"
                                         :home (ktu/temp-dir "pod-home-")}))))
  (is (= :pod/download-failed
         (raised-type #(ts/install-pod! {:version "9.9.9" :platform "linux-amd64"
                                         :home (ktu/temp-dir "pod-home-")
                                         :fetcher (fn [_asset _dest]
                                                    (throw (ex-info "offline" {:type :pod/download-failed})))})))))
