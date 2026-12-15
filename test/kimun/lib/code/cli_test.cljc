(ns kimun.lib.code.cli-test
  "Static reading of Python command-line programs (argparse, click, Typer) from
   the tree-sitter CST: paths, help, arguments, handlers, and what stays
   unresolved."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.lib.code.cli :as cli]))

(defmacro ^:private with-pod
  "Runs `body` only when the pod is available; otherwise says it skipped."
  [name & body]
  `(if (ts/available?)
     (do ~@body)
     (println (str "SKIPPED (no tree-sitter pod): " ~name))))

(def argparse-src
  (str "import argparse\n"
       "def build():\n"
       "    parser = argparse.ArgumentParser(prog=\"tool\", description=\"The tool.\")\n"
       "    parser.add_argument(\"--verbose\", action=\"store_true\", help=\"Talk more.\")\n"
       "    sub = parser.add_subparsers(dest=\"cmd\")\n"
       "    stores = sub.add_parser(\"stores\", help=\"Store commands.\")\n"
       "    ssub = stores.add_subparsers()\n"
       "    init = ssub.add_parser(\"init\", help=\"Create a store.\")\n"
       "    init.add_argument(\"path\", help=\"Where.\")\n"
       "    g = init.add_mutually_exclusive_group()\n"
       "    g.add_argument(\"--force\", \"-f\", action=\"store_true\", default=False, help=\"Overwrite.\")\n"
       "    init.set_defaults(func=cmd_init)\n"
       "    sub.add_parser(\"version\", help=\"Print the version.\")\n"
       "    return parser\n"
       "\n"
       "def register(sub):\n"
       "    p = sub.add_parser(\"check\", help=\"Check things.\")\n"
       "    p.add_argument(\"--strict\", choices=[\"yes\", \"no\"], required=True)\n"))

(deftest argparse-paths-help-arguments
  (with-pod "argparse"
    (let [cs (cli/commands argparse-src)
          by (into {} (map (juxt :path identity)) cs)]
      (is (= [[] ["stores"] ["stores" "init"] ["version"] ["check"]] (mapv :path cs)))
      (is (= {:prog "tool" :help "The tool." :root true} (select-keys (by []) [:prog :help :root])))
      (is (= "Create a store." (:help (by ["stores" "init"]))))
      (is (= "cmd_init" (:handler (by ["stores" "init"]))))
      (is (= [{:names ["path"] :help "Where."}
              {:names ["--force" "-f"] :help "Overwrite." :default false :action "store_true"}]
             (:arguments (by ["stores" "init"])))
          "an argument added on a group of the parser belongs to the command")
      (testing "a subparsers object received as a parameter is not resolved to the program"
        (is (false? (:resolved (by ["check"]))))
        (is (= "sub" (:receiver (by ["check"]))))
        (is (= [{:names ["--strict"] :required true :choices ["yes" "no"]}] (:arguments (by ["check"]))))))))

(def click-src
  (str "import click\n"
       "@click.group()\n"
       "def cli():\n"
       "    \"\"\"The click tool.\"\"\"\n"
       "\n"
       "@cli.command(name=\"run-it\")\n"
       "@click.option(\"--n\", default=1, help=\"How many.\")\n"
       "@click.argument(\"target\")\n"
       "def run_it(n, target):\n"
       "    \"\"\"Run it now.\n"
       "\n"
       "    Longer text.\"\"\"\n"
       "\n"
       "@cli.group()\n"
       "def db():\n"
       "    \"\"\"Database.\"\"\"\n"
       "\n"
       "@db.command()\n"
       "def migrate_all():\n"
       "    \"\"\"Migrate.\"\"\"\n"))

(deftest click-groups-and-commands
  (with-pod "click"
    (let [cs (cli/commands click-src)
          by (into {} (map (juxt :path identity)) cs)]
      (is (= [[] ["run-it"] ["db"] ["db" "migrate-all"]] (mapv :path cs)))
      (is (every? #(= :click (:framework %)) cs))
      (is (= "Run it now." (:help (by ["run-it"]))) "the help is the first line of the docstring")
      (is (= "Run it now.\n\nLonger text." (:docstring (by ["run-it"]))))
      (is (= [{:names ["--n"] :help "How many." :default 1} {:names ["target"] :positional true}]
             (:arguments (by ["run-it"]))))
      (is (= "migrate_all" (:handler (by ["db" "migrate-all"]))) "the name is the function's, dashed"))))

(deftest typer-apps
  (with-pod "typer"
    (let [cs (cli/commands (str "import typer\n"
                                "app = typer.Typer()\n"
                                "users = typer.Typer()\n"
                                "app.add_typer(users, name=\"users\")\n"
                                "@users.command()\n"
                                "def create_user(name: str):\n"
                                "    \"\"\"Create a user.\"\"\"\n"))]
      (is (= [["users" "create-user"]] (mapv :path cs)))
      (is (= :typer (:framework (first cs))))
      (is (= "Create a user." (:help (first cs)))))))
