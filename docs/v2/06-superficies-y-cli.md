---
estado: vigente
posee: inventario de la CLI, envelope, códigos de salida y rutas de serve
fuentes: [bases/cli/src/kimun/cli/**, test/fixtures/cli/]
al: 2026-12-21
---

# kimun — Superficies y CLI

> Inventario de la CLI de `kimun`: grupos, subcomandos, opciones, forma de `:data` y
> códigos de salida (ver la nota de vigencia de abajo: una parte describe la superficie
> retirada). Lo vigente corresponde a `bases/cli/src/kimun/cli/**` (`main.cljc`, `args.cljc`,
> `errors.cljc`, `commands/*`), con `out.cljc` en `components/out/src/kimun/out/out.cljc`.
> Autoridad según `docs/v2/README.md`. El kernel es `docs/v2/02`; los modelos, `07`; la
> distribución, `08`; los formatos del store y la escala, `10`; la inclusión en
> git, `13`. Los anillos y reglas de dependencia son `03`.

> **Nota 2026-12-14 — qué parte de este documento está vigente.** El inventario se escribió el
> 2026-10-09 sobre el store anterior; el 2026-12-02 se retiraron el store `.kimun/objects` y los
> comandos que lo usaban (decisión del dueño, `05-estado.md`). Las secciones que los describían
> —el store `.kimun/` y los grupos `docs`, `models`, `find`, `corpus`, `rebuild-indexes`, `edges`,
> `predicates`, `graph`, `sections` y `semantic`— se archivaron **verbatim** en
> `docs/archive/v2/06-cli-retirada-2026-10-09.md`; en §3 quedan solo las filas históricas
> marcadas de `stores` (`init|check|verify|show|update|reconcile|link|unlink|links`) e `include`
> (`build`, `status`). La superficie vigente es la
> de `kimun --help` (2026-12-14): `eval`, `repl`, `plugins list|show`, `types list|check|compact`,
> `pkg check|list|new`, `sparql`, `vocab check|compile`, `view export`, `stores health|sense|changed|seen|heartbeat`,
> `include check|gitignore|hook`, `extract`, `render`, `validate`, `fields get|set`, `declare
> read|add|anchors|terms|about|members|generate|preview`, `serve`, `mcp` y `code catalog|eval`; los
> módulos viven en `bases/cli/src/kimun/cli/**`, `bases/http/src/kimun/http/**` y
> `bases/mcp/src/kimun/mcp/**`, y los componentes en `components/<nombre>/src/kimun/<nombre>/**`. Las secciones de §3 que describen la superficie de
> hoy —`kernel y plugins`, `extract · render · validate`, `fields`, `include` (salvo
> `build`/`status`), `declare`, `serve`, `mcp` y `stores health|sense|changed|seen|heartbeat`—
> siguen valiendo.
>
> **Nota 2026-12-13: el cuerpo de este documento es de la era del store.** El inventario que
> sigue (grupos `docs`, `find`, `edges`, `semantic`, `corpus`, `sections`, `predicates`,
> `rebuild-indexes` y `include build`, más el store `.kimun/` de formato 4 de §2) describe la
> superficie **anterior al 2026-12-02**: esos grupos y ese store se retiraron entonces
> (`05-estado.md`, nota del 2026-12-02); `graph` volvió el 2026-12-13 con otra forma, y `models`
> es un caso aparte —sigue registrado como plugin base con `commands: []`
> (`plugins show models`, sin cambios), pero el grupo ya despacha: `models list`, `models show`,
> `models check`, `models add-field` y `models remove-field` existen y contestan (`models check`
> sale 0, probado el 2026-12-14). La incoherencia es ya **sólo de metadatos del registro**, no de
> comportamiento.
> Hoy sólo la §1 (envelope, opciones
> globales y códigos de salida: `components/out/src/kimun/out/out.cljc`, `components/ops/src/kimun/ops/envelope.cljc`,
> `components/errors/src/kimun/errors/errors.cljc`) sigue siendo la parte viva, con las correcciones del 2026-12-14
> dentro de la propia §1 (envelope sin store, `eval` existente, `cli/no-store` sin productor). Los **grupos vivos** son los de
> `bases/cli/src/kimun/cli/main.cljc` y `bin/kimun --help` los lista así, con su propósito en una
> línea (comprobado el 2026-12-13):
>
> - `'(...)'` / `eval` — evalúa S-expressions Clojure/Datalog/SDK sobre la DB del kernel.
> - `repl` — REPL de S-expressions por stdin/stdout.
> - `plugins` — `list`/`show` de los plugins base y del proyecto.
> - `types` — tipado universal y compactación de AST (`list`, `check`, `compact`).
> - `pkg` — manifiestos `pkg.edn` por anillo y scaffold (`check`, `list`, `new`, `init`).
> - `doctor` — diagnóstico del proyecto (`--strict`, `--only`) y `--compact`, que reconstruye el store.
> - `vocab` — compila y verifica vocabularios Turtle/RDF-XML.
> - `sparql` — consulta SPARQL de sólo lectura sobre la proyección TriG.
> - `view` — `export` de una vista a specIR YAML.
> - `graph` — grafo de proposiciones: `data`, `cycles`, `node`, `edges-from`, `edges-to`,
>   `neighbors`, `descendants`, `parent`, `roots`, `find` y `export`.
> - `models` — modelos `def-projection`: `list`, `show`, `check`, `add-field`, `remove-field` (ver arriba el registro).
> - `grep` — búsqueda de contenido en los archivos del proyecto (`PATTERN [--glob G]… [--literal] [--ignore-case] [--context N] [--limit N]`), el reemplazo puro-Clojure de un `rg` del consumidor.
> - `stores` — `health`, `sense`, `changed`, `seen`, `heartbeat`, `ingest`.
> - `include` — qué versiona git según `kimun.include.edn` (`check`, `gitignore`, `hook`).
> - `extract` — payload tipado de un documento, sin store.
> - `render` — Markdown de un payload.
> - `validate` — validez de render o round-trip estricto.
> - `fields` — lee o escribe un campo de un documento ligado a una proyección.
> - `declare` — evalúa las declaraciones y las opera (`read`, `add`, `remove`, `anchors`, `terms`,
>   `about`, `members`, `generate`, `preview`).
> - `code` — SDK Clojure de sólo lectura para Code Mode (`catalog`, `eval`).
> - `serve` — API HTTP sobre los comandos.
> - `mcp` — servidor MCP por stdio con los comandos de lectura de `declare` y `stores`.
> - `resident` — sesión residente por proyecto (`status`, `stop`, `start`).
> - `pod` — el pod tree-sitter: `install [--version V]` (a la caché de usuario, verificado) y `path` (qué resuelve el lookup y por qué); grupo añadido el 2026-12-14, detalle en §3 «El grupo `pod`».
>
> Ninguno de los grupos retirados tiene subcomando vivo. No cuento los grupos a propósito:
> caduca a la semana siguiente. Para el contrato de superficie del consumidor manda
> `18-superficie-para-consumidores.md`; aquí queda la historia, útil para leer lo que se retiró
> y por qué.

## 1. Envelope, opciones globales y códigos de salida

Todo comando escribe **un** valor en stdout, construido por `kimun.out.interface.out`, salvo los dos
que transmiten en flujo (`stores heartbeat`: NDJSON; `mcp`: una línea JSON-RPC por respuesta, ver
§3):

```clojure
{:ok true  :command "declare read" :store nil :revision nil
 :data {…} :warnings [{:type … :message …}]}
{:ok false :error {:type "declare/missing" :message "…" :data {…}} :exit 1}
```

En un proyecto sin store (declaraciones en `kimun/`, sin `.kimun/`), `:store` y `:revision` salen
`null` (comprobado el 2026-12-14 con `declare read` y `eval`).

**`--` corta las opciones** (`bases/cli/src/kimun/cli/args.cljc`): lo que va detrás es posicional tal cual,
incluso `--format`; una opción tiene que ir antes. `kimun graph find -- -x` busca el texto `-x`.
Un valor que empieza por `:` es un valor, no una opción: `models remove-field NoteDoc :note.model/tags`
y `models remove-field NoteDoc note.model/tags` son lo mismo (2026-12-14).

- `:type` es el keyword del error (`03 §2`) impreso como `"ns/name"`; el stacktrace solo con `--debug` (a stderr).
- Un comando con `:warnings` sigue en `:ok true`.
- Un exit distinto de 0 siempre lleva `:ok false` y `:exit` repetido en el envelope.
- **Excepciones explícitas: `stores heartbeat` y `mcp`.** `stores heartbeat` escribe una secuencia en stdout (NDJSON, un registro JSON compacto por línea) en vez de un envelope; su contrato está en §3, «El latido» (`mcp` escribe una línea JSON-RPC por respuesta, §3 `mcp`). Un fallo anterior al primer registro (opción inválida, sin store) sí es el envelope de fallo habitual.

Opciones globales (`kimun.cli.args`):

| opción | significado |
|---|---|
| `--store PATH` | directorio del store (`.kimun` o su proyecto); si falta, `$KIMUN_STORE`; si falta, walk-up |
| `--format FMT` | `json` (defecto) · `edn` · `text` · `md` · `yaml` · `ast` |
| `--actor NAME` | actor de las transacciones (defecto `human/$USER`) |
| `--debug` | imprime el stacktrace de un error inesperado en stderr |
| `--wait` | si otro proceso escribe, espera en vez de fallar con `store/busy` |
| `--help`, `--version` | uso y versión |

Un primer token que no sea grupo conocido devuelve `eval/not-available` (exit 6) nombrando los grupos; el evaluador sí existe hoy: el grupo `eval` y la forma suelta `'(...)'` evalúan S-expressions sobre el kernel (`eval '(+ 1 2)'` → `:ok true`, exit 0; comprobado el 2026-12-14).

Códigos de salida (`kimun.cli.errors`): 0 ok, 1 `missing`/`empty`, 2 `ambiguous`, 3 rechazo de entrada, 4 `conflict`/`stale`, 5 fallo de la maquinaria (store, serve, markdown, ingest, MCP), 6 uso, 7 capability, 70 inesperado. La tabla explícita:

| exit | cuándo |
|---|---|
| 0 | ok |
| 1 | `*/missing` o `*/empty` por nombre (`graph/empty`, `docs/missing`, `models/no-file`, `eval/missing`, `file/not-found`), y los `unknown` de catálogo: `eval/ambiguous`, `ref/unknown`, `view/unknown`, `notation/unknown`, `scxml/unknown-machine`, `cli/unknown-model` (los `*/ambiguous` van a 2) |
| 2 | `*/ambiguous` |
| 3 | rechazo de entrada, y el bundle/pod que no verifica (`:pod/verify-failed`): namespaces `models` `validate` `docs` `fields` `graph` `semantic` `include` `declare` `git` `code-mode` `session` `author` `types` `plugins` `ref` `view` `notation` `export` `projection`, más las familias que rompe la entrada del usuario `action` `amend` `canon` `datalog` `db` `pkg` `persist` `propagate` `reason` `repl` `sparql` `support` `trees` `vocab` (auditado el 2026-12-14: eran 70); `:plan/rejected` salvo chequeo de capability; `:eval/read-only`, `:validate/missing`, `:doctor/failed` |
| 4 | `*/conflict`, `*/stale`, `plan/conflict`, `store/stale`, `store/busy`, `pkg/exists`, `resident/already-running`, `write/*` (dos caminos reclamando un destino) |
| 5 | namespaces `markdown` `serve` `ingest`; `store/corrupt`, `mcp/no-runner`; `cli/no-store`, `cli/store-exists` (estos dos viven en `errors.cljc` pero no tienen productor en `src/` el 2026-12-14: sin store, los comandos leen las declaraciones del proyecto) |
| 6 | `cli/usage`, `:pod/usage`, `org.babashka/cli`, `eval/not-available` |
| 7 | capability que la operación no tiene, y el pod que no se puede bajar o no existe para esta plataforma (`:pod/download-failed`, `:pod/unsupported-platform`): `plan/rejected` con `{:check :capability}`, `path/forbidden`, `path/not-a-file`, `sparql/read-only`, `datalevin/unavailable`, `engine/unsupported`, `pkg/engine-not-synced`, `authoring/locked-sources-required`, `rdf/*` |
| 70 | cualquier otra cosa, y los internos deliberados: `action/failed`, `cli/unexpected`, `datalevin/missing-fn`, `detector/closed` |

## 2. El store `.kimun/` (retirado el 2026-12-02)

El store `.kimun/objects`, su formato 4 y su descubrimiento (`--store`, `$KIMUN_STORE`,
walk-up) ya no existen: el texto que los describía está archivado en
`docs/archive/v2/06-cli-retirada-2026-10-09.md`. Hoy `stores seen` mantiene solo el puntero
`.kimun/seen.edn` y `kimun.include.edn` declara qué versiona el repo (`13`).

## 3. Grupos de la CLI

> Los grupos retirados (`docs`, `models`, `find`, `corpus`, `rebuild-indexes`, `edges`,
> `predicates`, `graph`, `sections`, `semantic`) están en el archivo de la nota de vigencia:
> `docs/archive/v2/06-cli-retirada-2026-10-09.md`.

### kernel y plugins (`eval`, `repl`, `plugins`, `types`, `pkg`, `sparql`, `view`, `code`)

Esta es la superficie del núcleo actual (2026-12-14), sin store; trabaja sobre las
declaraciones de `kimun/` y una sesión en memoria o Datalevin.

| comando | opciones | `:data` y notas |
|---|---|---|
| `eval [EXPR \| -f FILE \| --stdin]` | `--datalevin` \| `--memory` \| `--engine ENGINE`, `--read-only`, `--no-reading`, `--tolerant` | `{:root :backend :value :summary}` (+`:declaration-errors`); con `--read-only`, si la expresión cambia la base es `eval/read-only` (3) |
| `repl [--datalevin\|--memory\|--engine ENGINE]` | — | REPL de S-expressions sobre la misma sesión, por stdin/stdout; no imprime un envelope |
| `plugins list` \| `plugins show NAME` | — | `list`: `{:root :plugins :summary {:total :base :governed}}`; `show`: la entrada del plugin con `:root` |
| `types list` | — | `{:root :types :bindings :summary {:types :bindings}}` |
| `types check [FILE…]` | — | resultado del validador universal con `:root`; si algo no valida, `types/invalid` (3) |
| `types compact [PATH…]` | `--cluster`, `--min-run N` | `{:root :files :summary {:files :original-blocks :compacted-nodes}}` (+`:clusters` con `--cluster` o varios archivos) |
| `pkg check [--ring N]` | — | `{:ok :checked :by-ring :by-origin :findings :order :packages :mutual-ring1 :ring-filter}`; violaciones ⇒ `pkg/check-failed` (1) |
| `pkg list [--ring N]` | — | `{:count :ring-filter :by-ring :by-origin :order :packages}` |
| `pkg new --ring <1\|2\|3\|4> <id>` | `--dir DIR`, `--prefix PREFIX`, `--iri IRI`, `--quarantine`, `--retire-when CRITERIA`, `--overwrite` | esqueleto del anillo (pkg.edn, fuente y prueba de contrato) y lo verifica con `pkg check` |
| `sparql QUERY \| -f FILE` | `--context C`, `--limit N` | `{:form :vars \| :rows \| :boolean \| :triples :looked}` de la proyección TriG, de solo lectura |
| `vocab check [PREFIX]` | — | comprueba los vocabularios compilados (`resources/kimun/vocab/*.clj`): sha de la fuente (si cambió, `:vocab/stale`), ida y vuelta isomorfa salvo `:lost` catalogado; `{:checked :mismatches :stale :results}`; uno declarado a mano (`scxml`) es `:vocab/declared` |
| `vocab compile FILE --prefix P` | `--iri IRI`, `--out FILE`, `--author NOMBRE`, `--url URL`, `--rdf-format turtle\|xml` | compila un vocabulario Turtle/RDF-XML a `vocab.<P>` determinista (`resources/kimun/vocab/<P>.clj` por defecto); `--prefix` y `--iri` son obligatorios si no están en `sources.edn` (`cli/usage`) |
| `view export --view NAME\|EDN --notation ID` | `--out FILE` | `{:root :notation :bytes :projection}` + `:out` si se escribió, o `:yaml` si no; la ruta queda bajo la raíz |
| `code catalog` | — | el catálogo del SDK de solo lectura de Code Mode (`sdk/*`, límites y ejemplos) |
| `code eval CODE` | — (usar `--` antes de CODE si empieza por `-`) | evalúa en un subproceso SCI aislado y de solo lectura (`$KIMUN_CODE_MODE_TIMEOUT_MS`, 5 s; 64 KiB); devuelve el envelope del worker (`{:ns :result :bytes}`) o `code-mode/timeout` / `code-mode/worker-failed` (3) |
| `pod install` | `--version V` | instala el pod tree-sitter de la release `vV` (defecto: la versión de este kimun) en la caché de usuario `~/.kimun/pods/<versión>/<plataforma>/pod-kimun-treesitter`: baja el bundle de la plataforma (`gh` si está, si no `curl`), lo verifica contra el `SHA256SUMS` de la release y el pod contra el `MANIFEST.edn` del bundle, y extrae solo `lib/pod-kimun-treesitter`; `{:data :path :version :platform :sha256 :asset}`. Es la vía soportada para un proyecto que vendoriza kimun (`08 §4`, `18 §5`) |
| `pod path` | — | qué pod resuelve el lookup y por qué: `{:data :path :source :found? :version :platform :candidates [{:source :path :exists?}] :hint}` (sin pod: `:path nil`, `:found? false` y el `:hint` de instalación; contesta ok igual, es una consulta) |

#### Aserciones persistidas: `assert!` y `retract!` (K5, 2026-12-14)

Lo que una sesión afirma sobrevive a `reload!` solo si se persiste como **declaración**: `(assert! {:r r :a a :b b} opts)` (o `(assert! r a b opts)`) valida la proposición contra la relación declarada y escribe la forma `(r a b)` —firmada `^{:by … :at … :reason …}`— en el archivo de declaraciones del contexto de la proposición (`kimun/<ruta del contexto>.clj`, creado con `(ns ctx "Propositions asserted from a session with assert! …")` si falta; `:context ctx` o `:to "kimun/….clj"` lo eligen), a través del embudo de actividades K1 (`:op :assert!`; `:by`/`:actor`, `:reason` y `:group` pasan a la actividad). La respuesta es la de `declare-add!` (`:file :form :added :content-hash :activity`) más `:persisted true`, `:id` y `:proposition` (con su `:by`/`:how`/`:reason` tal como la forma los expresa). `reload!` la lee como cualquier declaración; `revert!` de su actividad la quita. `(retract! prop-id opts)` (id con o sin `prop:`) saca la forma que declara la proposición (`declare remove`, embudo K1 con `:op :retract!`) y recarga: la respuesta lleva `:retracted`, `:removed true`, `:file` y `:activity`. Una proposición que vive solo en la sesión (`assert-prop`, `:calculated`) no se puede retractar: `persist/not-persisted` (3), sin escribir nada; sin contexto donde declararla, `persist/no-context` (3). `assert-prop` no cambia: es trabajo de borrador solo en memoria y `reload!` lo descarta — la persistencia es opt-in por `assert!`, nunca el defecto. No hay subcomando CLI ni herramienta MCP dedicadas: `assert!`/`retract!` llegan por las superficies `eval` que ya existen (`kimun eval`, `kimun_eval_write`, `POST /api/eval`), igual que el resto del SDK.

#### El grupo `pod` (2026-12-14)

Lookup determinista del pod, el mismo en todo lector (`kimun.ports.interface.treesitter/lookup-pod`): **(a)** `$KIMUN_POD`; **(b)** la caché de usuario `~/.kimun/pods/<versión-kimun>/<plataforma>/pod-kimun-treesitter` (donde instala `pod install`); **(c)** el build de desarrollo del checkout `pods/treesitter/target/release/…`; **(d)** el `lib/` del bundle junto al `bb` en ejecución (`<dir del bb>/../lib/…`; el launcher del bundle lo cubre además vía (a) exportando `KIMUN_POD`). Sin pod, leer Markdown sigue siendo `:markdown/parser-unavailable` (exit 5), ahora con `:looked` (cada candidato con su `:exists?`) y el `:hint` «run `kimun pod install`…» en el mensaje. Errores de `pod install`, tipados como el resto de la CLI (§1): uso ⇒ `:cli/usage` / `:pod/usage` (6); bundle o pod que no verifica ⇒ `:pod/verify-failed` (3); descarga fallida o plataforma sin pod publicado ⇒ `:pod/download-failed` / `:pod/unsupported-platform` (7). Dentro del grupo, `--version V` nombra la release a instalar (el parser lo reescribe a `--pod-version` antes de parsear; el `--version` pelado sigue siendo el de la CLI). El grupo no se reenvía al residente. Desde un `bb` propio (proyecto que vendoriza), la misma operación es `(kimun.ports.interface.treesitter/install-pod! {:version "…"})`.

### stores

> **Vigentes (2026-12-14):** `stores health`, `sense`, `changed`, `seen` y `heartbeat`. Las
> demás filas de esta sección (`init`, `check`, `verify`, `show`, `update`, `reconcile`, `link`,
> `unlink`, `links`) describen el store retirado el 2026-12-02 y quedan como historia.
> **Vivo (2026-12-13):** además de las filas de la era del store, `stores ingest --from-v1 PATH` lee
> un store SLDB v1 (`.sldb`) y devuelve sus documentos como registros kimun, con cada documento o
> campo descartado en `:lost` y su motivo (`components/ops/src/kimun/ops/ingest.cljc`); no escribe nada bajo PATH.

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `stores init` | `--name NAME`, `--content by-reference\|inline` | `{:path :name :actor :capabilities}`; `--content inline` escribe `:content :inline` en `store.edn` (docs/v2/10 §10); falla `cli/store-exists` (5) si ya hay store |
| `stores check` | — | `{:name :path :hash-alg :revisions :trees :objects :head :links}` + `:routes-root :route-count :routes-complete? :routes-missing :routes-outside` si hay documentos registrados con archivo (abajo, «Rutas») + `:documents` si hay findings; abre por replay; store inválido ⇒ `store/invalid` (5) |
| `stores verify` | — | `{:checked :bad}`; verify-full (replay + hash); corrupción ⇒ `store/corrupt` (5) |
| `stores show` | — | `{:name :path :hash-alg :links :head :capabilities}`; sin replay |
| `stores health` | `[--full]` | `{:verdict :status :moved :loose :missing}`: `needs-human` si hay anclas `:missing`, `degraded` si alguna `:moved`/`:loose`, si no `ok`; lee `(certainty)` y `(anchors)` del proyecto, sin store ni escrituras |
| `stores sense` | `[--once] [--full]` | `{:mode :once :observed-at :certainty :consequences}` y, dentro de un repo git, `:changed` (`{:since :head :dirty :files}` + `:pointer` si hay); solo lectura: `(certainty)` y `(consequences)` del proyecto y git/anclas desde el puntero (`seen.edn`) o HEAD; no abre store ni escribe |
| `stores changed` | `[--since COMMIT]` | solo lectura: git entre COMMIT (o el puntero) y el árbol (`:since :head :dirty :files [{:path :anchors}]`, +`:pointer`); sin `--since` ni puntero es `cli/usage`; no mueve el puntero, fuera de git `git/not-a-repository` |
| `stores seen` | `[--set COMMIT]` | el puntero «miré hasta este commit» en `<store>/seen.edn` (`{:commit sha}`, escritura atómica): sin `--set` solo lee `{:head :behind}`; con `--set` (COMMIT; `HEAD` vale) lo mueve y responde `{:commit :head :behind}`; ilegible o sha desconocido: `git/bad-pointer` |
| `stores heartbeat` | `[--interval SECONDS] [--beats N] [--full]` | daemon NDJSON: un detector residente en memoria (`tick!`) da la observación de `stores sense` en cada latido; `started`/`beat`/`error`/`stopped` abajo |
| `stores update` | — | `{:updated [name] :skipped [{:document :category :action}] :status}`; todos los reparados van en UNA revisión |
| `stores reconcile` | `[ROOT] [--apply]` | `{:root :discovered :missing :stale :applied}`; sin `--apply` no escribe |
| `stores link` | `NAME PATH` | `{:link {:name :path} :resolved}` |
| `stores unlink` | `NAME` | `{:unlinked {:name :path}}` |
| `stores links` | — | `{:links [{:name :path :resolved :status}]}`; enlace roto es warning |

#### El latido (`stores heartbeat`)

Contrato del daemon de heartbeat (dueño, 2026-11-14): su **única función es sensar**. Código:
`kimun.cli.commands.stores/heartbeat`.

**Qué hace.** Abre un **detector residente en memoria** (`ops.detector/open-detector` con
`:tolerant? true :memory? true`, sin store). Cada latido corre `detector/tick!` (que relee lo que
git dice cambiado y recalcula certeza y consecuencias) y, si el proyecto está en git, añade
`changed` (`changed-data`); el `:data` de cada `beat` es el mismo que el de `stores sense`. No
declara reglas cerradas, así que el detector no ejecuta acciones; no escribe en disco ni guarda
estado entre latidos (la sesión es en memoria). No llama LLMs, no calcula embeddings y no
repara nada.

**Salida.** NDJSON en stdout, con flush por línea; `--format` no aplica al flujo. Cada registro
lleva `event`, en orden:

| `event` | cuándo | campos |
|---|---|---|
| `started` | una vez, al inicio | `started-at`, `interval-ms`, `beats` (`null` = sin límite) |
| `beat` | observación lograda | `beat` (intento, 1-based), `at`, `data` = los datos de `stores sense`, `detector {mode ticks events actions}` |
| `error` | observación fallida | `beat`, `at`, `error {type message data}` (la forma del error del envelope) |
| `stopped` | una vez, al terminar | `stopped-at`, `beats` (intentos), `errors` (fallidos), `reason: "completed"` |

Al terminar, el comando devuelve además su envelope `{:beats :errors}` (marcado `:streamed`: no se
imprime). `--interval SECONDS`, con decimales, por defecto 30, mínimo 0.1 y máximo 86400; es una
espera entre el final de un latido y el siguiente (`--beats N`, entero positivo, corta tras N
intentos). Un `--interval` o `--beats` inválidos son `cli/usage`; `--beats` ausente late hasta
SIGINT/SIGTERM, que se atienden entre latidos y terminan emitiendo `stopped` con
`reason: "completed"`. Un fallo de una observación se emite como `error` y el bucle sigue.

### include

Declaración en `kimun.include.edn`; detalle en `13`.

| subcomando | opciones | notas |
|---|---|---|
| `include check` | `--staged` | deriva entre `kimun.include.edn`, git y el árbol de trabajo (sin abrir store); `include/drift` (3) |
| `include gitignore` | `--write` | sin `--write` imprime el bloque gestionado en vez de escribirlo |
| `include hook` | `--install` \| `--uninstall` | hook pre-commit; encadena uno ajeno |
| `include build` (retirado con el store el 2026-12-02; fila histórica) | `--rebuild` | construye el store; `--rebuild` mueve el existente a `<store>.bak-<marca>-<ulid>` (nombre único; nunca pisa un respaldo anterior) y **arrastra la identidad de los documentos** (id de documento e id de árbol, leídos del store viejo por ruta cualificada antes de moverlo): :identities {:source :available :carried :minted :units-carried :models {:tree-carried :kept :advanced :new} :models-not-carried :not-carried :ambiguous :without-file}` (`:source` es el `.bak` del que se leyeron; `:without-file` cuenta los documentos sin archivo, que no tienen ruta por la que seguirlos). Lo que no se puede seguir se declara: warning `include/identities-not-carried` (rutas que ya no están, documentos que la declaración no construye —también los de clase genérica ingeridos a mano— o duplicadas) y `include/identities-unavailable` si el store viejo no se pudo abrir (el rebuild sigue con ids nuevos). Los modelos son **clases**: el rebuild conserva el id del árbol `models` y la versión y el contrato de cada modelo (`:kept` misma versión, `:advanced` contrato distinto ⇒ versión + 1, `:new` nombre nuevo); un modelo que la declaración ya no define se nombra en `:models-not-carried` y en el warning `include/identities-not-carried`. La dirección del descriptor (su hash) es la de un valor, no la identidad de una unidad: si un modelo pasa a ser unidad del grafo lo decide `M1`. Límite: el **historial** de versiones (`models history`) no se arrastra, ni el historial de documentos (`14 §21`, K1a, K1d) |
| `include status` (retirado con el store el 2026-12-02; fila histórica) | — | recuentos de la declaración |

### extract · render · validate (modo directo, sin store)

El modelo es `--model X.edn | NAME del store | module:Class`, o el primer token posicional.

| comando | opciones | `:data` |
|---|---|---|
| `extract [MODEL]` | `--input FILE`, `-o FILE` | `{:model :payload}` (+`:output` si se escribió) |
| `render [MODEL]` | `--data FILE`, `-o FILE` | Markdown (o `{:model :output}`) |
| `validate [MODEL]` | `--input FILE` \| `--data FILE`, `--mode render-validity\|strict-roundtrip` | `{:ok true :model :mode :errors []}`; no valida ⇒ `validate/invalid` (3) |

Un campo `rev` ausente es `validate/missing` (3), nunca vacío silencioso.

### find

`find TERM` | `--in physical|semantic|all` (v1 `both` se acepta) | `--type KIND[,KIND]` (`store model doc section field tag`) | `--global` | `--regex` | `--fuzzy` (Dice ≥ 0.7) | `--where EXPR` | `--select K,…` | `--limit N`.

`:data` es `[{:store :tree :name :model :path :kind :matches …}]`, ordenado por store y tree-id. Sin resultados ⇒ `find/empty` (1); `--where` inválido ⇒ `query/bad-where` (3); `--regex` y `--fuzzy` se excluyen.

Formas de `--where`: `[:has f]`, `[:in x f]`, `[:re f pat]`, `[:model<= Base]`, `[:cmp op f v]` con `op ∈ = != >= <=`, combinadas con `:and`/`:or`/`:not`. `--global` recorre los `:links` y cada resultado lleva su `(store, tree-id)`.

Direcciones de `TERM`: `st.{Store}.{Model}.doc.field`, `st.{Base+}`, `se.<tag>`, `gse.<tag>`. Un documento sin modelo (genérico, K3) no tiene dirección: ninguna `st.…`/`se.…`/`gse.…` lo nombra.

**Documentos genéricos.** `find` ve también los documentos de clase `generic/md`: un resultado `:kind :doc` por documento (por nombre, ruta y `generic/md/NAME`; el texto anterior al primer encabezado también es buscable) y uno `:kind :section` por encabezado. Ambos llevan `:model nil` y `:class "generic/md"`. Un genérico no tiene campos, así que no da `:field`. El texto de cada sección (sus líneas propias, desde debajo del encabezado hasta el siguiente encabezado de cualquier nivel) es buscable en la capa física; el encabezado calza como título, no como texto. Forma de un calce de texto: `{:in :physical :value "<primera línea que calzó, ≤120 car.>" :line N}` con `:line` la línea (1-based) del Markdown canónico del documento. Ejemplo real (`notes.md` = `# Notas`, párrafo «Algo sobre el cache derivado.», `## Otra`):

```
kimun find cache  →  [{:kind :section :doc "notes" :section "notas" :path "notes.md#notas" :title "Notas"
                       :level 1 :line 1 :class "generic/md" :model nil :breadcrumbs ["Notas"]
                       :matches [{:in :physical :value "Algo sobre el cache derivado." :line 3}] …}]
```

`--type doc|section`, `--regex`, `--fuzzy`, `--where` (sobre `title`, `slug`, `path`, `level`, `about`, `breadcrumbs`, igual que un tipado), `--select`, `--limit` y `--global` valen igual. `--where` sobre `model` ve `nil`; `st.{Model}` no los incluye. El texto sale del mismo camino que `docs render` (caché de árboles, si no el archivo). Si no se puede leer ni uno ni otro, ese documento queda fuera del texto buscable (su nombre y ruta siguen buscables) y `find` lo dice en `:warnings` (`find/unreadable-document`; con `find/empty` también en `:error :data :unreadable`); no falla la búsqueda. El índice en caché (`index/<head>.edn`, versión 2) guarda la clave `:generics` con las secciones y su texto; `rebuild-indexes` informa `:generic-documents` y nombra en `:skipped` los que no pudo leer. Costo: construir el índice en memoria (sin caché en disco) lee el árbol de cada genérico, del orden de 2–3 ms por documento; un store sin genéricos no cambia.

### corpus

| subcomando | opciones | `:data` |
|---|---|---|
| `corpus rank QUERY…` | `--k N` (5), `--threshold X`, `--among ID,…`, `--fields`, `--refresh` | `{:query :fields :hits [{:id :model :name :score :payload :tags …}]}` |
| `corpus refresh` | — | `{:stores [{:store :head :documents :fields}]}` |

### rebuild-indexes

Sin opciones ni subcomandos. Escribe el índice derivado de la cabecera bajo `.kimun/index/<head>.edn`. `:data` incluye `bytes cache complete documents head models pruned skipped tags revision`.

### edges

El grafo es la vista derivada del store en su cabecera; `init` y `rebuild` solo informan. Sin `--local`, `show`, `node` y `nodes` incluyen los stores enlazados alcanzables, sus documentos y secciones calificados por el nombre de enlace (`sldb://document/annex:Table:t99`, `semantics.store`); `--local` los deja fuera.

| subcomando | opciones | `:data` |
|---|---|---|
| `edges show` | `[ID \| --from ID \| --to ID] [--relation R] [--no-links] [--exclude-tag TAG] [--local]` | `{:from :to :relation :links :count :edges …}` |
| `edges check` | `[--no-links] [--exclude-tag TAG]` | validación del grafo local (no federa) |
| `edges node ID` | `[--local]` | `{:id :type :semantics :facets :edges}` |
| `edges nodes` | `--type T [--local]` | `{:type :count :nodes [{:id :type}]}` |
| `edges types` | — | `{:count :types …}` |
| `edges relate` | `FROM TO --relation R` | `{:changed :relation :from :to :anchor}` |
| `edges unrelate` | `FROM TO --relation R` | igual |
| `edges type-define NAME` | `--direction --cardinality --source-types --target-types --condition --description` | `{:changed :type}` |
| `edges init` \| `edges rebuild` | — | no-op informado: `{:changed false :derived true :message … :nodes :edges …}` |

### predicates

| subcomando | opciones | `:data` |
|---|---|---|
| `predicates add NAME` | `--axis A [--description D]` | `{:changed :predicate {:name :axis :description}}` |
| `predicates list` | — | `{:count :predicates […]}` |
| `predicates show NAME` | — | la definición |
| `predicates validate [NAME]` | — | validación |
| `predicates remove NAME` | — | `{:changed …}` |

### graph

> **Vivo (2026-12-13):** el grupo `graph` de hoy es `graph data [--relation R] [--kind K] [--limit N]`,
> `graph cycles [--relation R] [--limit N]`, y las consultas por nodo `graph node ID`,
> `graph edges-from NODE`, `graph edges-to NODE`, `graph neighbors NODE [--relation R]` y
> `graph descendants NODE --relation R` (cierre transitivo de una relación, sin repetir un ciclo) y
> `graph parent NODE --relation R` (los nodos que alcanzan NODE en un paso sobre R, el reverso de un
> paso de `descendants`), `graph roots --relation R` (las cimas de R: nodos que alcanzan a otro por R
> y que nadie alcanza por R — un nodo fuera de R no es cima suya y un ciclo cerrado no tiene ninguna) y
> `graph export [-o FILE] [--relation R]` (el grafo entero como node-link portable
> `{"directed" "multigraph" "graph" "nodes" "links"}`, `lib/analysis/io`; con `-o` lo escribe bajo la raíz
> y responde `{:path :nodes :links}`), `graph find TEXT [--kind K] [--limit N]` (los nodos cuyo id o etiqueta contiene TEXT, sin distinguir
> mayúsculas, mejor coincidencia primero: etiqueta exacta, prefijo de etiqueta, id exacto, y el resto),
> `graph path FROM TO [--relation R] [--directed]` (`{:from :to :path :length}`, `:path` nil si no hay),
> `graph order [--relation R]` (`{:layers :order}`, ciclo ⇒ `graph/cycle`),
> `graph components [--relation R]` (`{:components :isolated}`) y
> `graph similar ID [--relation R] [--limit N]` (`{:node :similar [{:id :shared}]}`);
> todas leen las declaraciones del proyecto
> (`bases/cli/src/kimun/cli/commands/graph.cljc`): `data` devuelve `{:nodes :edges :stats}` del mismo
> `(graph-data …)` que sirve `GET /api/graph` —nodos `{:id :label :kind :semantics :types}` (`:types` lista todas las clases del nodo: una por `isa` o binding; un nodo `prop:<id>` es `kind: proposition` y trae `vocab.rdf/subject`, `predicate` y `object` de la proposición que reifica), aristas
> `{:id :source :target :relation :context :at}` con `:relation` calificada (`contexto/nombre`) y
> `:stats {:nodes :edges :returned-nodes :returned-edges :relations :kinds}`— y `cycles` devuelve los
> caminos `[[id]]` que cierran un ciclo, sin nombrar la relación. Las consultas por nodo devuelven
> `{:node :count :edges [{:node :relation :context :at :proposition}]}` (`edges-from`, `edges-to`),
> `{:node :out :in}` (`node`, con `graph/missing` (1) si el grafo no nombra ese nodo),
> `{:node :relation :count :neighbors [{:node :relation :direction}]}` y
> `{:node :relation :count :descendants [id]}`; recorren el grafo entero, no la vista recortada. Las filas de abajo son de la era del
> store y describen la superficie anterior al 2026-12-02.

Lecturas puras sobre el grafo (`--snapshot FILE` lee un snapshot en vez del store). Salvo `--snapshot`, `--local` limita la lectura al store actual; sin él, los stores enlazados alcanzables entran calificados por nombre de enlace (v1). Nada se escribe salvo el fichero de `snapshot save`, `export -o` e `ingest-sldb -o`; las rutas de salida no son absolutas.

| subcomando | opciones | `:data` |
|---|---|---|
| `graph get ID` | `--snapshot F` | `{:id :type :semantics :facets :edges}`; desconocido ⇒ `graph/missing` (1) |
| `graph list` | `--type T` | `{:count :nodes [id]}` |
| `graph query` | `-f FILE.json` | `{:count :nodes […]}`; consulta malformada ⇒ `graph/bad-query` (3) |
| `graph neighborhood ID` | `--depth N` (1), `--direction both\|incoming\|outgoing`, `--relation R` | `{:node :depth :direction :nodes [id]}` |
| `graph path FROM TO` | `--directed`, `--relation R \| --all-relations` | `{:from :to :length :path [id]}`; sin ruta ⇒ `graph/empty` (1) |
| `graph cycles` | `--limit N` (10), `--relation R` | `{:count :cycles [[id]]}`, con los caminos como listas de ids |
| `graph order` | `--relation R` | `{:order [id] :layers [[id]]}`; ciclo ⇒ `graph/cycle` (3) |
| `graph components` | `--type T`, `--relation R` | `{:count :components [[id]]}` |
| `graph central` | `--metric pagerank\|betweenness\|degree\|in_degree\|out_degree` (pagerank), `--limit N` (20), `--kind` (nombre v1 de `--metric`), `--type T` | `{:metric :nodes [{:id :score}]}` |
| `graph isolated` | `--type T`, `--relation R` | `{:count :nodes [id]}` |
| `graph similar ID` | `--limit N` (10), `--type T`, `--relation R` (por defecto `tagged_as`) | `{:node :nodes [{:id :shared}]}` |
| `graph snapshot save FILE` | `[--local]` | `{:path :nodes :edges :types :relations}` |
| `graph snapshot load FILE` | — | igual (no abre store) |
| `graph export` | `-o FILE [--local]` | node-link (`{"directed" "multigraph" "graph" "nodes" "links"}`) o resumen |
| `graph ingest-sldb FILE` | `-o OUT` | convierte un export semántico (contrato `sldb_kgdb_semantic_export` v2) |

### grep

Búsqueda de contenido sobre los archivos del proyecto, en Clojure puro (sin subproceso `rg`/`grep`): el reemplazo del `rg` que un consumidor hacía por su cuenta. Es la misma operación en las cuatro superficies —SDK `(grep pattern opts)`, CLI, MCP `kimun_grep` y `GET /api/grep`— y no abre sesión ni escribe nada.

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `grep PATTERN` | `[--glob G]…`, `--literal`, `--ignore-case`, `--context N`, `--limit N` | `{:matches [{:path :line :column :text :before […] :after […]}] :files-searched n :truncated bool}`: `PATTERN` es una regex salvo `--literal` (cadena fija); `--glob` (repetible) filtra por los globs de kimun (`*`/`?` en un segmento, `**`, `[…]`, `{a,b}`); `--context N` trae N líneas antes/después de cada coincidencia (recortadas en los bordes del archivo); `--limit N` corta las coincidencias y `:truncated true` lo dice. La lista de archivos es la del proyecto (git: `ls-files` con `--cached --others --exclude-standard`, o el recorrido si no hay repo; nunca `.git`/`.kimun`), los binarios (byte NUL) se saltan y el orden es determinista (ruta, línea; columna 1-based de la primera coincidencia de la línea). Regex malformada u opción inválida ⇒ `cli/usage` (6) |

### fields

Campos de un documento que tiene una `(def-projection …)` en el proyecto (`DOC` es su ruta
relativa a la raíz, p. ej. `docs/a.md`); sin store, la sesión se abre en memoria y de solo
lectura para `get`.

| subcomando | opciones | notas |
|---|---|---|
| `fields get DOC CAMPO` | — | lee el campo con su proyección; data `{:doc :projection :model :field :path :value}` (alias `show`); un documento sin proyección o un campo ausente son `docs/missing` / `fields/missing` |
| `fields set DOC CAMPO VALOR` | — | escribe el valor a través de `(write-projection!)` (JSON o YAML si el texto lo es); `create` y `update` son alias del mismo comando |
| `history list` | `[--group G] [--actor A] [--path P] [--since ISO]` | las actividades de procedencia que registra cada escritura (`refs/kimun/activities`, o `.kimun/activities/` sin git; nunca en el árbol de trabajo), de la más antigua a la más nueva: `{:root :count :activities [{:id :actor :op :at :reason? :group? :reverts? :entries [{:path :before :after :created-dirs}]}]}` con `:before`/`:after` `{:sha256 :git-blob}` o `:absent` |
| `history show ID` | `ID` | una actividad por id (`write/not-found`, exit 1, si no existe) |
| `history revert` | `ID \| --group G [--actor A] [--reason R]` | revierte LIFO validando primero cada `:after` contra el disco: si algo cambió, `write/conflict` (exit 4) con un diff unificado por archivo y no escribe nada; si ya estaba revertida, responde `:already-reverted`. La reversión es en sí una actividad con `:reverts` |
| `edit FILE` | `--edits EDN` \| `-f FILE` (uno de los dos), `--expected-hash H` (obligatorio), `[--actor A] [--reason R] [--group G]` | aplica reemplazos exactos `[{:old s :new s :replace-all? bool}]` a un archivo existente sobre una sola foto del contenido, vía el SDK `edit-file!` (K3): cada `:old` debe aparecer exactamente una vez (salvo `:replace-all?` en la edición), sin solapes; si el exacto falla van los respaldos —líneas recortadas, espacios normalizados, indentación flexible, comillas tipográficas a ASCII—, cada uno aún único y rechazado si abarca más del doble de líneas que `:old`; `:data` trae `:matchers` (el respaldo que usó cada edición), `:replacements`, `:diff` y `:activity` (queda registrado y `history revert` lo deshace). Sin hash o hash viejo ⇒ no escribe nada (`cli/usage` / `authoring/conflict`, exit 4); errores de edición tipados `edit/missing` (1), `edit/ambiguous` (2), `edit/overlap`, `edit/span-too-large`, `edit/invalid` (3), siempre nombrando el índice |


### declare

| subcomando | opciones | `:data` |
|---|---|---|
| `declare read` | `[FILE…]` (rutas relativas al cwd; sin ellas, los `*.clj` bajo `kimun/` del cwd, recursivo y por ruta; sin carpeta o vacía, respuesta vacía y `:ok true`; sin store), `--declared-only` | `{:files [{:file :context :relations :propositions :readings}] :summary {:files :relations :propositions} :readings [{:pattern :at :context :matched :propositions :errors}] :read-propositions [p…] :reading-errors [{:path :pattern :at :type :message}]}`; el resumen suma `:readings :read-propositions :reading-errors` (cuentas) solo si el proyecto declara lectores. Con `(reading (files PATRÓN) LECTOR)` (`diseno-leer.md`) los archivos del proyecto que calzan con PATRÓN (la lista de git, si no el recorrido; nunca los generados ni los de `kimun/`) se leen cada vez que se pregunta: el lector recibe `doc` `{:path :front :sections :text}` (y `:ids`, `{ruta id}` de los documentos del proyecto que declaran `id`, si la lectura se registró con `:ids`: `(reading (files PATRÓN) LECTOR :ids)`) y las proposiciones que declara salen en `:read-propositions` con `:source {:path}` y `:sources`; la misma proposición declarada a mano y leída es una (conserva su `:at`). Un lector que falla en un archivo (lanza, tarda más del límite, emite algo inválido, el archivo no se lee) no tumba a los demás: su fila va en `:reading-errors` y ese par no aporta nada; `--declared-only` no corre lectores. `terms`, `about`, `anchors` y el `ask` de `generate` ven declaradas y leídas juntas y traen `:reading-errors` solo si los hubo. Un `(reading …)` mal formado es `declare/bad-reading` (3). Evalúa los archivos como **un conjunto** (Clojure aislado en `sci`, `docs/v2/drafts/diseno-evaluar.md`): un contexto puede traer relaciones y funciones públicas (`defn`/`fn`, no otros `def`) de otro del mismo conjunto con `(ns b (:require [a :refer [isa helper]] [c :as c]))`, evaluados en orden de dependencias; `:r` es `"contexto-que-la-define/nombre"` y muestra las proposiciones `{:r :a :b :context :at {:file :line} :id}` (`:r` y `:context` cadenas; `:a` y `:b` nodos etiquetados, iguales en JSON y EDN: `{:term "x"}`, `{:proposition id}`, `{:anchor …}`, `{:files …}` o un literal escalar; un vector o mapa como argumento es `declare/bad-node`); no escribe nada. Archivo ausente ⇒ `declare/missing` (1); un archivo que no evalúa ⇒ `declare/*` (3, p. ej. `declare/relation-redefined`, y del conjunto `declare/unknown-context`, `declare/duplicate-context`, `declare/require-cycle`, `declare/unknown-relation`, `declare/relation-conflict`; también `declare/reserved-context` para un `ns` como `clojure.core`, `user` o `kimun.declare.*`, `declare/bad-locator` si un `(at …)` está mal formado y `declare/timeout` si un archivo tarda más del límite: 10 s por archivo, o `$KIMUN_DECLARE_TIMEOUT_MS`) con `:file` y `:line`. Con FILE bajo `kimun/`, los contextos que requieren y que ningún FILE define se buscan en el resto de `kimun/` y se cargan como dependencias; la respuesta los lista en `:required [rutas]` (solo si hubo; también en `anchors`, `terms` y `about`) y `:files` solo trae los FILE nombrados |
| `declare anchors` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`), `--since COMMIT`; sin store | `{:files :anchors [{:proposition :role :r :other :anchor {:path :locator} :kind :declared-at {:file :line} :status :candidates :opened :hash? :before? :reason? :why?}] :summary {:files :anchors :opened :by-status} :since :pointer :head}`. Evalúa los archivos y, para cada `(at …)` usado como `:a` o `:b`, lo resuelve contra los archivos del proyecto (el cwd) con las lenguas de `kimun.languages.interface.languages` (las formas las documenta `kimun.anchoring.interface.declared`): `(at "r")` es el archivo entero, de cualquier tipo; en Markdown, `(at "r" [TÍTULOS])` una sección (`"T"` o `["T" K]`, K 1-based), `(at "r" [TÍTULOS] {:type T :n N})` un bloque (`N` 1-based) y `(at "r" [TÍTULOS] {:type T :n N} [S E])` un rango de grafemas del texto del bloque (fin excluido), con `kimun.markdown.interface.anchors`; en `.clj`/`.cljc`, un selector de un solo par `(at "r" {:defn "nombre"})` (también `:def`, `:ns`, `:docstring` y `:ns-docstring`) de un elemento de nivel superior, sin formas descartadas, citadas, condicionales de lector ni anidadas, con rango de líneas y huella canónica de la forma, con `kimun.clojure.interface`; en Python/JS/TS/TSX/SQL, `(at "r" {:symbol "Foo.bar"})` o `{:docstring "Foo.bar"}` con `kimun.code.interface`. Un localizador interno sobre un archivo que ninguna lengua acepta queda `:unsupported` (el archivo entero se puede anclar igual). Sin comparación (`:since` nil): `:resolved \| :unresolved \| :file-missing`. Con `--since`, o con el puntero válido de `.kimun/seen.edn` en el cwd (`:pointer`), git dice qué archivos cambiaron y solo esos se abren: `:anchored \| :mutated \| :ambiguous \| :missing` (con `:candidates`, sin elegir) o `:unknown` con `:reason`; un archivo no cambiado sale `:anchored` con `:opened false`. Un localizador interno de Markdown sobre un archivo que no es `.md` es `:unsupported`; en `.clj`/`.cljc` solo se acepta `{:defn "nombre"}` (con una clave y nombre no vacío). Dos definiciones del mismo nombre dejan el ancla `:ambiguous` con todas como candidatas, sin elegir; mover la definición conserva la huella y sale `:anchored`, editar el cuerpo sale `:mutated` y borrarla bajo `--since`, `:missing`. Localizador mal formado ⇒ `declare/bad-locator` (3) con `:file` y `:line`; errores `git/*` como `stores changed`; no escribe nada |
| `declare add` | `--to ARCHIVO`, `--context NOMBRE`, `--by NOMBRE`, `--entry NOMBRE` (autor de la forma: `$KIMUN_AUTHOR`, `git config user.name` o `kimun-<entry>`), `'FORMA'` | agrega el texto de FORMA (exactamente una forma, leída con el lector; varias o ninguna es `cli/usage`; en una línea nueva al final) a un archivo de declaración; con `--context` y sin el archivo, lo crea con su `(ns NOMBRE)`; si el archivo existe y `--context` no es su `ns`, `cli/usage`; sin archivo ni `--context`, `cli/usage`. Antes de escribir evalúa en memoria el conjunto con la forma (el proyecto `kimun/` si ARCHIVO cuelga de él, si no ese archivo solo): si no evalúa devuelve el error `declare/*` y no escribe; si la forma no aporta proposición ni relación nuevas, `:added false` con `:reason` y no escribe. Escritura atómica (temporal + renombrado) y solo de ese archivo: una de las dos escrituras del grupo. Data `{:file :added :propositions [las nuevas] :relations [nombres nuevos]}` |
| `declare remove` | `--to ARCHIVO`, `'FORMA'` | saca del archivo la forma de nivel superior que coincide con FORMA (la última coincidencia estructural, ignorando la metadatos de firma `^{:by … :at …}`) y deja el resto del texto; git guarda la historia (no hay forma de retractación). Antes de escribir evalúa el proyecto sin esa forma: si no evalúa devuelve el error `declare/*` y no escribe. Sin coincidencia, `:removed false` con `:reason` y no escribe. Escritura atómica y solo de ese archivo. Data `{:root :file :removed :propositions [las que se van] :relations [las que se van] :declarations [las que se van]}`; `declare/missing` si el archivo no existe, `cli/usage` si FORMA está vacía o hay más de una, o falta `--to` |
| `declare terms` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`; sin store) | `{:root :terms [{:term :count :ancestors :implicit}] :files :summary {:terms :implicit}}`. Todos los términos `{:term}` de las proposiciones, ordenados, con cuántas proposiciones los nombran y sus ancestros por puntos (`UI.view.dashboard` → `UI.view`, `UI`); un ancestro que nadie escribió sale con `:count` 0 e `:implicit true`. No interpreta el nombre de ninguna relación; no escribe nada |
| `declare about` | `TÉRMINO [FILE…] [--exact]`, `--path RUTA [FILE…]` o `--proposition ID [FILE…]` (RUTA relativa al cwd y traducida a la raíz, fuera de ella es `cli/usage`, nunca se abre; `--exact` solo con término); sin store | Con término: `{:root :term :exact :levels 1 :results [{:via :term :proposition :side :matched :other}…{:via :proposition :proposition :side :about :other}] :files :summary}`. Las proposiciones donde el término aparece como `:a` o `:b` (por defecto también los más específicos: `UI.view` incluye `UI.view.dashboard`; `--exact` no), con el lado y lo que hay al otro; después, un solo nivel, las proposiciones que tienen como término a una ya incluida (`:via :proposition`). Con `--path`: `{:root :path :results [{:via :anchor\|:files :proposition :side :other :locator?\|:pattern?}] :files :summary}`: las proposiciones con un `(at …)` sobre esa ruta y las con un `(files patrón)` que la cubre (`*` y `?` dentro de un segmento, `**` entre segmentos, `[abc]`/`[a-z]` un carácter del conjunto —nunca `/`— y `{a,b}` cualquiera de sus alternativas); varias clases por varios patrones dan varias filas. `--path` es la opción compartida con `docs create`. Sin `--path` ni término ⇒ `cli/usage`; no escribe nada |
| `declare members` | `'PATRÓN'` relativo a la raíz (un solo argumento, más es `cli/usage`; sin store; no lee declaraciones) | `{:root :pattern :members [ruta…] :files-from :git\|:walk :summary {:members}}`. Las rutas del proyecto que calzan con el patrón, expandidas ahora y nunca guardadas. La lista del proyecto sale de git (`ls-files --cached --others --exclude-standard`, los que existen) cuando el cwd es un repositorio, y del recorrido del directorio (sin `.git` ni `.kimun`) si no; `:files-from` lo dice. No escribe nada |
| `declare generate` | `[--check]`; sin FILE (trabaja sobre el proyecto `kimun/`; un FILE es `cli/usage`); sin store | `{:root :check :files [{:path :status :bytes :declared-at {:file :line}}] :summary {:files :created :updated :unchanged}}` (más `:orphans [rutas]` cuando las hay). Corre las recetas de cada `(generated RUTA RECETA)` de las declaraciones (`diseno-generar.md`) y escribe cada archivo (escritura atómica, crea directorios; dos corridas seguidas dan los mismos bytes). Solo escribe rutas declaradas, dentro de la raíz, nunca bajo `kimun/`, `.git/` ni `.kimun/` ni a través de un enlace simbólico que salga de la raíz o entre en esos lugares (`declare/bad-generated`, sin escribir nada). Se corren todas las recetas antes de escribir: si una falla (`declare/bad-recipe` si no devuelve cadena, `declare/recipe` si lanza, `declare/timeout`) o una ruta se rechaza, no se escribe ninguno. Un archivo generado cuya receta desapareció es `:status :orphan` (se detecta por `.kimun/generated-manifest.edn` y, sin store, por las declaraciones de `git HEAD`; nunca se borra solo) y se lista en `:orphans`. Con `--check` no escribe y `:status` es `:missing\|:differs\|:same\|:orphan` (`:summary` con esas claves); si alguno no es `:same` la respuesta es el fallo `declare/generated-differs` (exit 3, como `include/drift`) con los mismos datos. `declare about --path RUTA` de un archivo generado incluye una fila `:via :generated`; de un archivo leído, filas `{:via :source :proposition p}` con lo que ese archivo dice |
| `declare preview` | `[PATH…]` (relativos al cwd y normalizados a la raíz; sin PATH, todas las recetas declaradas) | `{:root :files [{:path :text :bytes :declared-at {:file :line} :projection}] :summary {:files :bytes}}`; cada fila lleva además `:blocks` si la receta devolvió bloques, y la respuesta `:reading-errors` si algún lector falló. Corre las recetas en memoria (no escribe nada, no valida el destino como `generate`) y valida antes las rutas seleccionadas (`declare/bad-generated`); un PATH vacío es `cli/usage` |

**Raíz del proyecto** (los ocho comandos de `declare`): el directorio más cercano, subiendo desde el cwd, que contiene la carpeta `kimun/`; si ninguno la tiene, la raíz del repositorio git del cwd; si tampoco, el cwd. Las rutas de `(at …)`/`(files …)`, las de `members`, `--path` y las de salida son relativas a esa raíz; un FILE, `--to` o `--path` dado se interpreta relativo al cwd. Cada respuesta lleva `:root` (ruta absoluta). El puntero `.kimun/seen.edn` de `anchors` se busca en la raíz.

### serve

`serve [start] [--port N] [--host H] [--token T] [--cors] [--max-body BYTES]`. Bloquea hasta interrupción; def. `127.0.0.1:8787` y cuerpo hasta 2 MiB (SERVE-4, dueño 2026-12-16); `--max-body BYTES` lo cambia y un cuerpo mayor es 413. `--token` (o `$KIMUN_SERVE_TOKEN`) exige `Authorization: Bearer TOKEN` (comparación en tiempo constante). Contrato de seguridad (evidencia `runs/subagents/2026-11-16-serve-seguro/`):

- **Arranque.** Un `--host` que no sea loopback (`127.0.0.0/8`, `::1`, `localhost`) sin token no arranca (`cli/usage`); `--token ""` o variable vacía es `cli/usage`, no «sin auth»; `--cors` sin token es `cli/usage`. No hay `--insecure`.
- **Rutas confinadas al proyecto** (solo HTTP; la CLI no cambia). La raíz es el cwd del servidor. Un parámetro que nombra un archivo (`path` de `/docs`, `/docs/create`, `/docs/track`) se rechaza si es absoluto, trae `..`, nombra `.git` o `.kimun`, o —tras seguir enlaces simbólicos, también los rotos— sale de la raíz; en las rutas que escriben, `name`, `id`, `doc` y `model` (a cualquier profundidad del cuerpo) no admiten `/`, `\` ni `.`/`..`. Rechazo: 400 `serve/path-outside-project`, sin leer ni escribir nada. Un solo punto de validación (`kimun.surface.http.guard`), declarado por ruta con `:paths`.
- **Sin token (solo loopback):** `Host` debe ser un nombre/IP loopback con el puerto del servidor (si no, 403 `serve/host-not-allowed`); un `Origin` que no sea el propio se rechaza en toda ruta salvo `/health` (403 `serve/origin-not-allowed`); todo `POST` con cuerpo exige `Content-Type: application/json` (415 `serve/unsupported-media-type`).
- **Con token:** no se mira `Host` (puede haber nombre público o proxy); `Origin` ajeno se rechaza salvo con `--cors`, que es lo único que lo relaja; el `Content-Type` JSON se exige igual.
- Orden: `OPTIONS` (404 sin `--cors`), `Host`, `Origin`, 401, 405/404, 415, 400 (cuerpo o ruta fuera del proyecto).

### mcp

`mcp`: un servidor MCP (Model Context Protocol) por stdio sobre los comandos que ya existen; no tiene opciones. Se arranca como proceso hijo del cliente (`kimun mcp`, con el directorio de trabajo del proyecto): lee de stdin un mensaje JSON-RPC 2.0 por línea, escribe una línea por respuesta en stdout y nada más (registros y errores propios, solo por stderr). EOF en stdin termina con 0. Implementa `initialize`, `notifications/initialized`, `ping`, `tools/list` y `tools/call`; declara solo `capabilities {tools {}}`. Método desconocido `-32601`, JSON inválido `-32700`, parámetros inválidos (herramienta desconocida, argumento fuera del esquema, de otro tipo o faltante) `-32602`; una notificación (sin `id`) nunca se responde.

Las herramientas son una tabla de datos (`kimun.mcp.mcp/tools`, como las rutas de `serve`): `{:name :description :inputSchema :argv :read-only}`. `tools/call` traduce los argumentos a argv y llama a `kimun.cli.main/run` (inyectada por el comando) con el cwd del servidor; el **envelope tal cual** va como JSON en `content [{type "text" text …}]`, con `isError true` si `:ok` es false (un fallo del comando no es un fallo del protocolo). Los tipos del esquema son `string`, `boolean`, `array` de `string`, `integer` y `number` (`limit` de las herramientas del grafo es el primer argumento numérico, 2026-12-13). Los nombres de archivo se pasan a la CLI sin abrirlos. No hay forma de ejecutar un comando fuera de la tabla.

| Herramienta | Argumentos | Comando |
|---|---|---|
| `kimun_declare_read` | `files?`, `declared_only?` | `declare read [FILE…] [--declared-only]` |
| `kimun_declare_anchors` | `files?`, `since?` | `declare anchors [FILE…] [--since C]` |
| `kimun_declare_terms` | `files?` | `declare terms [FILE…]` |
| `kimun_declare_about` | `term`, `path` o `proposition` (uno), `exact?`, `files?` | `declare about TERM [FILE…] [--exact]` / `--path PATH` / `--proposition ID` |
| `kimun_declare_members` | `pattern` | `declare members PATTERN` |
| `kimun_changed` | `since?` | `stores changed [--since C]` |
| `kimun_seen` | — | `stores seen` |
| `kimun_health` | — | `stores health` |
| `kimun_declare_generate_check` | — | `declare generate --check` (solo lectura; falla con exit 3 si algo difiere) |
| `kimun_declare_generate` | — | `declare generate` (escribe los archivos generados) |
| `kimun_declare_add` | `to`, `form`, `context?` | `declare add --to FILE FORM [--context N]` (escribe en un archivo de declaración) |
| `kimun_declare_remove` | `to`, `form` | `declare remove --to FILE FORM` (escribe; `:removed false` si no hay forma que coincida) |
| `kimun_models_list` | — | `models list` (nombre, clase, forma, campos y cuántos documentos liga y lee) |
| `kimun_models_add_field` | `name`, `term`, `key`, `placement`, `title?` | `models add-field NAME TERM --key K --placement P [--title T]` |
| `kimun_models_remove_field` | `name`, `term` | `models remove-field NAME TERM` (escribe) |
| `kimun_models_show` | `name` | `models show NAME` |
| `kimun_models_check` | `name?` | `models check [NAME]` |
| `kimun_graph_data` | `relation?`, `kind?`, `limit?` (número) | `graph data [--relation R] [--kind K] [--limit N]` |
| `kimun_graph_node` | `node` | `graph node NODE` |
| `kimun_graph_neighbors` | `node`, `relation?` | `graph neighbors NODE [--relation R]` |
| `kimun_graph_descendants` | `node`, `relation` | `graph descendants NODE --relation R` |
| `kimun_graph_cycles` | `relation?`, `limit?` (número) | `graph cycles [--relation R] [--limit N]` |
| `kimun_graph_roots` | `relation` | `graph roots --relation R` |
| `kimun_graph_export` | `relation?` | `graph export [--relation R]` |
| `kimun_graph_parent` | `node`, `relation` | `graph parent NODE --relation R` |
| `kimun_graph_path` | `from`, `to`, `relation?`, `directed?` | `graph path FROM TO [--relation R] [--directed]` |
| `kimun_graph_order` | `relation?` | `graph order [--relation R]` |
| `kimun_graph_components` | `relation?` | `graph components [--relation R]` |
| `kimun_graph_similar` | `node`, `relation?`, `limit?` (número) | `graph similar ID [--relation R] [--limit N]` |
| `kimun_grep` | `pattern`, `glob?` (arreglo), `literal?`, `ignore_case?`, `context?`, `limit?` (números) | `grep [--glob G]… [--literal] [--ignore-case] [--context N] [--limit N] -- PATTERN` |
| `kimun_search` | `query`, `k?`, `class?` | `search QUERY [--k N] [--class C]` (ranker por defecto: `hybrid` si el adaptador de embeddings está activo, si no `bm25`) |
| `kimun_search` (eval) | `questions`, `k?`, `class?`, `depth?` | `search --eval FILE [--k N] [--class C]` → `{n hit-at-1 hit-at-k mrr tag-hit-at-k}` |
| `kimun_graph_find` | `text`, `kind?`, `limit?` (número) | `graph find TEXT [--kind K] [--limit N]` |
| `kimun_declare_preview` | `paths?` | `declare preview [PATH…]` |
| `kimun_eval` | `code` | `eval --read-only -- CODE` |
| `kimun_eval_write` | `code` | `eval -- CODE` (el único `readOnlyHint: false` junto con `declare_add`/`declare_generate`) |
| `kimun_sexpr_catalog` | — | `(sdk-catalog)` por `eval --read-only` |
| `kimun_code_catalog` | — | `code catalog` |
| `kimun_code_eval` | `code` | `code eval CODE` (SCI aislado, subproceso) |
| `kimun_plugins_list` | — | `plugins list` |
| `kimun_types_list` | — | `types list` |
| `kimun_types_check` | — | `types check` |
| `kimun_types_compact` | `paths?` | `types compact [PATH…]` |
| `kimun_history_list` | `group?`, `actor?`, `path?`, `since?` | `history list [--group G] [--actor A] [--path P] [--since ISO]` |
| `kimun_history_show` | `id` | `history show ID` |
| `kimun_history_revert` | `id` o `group`, `actor?`, `reason?` | `history revert ID \| --group G [--actor A] [--reason R]` (escribe) |
| `kimun_edit_file` | `path`, `edits` (EDN: lista de `{:old :new :replace-all?}`), `expected_hash`, `actor?`, `reason?`, `group?` | `edit FILE --edits EDN --expected-hash H [--actor A] [--reason R] [--group G]` (escribe; actividad revertible) |

La tabla nombra las **46** herramientas que `tools/list` anuncia hoy (medido el 2026-12-15:
46 —45 hasta la generación por miembros, más `kimun_search` de K6; el 2026-12-13 eran 29), y `tools/list` es la autoridad. El protocolo contesta `initialize` con
`protocolVersion 2024-11-05` y `serverInfo {name kimun, version <VERSION>}`, y `tools/call`
devuelve el envelope de siempre como `content[{type text, text "<json>"}]`.

**Extensiones de proceso** (dueño, 2026-12-15; `bases/mcp/src/kimun/mcp/extension.cljc`):
`kimun mcp --extension 'CMD ARGS'` (repetible) arranca CMD, que es a su vez un servidor MCP por
stdio —no hay protocolo propio—, le hace `initialize` y `tools/list` y monta sus herramientas junto
a las de kimun; `tools/call` de una de ellas se reenvía al proceso y su `result` vuelve tal cual.
`:read-only` es la anotación estándar `readOnlyHint` que declara la extensión. Un nombre que choca
con una herramienta de kimun no se monta (aviso por stderr); una extensión que no arranca o no
contesta en 30 s no monta nada; una que muere o no contesta una llamada da el error JSON-RPC
-32603 con `data {type mcp/extension-failed, extension CMD}` y el servidor sigue. Las herramientas
de una extensión no entran en la cuenta de la tabla (son del proceso, no de kimun).

Lo que supone del protocolo (sin poder contrastarlo con la especificación): `tools/list` devuelve `{tools [{name description inputSchema annotations {readOnlyHint bool}}]}`; `tools/call` recibe `{name arguments}` y devuelve `{content [{type "text" text}] isError bool}`; `initialize` devuelve `{protocolVersion capabilities serverInfo {name version}}`, con la versión pedida si es `2024-11-05`, `2025-03-26` o `2025-06-18`, y `2024-11-05` si no; `ping` devuelve `{}`; las notificaciones (sin `id`) y las respuestas del cliente nunca se contestan; un método desconocido es `-32601` y unos `params` inválidos `-32602`; no hay lotes JSON-RPC (un arreglo es `-32600`); un valor de cadena (suelto o dentro de un arreglo) que empieza por `-` es `-32602` y `run` no se llama, para que ninguna herramienta reciba opciones que su esquema no declara.

### resident

`resident [status|stop|start]` levanta un servidor de sesión por proyecto (socket y lock en
`/run/user/<uid>/kimun-resident/<hash>/`, `--idle-ms` para apagarlo solo). `kimun <grupo> …`
lo usa cuando está vivo, y **eso congela el mapa de grupos del arranque**: un grupo añadido
después no existe para el residente hasta que se reinicia. Comprobado el 2026-12-13 con el
grupo `graph` recién escrito — en proceso fresco `graph data` contesta `:ok true`,
`stats-nodes 5779`; por `bin/kimun` con el residente viejo, `cli/usage: unknown subcommand`
(sin subcomandos conocidos).

Desde el 2026-12-14 el cliente no repite esa respuesta: `client/stale-answer?` reconoce las dos
clases de respuesta que no son veredictos sobre `argv` — el `cli/usage` de comando desconocido
(exit 6) y un fallo de carga del propio proyecto (`graph/bad-object-kind`,
`graph/undeclared-relation`, exit 3) — avisa por stderr (`kimun: the resident could not answer
(…); running locally`) y ejecuta el mismo `argv` en proceso. Y si el `ping` del residente anuncia
sus `:groups` (los del arranque) y el grupo pedido no está, ni siquiera reenvía: ejecuta en
proceso sin aviso. `resident status` informa además los `:groups` del residente y, si le faltan
grupos locales, `:missing-groups` y `:stale? true`. `resident stop` deja de ser
necesario para obtener una respuesta correcta; sigue siéndolo para que el residente cargue el
mapa de grupos nuevo y vuelva a atender él, y vale para cualquier cara nueva que se agregue a
`groups` en `main.cljc`.

### Recorrido observable de una mutación

`bash scripts/tour_mutation.sh` demuestra con la CLI, en un proyecto temporal,
que kimun ve una mutación y la lleva hasta quedar reconciliada: reposo →
archivo editado (`source/mutated`, health `needs-human` con `:next` de
inspección) → consulta de lo que cambió y **decisión explícita que el guion simula**
(ninguna persona revisa el cambio; ejecuta una de las `:actions`) → `ok` → la misma fuente bajo otro parser (`contract/changed`, health
`degraded` con `:next "run: kimun stores update"`: reparación sin decisión) →
`stores update` → `ok` → archivo movido (`source/missing`; la ausencia no termina
la unidad) → `docs reanchor` (mismo `:tree`) → dos
latidos. Comprueba con sha256 del árbol del store que `stores sense`,
`stores health` y `stores heartbeat` no escriben. Requiere el pod tree-sitter para
el tramo K6 (sin él lo omite y lo dice). No promete la vista del circuito más
allá del nivel documento, ni unidades debajo del documento, ni que kimun detecte
movimientos: el sensor informa ausencia y el actor declara. Evidencia:
`runs/subagents/2026-11-15-TV1/` (transcript y prueba `tour-test`).

## 4. Rutas de `serve`

Tabla de rutas como datos en `bases/http/src/kimun/http/routes.cljc`; cada ruta delega en un comando
de §3 o en una vista de `face/http/views.cljc`. La tabla vigente (2026-12-14):

| método | ruta | qué hace |
|---|---|---|
| GET | `/health` | `stores health`, siempre 200 con `{:status :verdict :moved :loose :missing}` |
| GET | `/doctor` | `doctor` (con `?only=` para una sección): salud del proyecto y de sus declaraciones |
| GET | `/stores/sense` | envelope de `stores sense`, sin transformar |
| GET | `/stores/health` | envelope de `stores health`, sin transformar |
| GET | `/detector/status` | foto del detector residente de mutaciones |
| POST | `/detector/tick` | avanza el detector residente un ciclo (escribe) |
| GET | `/schema`, `/graph`, `/lint`, `/ast` | vistas de proyección y análisis sobre las declaraciones |
| POST | `/save` | guarda bloques editados de un documento (escribe; `doc` en la query) |
| GET | `/fields`, `/extract`, `/render` | campos, payload y Markdown de un documento con proyección |
| GET | `/plugins` | `plugins list` |
| GET | `/types/check` | `types check` |
| GET | `/db/summary` | `eval "(summary)"` |
| POST | `/db/query` | consulta Datalog/S-expression de solo lectura |
| GET | `/api/catalog` | `eval --read-only "(sdk-catalog)"` |
| POST | `/api/eval` | evalúa una S-expression (escribe) |
| GET | `/api/graph`, `/api/types`, `/api/plugins` | grafo, informe de tipos y plugins |
| GET | `/api/graph/node`, `/api/graph/edges-from`, `/api/graph/edges-to`, `/api/graph/neighbors`, `/api/graph/descendants`, `/api/graph/parent`, `/api/graph/roots`, `/api/graph/cycles`, `/api/graph/export`, `/api/graph/find`, `/api/graph/path`, `/api/graph/order`, `/api/graph/components`, `/api/graph/similar` | cada uno el envelope de su subcomando `kimun graph` (ver la lista de parámetros abajo) |
| GET | `/api/models`, `/api/models/show`, `/api/models/check` | `models list`, `models show` (`?name=`) y `models check` (`?name=`) |
| GET | `/api/grep` | `grep` (`?pattern=`, `glob=` repetible, `literal=`, `ignore-case=`, `context=`, `limit=`) |
| GET | `/api/search` | `search` (`?q=`, `k=`, `class=`; K6: términos del grafo rankeados) |
| POST (cuerpo) | `/api/eval`, `/api/author/save`, `/api/author/declare`, `/api/author/edit`, `/api/history/revert`, `/save`, `/detector/tick`, `/db/query` | ver «Cuerpo y costo de parseo» abajo |

**Cuerpo y costo de parseo en `serve` (SERVE-4).**
**Decidido (dueño, 2026-12-16: «dale nomas» a la opción recomendada):** 2 MiB por defecto
(`kimun.http.core/default-max-body`), configurable con `serve --max-body BYTES` (positivo, si no
`cli/usage`); un cuerpo mayor es 413 antes de correr el handler. Antes regía el de http-kit, 8 MiB. El cuerpo se lee entero a un string
(`body-text`) y se parsea una vez (JSON con cheshire en `/api/*` vía `parse-json-body`;
textos crudos en `save`/`author/save`). Costo de parseo por ruta: `/api/eval` y
`/api/author/declare` evalúan Clojure/EDN del cuerpo (el caro); `/api/author/save` y `/save`
aceptan el documento entero como texto (un Markdown de varios MB entra completo y se parsea
con el pod); `/api/author/edit` trae `content`/`replace` (strings, costo lineal);
`/api/history/revert` es chico por contrato (ids); `/detector/tick` y `/db/query` traen
peticiones cortas. Ninguna ruta streaming: todo el cuerpo vive en memoria una vez. Loopback
por defecto; fuera de loopback exige token. Opciones: (a) dejar los 8 MiB de la librería y
documentarlo; (b) tope propio configurable (`--max-body`, p.ej. 2 MiB) — http-kit lo acepta
sin tocar el handler; (c) tope menor solo en las rutas que evalúan (`/api/eval`,
`/api/author/declare`).
| GET | `/api/author/document` | bloques, localizadores y AST de un documento de autoría |
| POST | `/api/author/save`, `/api/author/declare` | guarda bloques y agrega una declaración (escriben) |
| POST | `/api/author/edit` | aplica reemplazos exactos (`edit-file!`) por `{path, edits, expected_hash}` (escribe; hash obligatorio, sin escribir si no calza) |
| GET | `/api/history` | `history list` (`?group=&actor=&path=&since=`) |
| GET | `/api/history/show` | una actividad (`?id=`) |
| POST | `/api/history/revert` | revierte por `{id}` o `{group}` (escribe; conflicto ⇒ diffs sin escribir) |

`/stores/sense` y `/stores/health` son lecturas puras (no escriben en el store ni en `cache/`);
`stores heartbeat` no tiene ruta: es un flujo NDJSON, no un envelope. `POST /docs/ingest` fue
retirado por la decisión `SERVE-4` y la ruta ya no existe (404 de ruta desconocida); la CLI
local conserva `docs ingest FILE`.

**Vivo el 2026-12-13**, comprobado con `curl` contra `serve` (46 rutas en la tabla del código al
2026-12-14; la tabla vigente es la de arriba):

- lectura: `GET /health`, `/schema`, `/graph`, `/doctor`, `/lint`, `/ast`, `/fields`,
  `/extract`, `/render`, `/stores/sense`, `/stores/health`, `/plugins`, `/types/check`,
  `/detector/status`;
- grafo de las declaraciones: `GET /api/graph` (`graph data`) y
  `/api/graph/{node,edges-from,edges-to,neighbors,descendants,parent,roots,cycles,find,export,path,order,components,similar}`, cada
  uno el envelope de su subcomando de `kimun graph`; `node`/`edges-from`/`edges-to` piden
  `?node=ID`, `neighbors` acepta además `?relation=`, `descendants` lo exige, `cycles` acepta
  `?relation=` y `?limit=`, `parent` exige `?node` y `?relation`, `roots` exige `?relation`, y
  `find` pide `?q=` y `export` acepta `?relation=`. Falta un parámetro es `serve/missing-parameter` (400); un nodo que el
  grafo no nombra es `graph/missing` (404);
- escritura: `POST /save` (`{changes:[…]}` o `{doc,payload}`, ver §3), `/api/author/{declare,document,save,edit}`,
  `/api/eval`, `/db/query`, `/detector/tick`;
- agregadas: `GET /db/summary`, `/api/catalog`, `/api/types`, `/api/plugins`;
- modelos declarados: `GET /api/models` (`models list`) y `GET /api/models/show?name=`
  (`models show NAME`); un nombre que el proyecto no declara es `models/unknown` (404).
- `GET /api/models/check[?name=]` (`models check NAME`): 200 si los documentos que esos modelos
  ligan se leen y se escriben; `models/unreadable`, `models/roundtrip` o `models/shape` dan 3 y 400/409.

**Retiradas de la era del store (404 en el `serve` de hoy, comprobado con `curl`):**
`/stores/check`, `/stores/links`, `/docs` (y `/docs/*`), `/document`, `/document/ir`,
`/similar`, `/graph/{cycles,components,central,isolated,neighborhood,path}`, `/models/*`,
`POST /docs/ingest` (decisión `SERVE-4`). La CLI local tampoco las tiene: `docs ingest` no
existe, y el grafo vive en `graph`/`/api/graph`.

## 5. Mapeo sldb v1 → kimun (retirado con el store el 2026-12-02)

El mapeo de comandos de sldb v1 a la CLI v2 de la era del store (`stores init`, `docs *`,
`models *`, `edges *`, `graph *`, `predicates *`, `find`…) está archivado en
`docs/archive/v2/06-cli-retirada-2026-10-09.md`. La superficie vigente es §3; `12` conserva
las filas `RS1`/`RS2`/`C2` que citan este mapeo como historia.

## 6. No implementado

Comprobado el 2026-12-13 con el binario; lo que sigue es lo que **no** contesta:

- **Evaluador anclado: primer corte hecho (2026-12-16, diseño aprobado en
  `docs/v2/drafts/diseno-evaluador-anclado.md`).** `kimun related A`, `rel A B`, `common A B`,
  `check A` y `next A` resuelven sus símbolos contra el grafo (nombre exacto o único nombre local,
  si no un título o etiqueta declarada; ambiguo exit 2, inexistente exit 1 con sugerencias de
  `search-terms`, nunca adivina) y delegan en lo que ya existe (recorridos de `graph`,
  `operational-value`, máquinas SCXML; `check` también muestra el estado de las anclas de A con `declare anchors`). `anchors`, `anchor add` y `derive` se retiraron:
  responden `cli/usage` nombrando su reemplazo. `next A --advance [--event E]` toma la
  transición: la evalúa con `scxml-transition` y aplica cada cambio con `assert!` (con
  `:replaces`), así que queda en el registro de actividades y `history revert` la deshace.
- ~~**Task `bb wheel`**~~ **existe desde el 2026-12-16**: `bb wheel` construye
  `target/python/kimun-<versión PEP 440>-py3-none-any.whl` con `uv`; la versión del cliente
  sigue a `resources/VERSION` (`2.0.0-alpha.3` → `2.0.0a3`, comprobado por
  `python/tests/test_version.py`). El *cliente Python* existe desde el 2026-12-13:
  `python/kimun/` (contrato en `18 §6`, con su gate en `ci.yml`).
- **Motores de derivados**: las capacidades `kimun/derive` y `kimun/materialize` ya no se
  registran —no hay store que las registre desde el 2026-12-02— y ningún comando las
  ejercita; `derive` no es un grupo.
- **Capa G, embeddings y consultas justificadas** (`12 §1`, filas `G1`–`G3`): pendientes de
  `D-G`; el motor de `wittgenstein` no está integrado.
- ~~**Host Node**~~ **descartado (dueño, 2026-12-16)**: kimun corre en Babashka y JVM; la
  paridad Node sale del backlog («Nunca se intentó hacer correr esto en Node»).
