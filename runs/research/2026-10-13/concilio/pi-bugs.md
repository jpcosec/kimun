# pi — diagnóstico de kimun (solo lectura, 2026-10-13)

Alcance: kernel (`src/kimun/kernel/**`), CLI (`src/kimun/cli/**`) y store
(`src/kimun/host/fs_store.cljc`, `store_cache.cljc`), contrastados con
`docs/v2/02`, `04`, `05`, `06`, `10`, `12`, `14`. Sin ejecutar tests/suites ni
comandos pesados; sin modificar producto. Cada hallazgo trae certeza, impacto,
condición observable y rutas/líneas.

## Bugs confirmados (por lectura de código)

### F1 — `:sample` del ancla externa: 80 caracteres, no 200 grafemas NFC
- **Certeza:** alta (código vs contrato explícito).
- **Contrato:** `docs/v2/02-sustrato-computacional.md:98` — `:sample` = «los primeros
  **200 grafemas NFC** del texto referido (o `""`)».
- **Código:** `src/kimun/surface/docs.cljc:76-78`
  ```clojure
  :sample (subs text 0 (min 80 (count text)))
  ```
  Corta a 80 **chars** con `subs`, sin normalizar NFC y sin respetar límites de grafema.
- **Impacto:** el nodo `:external` entra al hash con un `:sample` distinto al del
  contrato (drift de id del ancla), y §6.5 compara `:external`→`:sample` con `dice`
  (`src/kimun/kernel/reconcile.cljc:47`), así que la reconciliación por similitud
  trabaja sobre 80 chars truncados a mitad de grafema. También infla/descoloca la
  huella del ancla frente a lo que documenta `02 §6.4`.
- **Observable:** `docs track DOC FILE` sobre un `.md` largo y leer el objeto
  `:sign/:external` del store: `(count (:sample c)) <= 80` y el sufijo no coincide
  con los primeros 200 grafemas del archivo.
- **Clasificación:** bug confirmado (discrepancia contrato↔código).

### F2 — El ancla de archivo (`reference root→external`) queda siempre `orphan`
- **Certeza:** alta por lectura (kernel+surface); impacto hoy latente en CLI.
- **Contrato:** `docs/v2/02 §6.2` — un `:sign/:external` resuelve **solo si ocupa una
  posición de algún árbol** (fila «cualquier otro `:sign`»).
- **Código del estado:** `src/kimun/kernel/anchor.cljc:83`
  ```clojure
  (= :sign (:class n)) (contains? (:placements c) id)
  ```
  No hay fila para `:external` (a diferencia de `:span`, que recurre a su hoja).
- **Código de la surface:** el nodo externo se crea y **nunca** se coloca en ningún árbol:
  - `src/kimun/surface/docs.cljc:76-78` (creación) y `:354` / `:400` (`{:op :add-node :node ext}`
    + `{:op :add-edge :edge {:type :reference :from root :to xid …}}`).
  - `registry` documenta «No ownership edge … enters the plan» (`docs.cljc:347`); no hay
    `:ownership` hacia `ext` en ningún camino (`grep ownership docs.cljc` solo nombra el
    comentario/docstring).
- **Impacto:** `anchor/states`/`anchor/report` cuentan la arista de archivo de **cada**
  documento rastreado como `:orphan`, y `reconcile/orphans`/`proposals`
  (`reconcile.cljc:60,144`) proponen sustitutos espurios para el ancla de archivo.
  `edges authore` no lo expone (filtra `:semantic`,
  `src/kimun/surface/edges.cljc:224`), así que el defecto no salta en la CLI, pero sí en
  cualquier uso de reconciliación/drift sobre documentos reales. Los tests del kernel
  no lo ven porque colocan el `:external` en el árbol a mano
  (`test/kimun/kernel/anchor_test.cljc:26-32`).
- **Observable:** con un store y un documento `by-reference`, `(anchor/report (:store o) head)`
  lista la arista `root→external` en `:orphans`; `(reconcile/orphans …)` la incluye.
- **Clasificación:** bug confirmado (kernel) / desalineación surface↔contrato.

### F3 — `docs update NAME` sobre un documento con archivo borrado falla antes de migrar
- **Certeza:** media-alta (por orden de evaluación en el `let`).
- **Código:** `src/kimun/cli/commands/docs.cljc:301-306`
  ```clojure
  stored   (when (and no-input? (:path doc)) (second (read-file! (str (fs/path root (:path doc))) cwd)))
  migrate? (and no-input? (= :superseded (:state doc)) (= (or stored (:source full)) (:source full)))
  ```
  `read-file!` (`docs.cljc:76-79`) levanta `:docs/no-file` cuando el archivo no existe y se
  evalúa **antes** de que `migrate?`/`(:source full)` puedan usarse.
- **Impacto:** un `:superseded` cuyo archivo se movió/borró no puede repararse con
  `docs update NAME` (que debía migrar desde el payload registrado, `docs.cljc:296-299`
  y `source-of` en `:171-183`); queda obligado a aportar un archivo o un payload.
  Contradice el diagnóstico `:missing`/`:contract-moved` de `surface/diagnostics`.
- **Observable:** `docs track M f.md`, redieñar `M` (queda `:superseded`), borrar `f.md`,
  `docs update NAME` ⇒ `docs/no-file` en vez de migrar.
- **Clasificación:** bug confirmado (orden de evaluación) — severidad media.

## Discrepancias contrato ↔ código (documentales)

### F4 — `06` dice que `stores check` «abre por replay»; en formato 4 no reproduce el log
- **Certeza:** alta.
- **Doc:** `docs/v2/06-superficies-y-cli.md:82` («`stores check` … abre por replay»).
- **Código:** `stores/check` usa `cli-store/open!` → `store/open`
  (`src/kimun/kernel/store.cljc:372-381`): para `format-version >= 2` **sin replay**
  (`open-from-heads`, `store.cljc:342-371`); solo formato 1 o host sin lazy-maps cae a
  `replay-open`. El replay+hash lo hace `stores verify` (`verify-full`).
- **Impacto:** quien lea `06` asume que `check` valida el log; en realidad solo lee las
  cabezas y hashea lo alcanzable (+ cola del log en `verify`). Riesgo de confiar en `check`
  como verificación fuerte.
- **Clasificación:** discrepancia documental (contrato vs código); corregir `06`.

### F5 — Comentario duplicado en `revision.cljc`
- **Certeza:** alta; severidad cosmética.
- `src/kimun/kernel/revision.cljc:599` y `:602` repiten
  `;; ---- base-cas (check 1) and conflicts`. Sin efecto funcional (deuda de limpieza).

## Sospechas / deuda (no confirmadas)

- **S1 — `docs list` fuerza todo el edge-set.** `docs.cljc` `edges-by-from` hace
  `(sort (:edges store))` (`docs.cljc:~91-95`), materializando todas las aristas activas
  en cada `documents`, mientras `find-document` sí es O(aristas del nodo) vía
  `revision/edges-touching`. Impacto de escala, no corrección; el ns lo justifica para
  `documents`. Deuda a vigilar con stores grandes (`05 §2`).
- **S2 — `flat` de `index/search` usa `(name k)` sobre claves de payload**
  (`src/kimun/surface/index/search.cljc`, `flat`): una clave no keyword/string (p. ej.
  entera desde YAML) lanza. Sospecha de caso no cubierto por los tests; requiere
  payload con clave numérica.
- **S3 — `lookup`/`where` con `:in` sobre mapas** (`src/kimun/surface/index/where.cljc`,
  `matches?` `:in`): solo trata `string?`/`sequential?`; el resto ⇒ false. Puede divergir
  de v1 si v1 miraba claves de mapas. No verificado contra paridad.
- **S4 — `hooks` de `include` confían en `prev`/marcadores por texto** (`include.cljc`
  `install-hook!`/`uninstall-hook!`): correcto en lo leído, pero sin test de hook
  extranjero no ejecutable en este pase.

## Lo que NO encontré roto (verificado)
- Hash/canonicalización y formas de nodo/arista: `canon.cljc`, `node.cljc`, `edge.cljc`
  implementan `02 §2.1`/`§3.2` (class+kind en el hash, fingerprint `<alg>:<hex>` del
  algoritmo del store, evidencia obligatoria por tipo, sin timestamp en la arista).
- CAS de escritura única: `fs_store.cljc` `commit-tx!` bajo lock exclusivo, cola
  `:uncommitted`/`:torn-line`, `log-tail` puro (`store.cljc:159-176`); coincide con
  `05 §3`/`06 §1`.
- Estados de anclaje (§6.2) y reglas de re-anclaje (§6.1) en `anchor.cljc`/`revision.cljc`
  (`re-anchor`, `activate`/`deactivate`, no-op idempotente): coherentes con el contrato.
- Salvo F4, los códigos de salida de `errors.cljc` cuadran con la tabla de `06 §1`.

## Fuentes revisadas
- `AGENTS.md`; `docs/v2/README.md`, `05-estado.md`, `14-juego-del-lenguaje.md`,
  `12-ecosistema-y-pendientes.md`, `02-sustrato-computacional.md` (§1–§6.5),
  `06-superficies-y-cli.md` (§1–§3).
- Código: `kernel/{canon,node,edge,anchor,tree,mmap,plan,revision,store,reconcile,upgrade,standoff,ports,heads}.cljc`;
  `host/{fs_store,store_cache,lazy}.cljc`; `cli/{main,args,out,errors,store}.cljc`;
  `cli/commands/{docs,fields,sections,stores,find,journal,include}.cljc`;
  `surface/{docs,fields,sections,diagnostics,journal,semantic,include}.cljc`;
  `surface/{markdown/plan,index/{build,cache,search,address,where},models/store,links/parser}.cljc`.
- Tests leídos (sin ejecutar): `test/kimun/kernel/anchor_test.cljc`,
  `surface/markdown/drift_test.cljc`, `parity/known_gaps_test.cljc`,
  `parity/closed_gaps_test.cljc`; `docs/v2/tests/parity-gaps.edn` (vacío).
