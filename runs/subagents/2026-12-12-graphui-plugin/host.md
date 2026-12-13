# The temp host that validated the plugin (`/tmp/graphui-host`)

```
kimun.lock.edn   pins graphui/onto and graphui/cli by relative path (../../home/jp/proyectos/kimun-plugins/...)
kimun/app.clj    four declarations: owns, calls, documented-by, titled (relations "app/*")
```

`kimun/app.clj`:

```clojure
(ns app
  (:require [graphui.onto :as g]))

(relation owns "A project owns a component.")
(relation calls "A component calls another.")
(relation documented-by "A component is documented by a note.")
(relation titled "A component is called B.")

(owns app/api app/db)
(calls app/api app/worker)
(documented-by app/api docs/architecture)
(titled app/api "API surface")
```

Commands run there, with `KIMUN_POD=<kimun>/pods/treesitter/target/release/pod-kimun-treesitter`
and the published binary `kimun-2.0.0-alpha.2-linux-amd64/bin/kimun` (no bb needed):

```
kimun pkg check            -> exit 0, {:ok true, :by-origin {:bundled 21 :project 0 :locked 2}, findings []}
kimun graphui snapshot     -> exit 0, 5 nodes, 4 edges, snapshot_version kimun-graphui-1
```
