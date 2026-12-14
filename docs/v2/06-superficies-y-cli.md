# kimun — Superficies y CLI

> Inventario de la CLI de `kimun`: grupos, subcomandos, opciones, forma de `:data` y
> códigos de salida (ver la nota de vigencia de abajo: una parte describe la superficie
> retirada). Lo vigente corresponde a `src/kimun/face/cli/**` (`main.cljc`, `args.cljc`,
> `out.cljc`, `errors.cljc`, `commands/*`).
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
> módulos viven en `src/kimun/face/cli/**` (no `src/kimun/cli/**`), y los del kernel y las
> librerías, en `src/kimun/{kernel,lib}/**`. Las secciones de §3 que describen la superficie de
> hoy —`kernel y plugins`, `extract · render · validate`, `fields`, `include` (salvo
> `build`/`status`), `declare`, `serve`, `mcp` y `stores health|sense|changed|seen|heartbeat`—
> siguen valiendo.

## 1. Envelope, opciones globales y códigos de salida

Todo comando escribe **un** valor en stdout, construido por `kimun.face.cli.out`, salvo los dos
que transmiten en flujo (`stores heartbeat`: NDJSON; `mcp`: una línea JSON-RPC por respuesta, ver
§3):

```clojure
{:ok true  :command "stores health" :store {:name "kimun" :path ".kimun"}
 :revision "<rev-id>|nil" :data {…} :warnings [{:type … :message …}]}
{:ok false :error {:type "store/corrupt" :message "…" :data {…}} :exit 5}
```

- `:type` es el keyword del error (`03 §2`) impreso como `"ns/name"`; el stacktrace solo con `--debug` (a stderr).
- Un comando con `:warnings` sigue en `:ok true`.
- Un exit distinto de 0 siempre lleva `:ok false` y `:exit` repetido en el envelope.
- **Excepciones explícitas: `stores heartbeat` y `mcp`.** `stores heartbeat` escribe una secuencia en stdout (NDJSON, un registro JSON compacto por línea) en vez de un envelope; su contrato está en §3, «El latido» (`mcp` escribe una línea JSON-RPC por respuesta, §3 `mcp`). Un fallo anterior al primer registro (opción inválida, sin store) sí es el envelope de fallo habitual.

Opciones globales (`kimun.face.cli.args`):

| opción | significado |
|---|---|
| `--store PATH` | directorio del store (`.kimun` o su proyecto); si falta, `$KIMUN_STORE`; si falta, walk-up |
| `--format FMT` | `json` (defecto) · `edn` · `text` · `md` · `yaml` · `ast` |
| `--actor NAME` | actor de las transacciones (defecto `human/$USER`) |
| `--debug` | imprime el stacktrace de un error inesperado en stderr |
| `--wait` | si otro proceso escribe, espera en vez de fallar con `store/busy` |
| `--help`, `--version` | uso y versión |

Un primer token que no sea grupo conocido devuelve `eval/not-available` (exit 6) nombrando los grupos; el evaluador anclado no existe todavía (ver §6).

Códigos de salida (`kimun.face.cli.errors`): 0 ok, 1 `missing`/`empty`, 2 `ambiguous`, 3 rechazo de entrada, 4 `conflict`/`stale`, 5 store/serve (runtime), 6 uso, 70 inesperado. La tabla explícita:

| exit | cuándo |
|---|---|
| 0 | ok |
| 1 | `*/missing` o `*/empty` por nombre (`find/empty`, `graph/empty`, `links/missing`, `docs/missing`, `models/no-file`, `eval/missing`) |
| 2 | `*/ambiguous` |
| 3 | namespaces `query` `models` `validate` `docs` `fields` `sections` `find` `graph` `edges` `semantic` `include` `links` `declare`; `:plan/rejected` salvo chequeo de capability |
| 4 | `*/conflict`, `*/stale`, `plan/conflict`, `store/stale`, `store/busy` |
| 5 | namespaces `store` `route` `markdown` `index` `serve`; `cli/no-store`, `cli/store-exists` |
| 6 | `cli/usage`, `org.babashka/cli`, `eval/not-available` |
| 7 | `plan/rejected` con `{:check :capability}` |
| 70 | cualquier otra cosa |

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

### stores

> **Vigentes (2026-12-14):** `stores health`, `sense`, `changed`, `seen` y `heartbeat`. Las
> demás filas de esta sección (`init`, `check`, `verify`, `show`, `update`, `reconcile`, `link`,
> `unlink`, `links`) describen el store retirado el 2026-12-02 y quedan como historia.

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `stores init` | `--name NAME`, `--content by-reference\|inline` | `{:path :name :actor :capabilities}`; `--content inline` escribe `:content :inline` en `store.edn` (docs/v2/10 §10); falla `cli/store-exists` (5) si ya hay store |
| `stores check` | — | `{:name :path :hash-alg :revisions :trees :objects :head :links}` + `:routes-root :route-count :routes-complete? :routes-missing :routes-outside` si hay documentos registrados con archivo (abajo, «Rutas») + `:documents` si hay findings; abre por replay; store inválido ⇒ `store/invalid` (5) |
| `stores verify` | — | `{:checked :bad}`; verify-full (replay + hash); corrupción ⇒ `store/corrupt` (5) |
| `stores show` | — | `{:name :path :hash-alg :links :head :capabilities}`; sin replay |
| `stores health` | `[--full]` | `{:status :summary :findings :actions :next :scope}`; `ok \| degraded \| needs-human`. Igual que `sense`, abre solo los documentos que git reporta cambiados desde el puntero (ver `stores sense`); `--full` abre todos |
| `stores sense` | `[--once] [--full]` | una observación read-only: `{:mode :once :observed-at :tracked :valid :signals :counts :summary :scope}`; con repositorio git con commits **y** puntero (`stores seen`) pregunta a git qué rutas cambiaron entre el puntero y el árbol de trabajo (lo no commiteado y lo no seguido incluidos; un renombre cuenta en la ruta vieja y en la nueva) y **solo abre y hashea esos documentos**: uno cuya ruta git no reporta cuenta como válido a nivel de archivo, y solo se le hacen las comprobaciones que salen del store (huérfano, contrato movido/inconsistente, parser no disponible); `unextractable`, `rebuild-mismatch` y `noise` necesitan el texto y solo se detectan en los documentos que se abren. Sin git, sin commits o sin puntero, o con `--full`, abre todos como antes; un puntero dañado es `git/bad-pointer`. `:scope` `{:mode :git\|:full :since :head :changed :opened}` dice qué camino se usó (`:opened` = archivos leídos). **Nadie mueve el puntero aquí**: si alguien lo movió con el store desfasado, el camino por git no ve ese desfase (`--full` sí); y un documento en un archivo ignorado por git no se ve cambiar. La verificación de hashes de los objetos del store (`verify`) se hace igual en ambos caminos; reusa `kimun.surface.diagnostics`, no escribe ni en el store ni en `<store>/cache/` y no inicia daemon. `:observed-at` es la hora de esta respuesta, no un evento persistido; las señales cubren las categorías del diagnóstico, no todo cambio topológico. Distingue fuente, contrato y recálculo (`10 §11.1`, K6): `source/*` frente a `contract/changed`, `contract/parser-unavailable`, `contract/inconsistent` y `contract/rebuild-mismatch`; el `:detail` lleva `content-ok`, `contract-ok`, `contract {:status :changed}` y `:registered-root`/`:rebuilt-root` |
| `stores changed` | `[--since COMMIT]` | solo lectura: pregunta a git qué archivos cambiaron entre COMMIT y el árbol de trabajo (incluye lo sin commitear y lo nuevo sin seguimiento no ignorado; sin hashear nada por cuenta propia) y, solo de los cambiados con alguna marca (`docs mark`), el estado de cada marca (`anchored \| mutated \| ambiguous \| missing`, o `unknown` con `:reason` si COMMIT no dice qué había) comparando el texto de COMMIT (`git show`) con el de ahora. `{:since :head :dirty :changed :marks :summary}`. Sin `--since` usa el puntero de `stores seen` (si no hay, error de uso que dice cómo crearlo); `:data` añade `:pointer`. No mueve el puntero ni toca el store; fuera de un repositorio git: `git/not-a-repository`. Al lado de `stores sense`, que no cambia |
| `stores seen` | `[--set COMMIT]` | el puntero «miré hasta este commit», en `<store>/seen.edn` (`{:commit sha}`, escritura atómica, fuera del log). Sin `--set` solo lee: `{:commit :head :behind}`; con `--set` (COMMIT; `HEAD` es uno) lo mueve —lo único que escribe— y responde `{:previous :commit :head :behind}`. `include build` lo deja en HEAD si el proyecto es un repositorio git con commits. Ilegible o con un sha desconocido: `git/bad-pointer` |
| `stores heartbeat` | `[--interval SECONDS] [--beats N] [--full]` | daemon: repite la observación de `stores sense` (cada latido pregunta a git; `--full`: abre todos los documentos; la `observation` lleva `:scope`) cada intervalo y la escribe como NDJSON (`started`, `beat`/`error`, `stopped`); no escribe en el store. Contrato abajo, «El latido» |
| `stores update` | — | `{:updated [name] :skipped [{:document :category :action}] :status}`; todos los reparados van en UNA revisión |
| `stores reconcile` | `[ROOT] [--apply]` | `{:root :discovered :missing :stale :applied}`; sin `--apply` no escribe |
| `stores link` | `NAME PATH` | `{:link {:name :path} :resolved}` |
| `stores unlink` | `NAME` | `{:unlinked {:name :path}}` |
| `stores links` | — | `{:links [{:name :path :resolved :status}]}`; enlace roto es warning |

#### El latido (`stores heartbeat`)

Contrato del daemon de heartbeat que el dueño propuso el 2026-11-14 (cabecera de `14`): su **única
función es sensar**. Código: `kimun.face.cli.commands.stores/heartbeat` (el bucle, sin proceso ni reloj propios).

**Qué hace y qué no.** Cada latido abre el store desde cero y recalcula la misma observación que
`stores sense` (mismo código): las señales de `kimun.surface.signals` sobre el diagnóstico existente.
No despacha acciones, no llama LLMs, no calcula embeddings, no repara, y no escribe en el store, el
log, las cabeceras, la caché ni ningún otro archivo. No cambia la identidad ni amplía qué topologías
se observan: cubre las categorías del diagnóstico, igual que `sense`. No guarda nada entre latidos
salvo, en memoria, la huella de la última observación exitosa (para `changed`).

**Salida.** NDJSON en stdout, con flush por línea; `--format` no aplica al flujo. Registros, en orden:

| `kind` | cuándo | campos |
|---|---|---|
| `started` | una vez, al inicio | `schema` (`"kimun.heartbeat/1"`), `at`, `store {name path}`, `interval-ms`, `beats` (`null` = sin límite) |
| `beat` | observación lograda | `seq`, `store`, `revision` (cabecera observada), `changed`, `elapsed-ms`, `observation` = el `:data` de `stores sense` sin `:mode` (`observed-at tracked valid signals counts summary scope`) |
| `error` | observación fallida | `seq`, `at`, `error {type message data}` (la forma del envelope de fallo), `consecutive-errors`, `elapsed-ms` |
| `stopped` | una vez, al terminar en orden | `at`, `reason` (`beats` · `cancelled` · `fatal`), `beats` (intentos), `errors` (fallidos); siempre esos cuatro. Con `fatal` se añade `error {type message}` |

**Semántica de la observación.**

- Un `beat` es el **estado completo** recalculado, no un delta: quien llega tarde o pierde una línea
  no pierde información; el siguiente latido la repite. Dos latidos sin cambios dan las mismas señales.
- `changed` compara cabecera, `tracked`, `valid` y señales con la última observación lograda **de este
  proceso** (el primer latido es `true`; la hora no cuenta). Es una ayuda para el consumidor, no un
  evento: no se persiste y no sobrevive al proceso.
- Una señal no es una acción ni un hecho registrado: quién responde, y cómo, queda fuera del daemon.
- `seq` cuenta intentos desde 1, logrados o no.

**Intervalo.** `--interval SECONDS`, con decimales; por defecto 30, mínimo 0.1, máximo 86400. Es un
retardo fijo contado **desde el final** de una observación: las observaciones nunca se solapan ni se
acumulan si una tarda más que el intervalo. `--beats N` termina tras N intentos (para scripts y pruebas).

**Error transitorio.** Toda observación fallida se trata como transitoria: se emite `error`, el bucle
sigue y el latido siguiente vuelve a abrir el store desde cero (por ejemplo, un store que desaparece
y vuelve: `cli/no-store` y luego `beat`). No hay reintento inmediato ni espera creciente, y el daemon
no decide rendirse: `consecutive-errors` deja esa decisión al consumidor.

**Cancelación.** SIGINT o SIGTERM se atienden entre observaciones y durante la espera, nunca a mitad
de una: se emite `stopped` con `reason: "cancelled"` y el proceso termina con el estado de la señal
(130 o 143). El proceso espera ese registro hasta 2 s; si la observación en curso tarda más, termina
sin `stopped`. Con `--beats`, `reason: "beats"` y exit 0.

**Consumidor ausente.** Si el consumidor cierra stdout, el bucle termina sin escribir más (exit 0).
No hay registro `stopped` para ese caso: `stdout-closed` es un resultado interno del bucle
(`kimun.surface.heartbeat/outcomes`), no un `reason`. Un fin de flujo sin `stopped` debe leerse como
final abrupto. El cierre se detecta sobre el stdout del proceso (`System/out`): es el único destino
soportado; si se invoca el comando en proceso con `*out*` reasignado, las líneas van a ese writer y
el cierre del consumidor no se detecta.

**Fallo fatal.** Si falla el propio bucle (no una observación), el flujo termina con `stopped`,
`reason: "fatal"`, los mismos `beats`/`errors` y `error {type message}` (tipo `heartbeat/fatal`), y el
proceso sale con 70. Ese registro se escribe si stdout aún lo admite.

**Límites conocidos.** Cada latido incluye la verificación de hashes del store (`stores check`), así
que su costo crece con el store; el intervalo lo elige quien lo lanza (bajo `memcap` si el store es
grande, `AGENTS.md`). No hay activación por eventos: el daemon solo da el pulso.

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

### fields

Campos de un documento que tiene una `(def-projection …)` en el proyecto (`DOC` es su ruta
relativa a la raíz, p. ej. `docs/a.md`); sin store, la sesión se abre en memoria y de solo
lectura para `get`.

| subcomando | opciones | notas |
|---|---|---|
| `fields get DOC CAMPO` | — | lee el campo con su proyección; data `{:doc :projection :model :field :path :value}` (alias `show`); un documento sin proyección o un campo ausente son `docs/missing` / `fields/missing` |
| `fields set DOC CAMPO VALOR` | — | escribe el valor a través de `(write-projection!)` (JSON o YAML si el texto lo es); `create` y `update` son alias del mismo comando |

### declare

| subcomando | opciones | `:data` |
|---|---|---|
| `declare read` | `[FILE…]` (rutas relativas al cwd; sin ellas, los `*.clj` bajo `kimun/` del cwd, recursivo y por ruta; sin carpeta o vacía, respuesta vacía y `:ok true`; sin store), `--declared-only` | `{:files [{:file :context :relations :propositions :readings}] :summary {:files :relations :propositions} :readings [{:pattern :at :context :matched :propositions :errors}] :read-propositions [p…] :reading-errors [{:path :pattern :at :type :message}]}`; el resumen suma `:readings :read-propositions :reading-errors` (cuentas) solo si el proyecto declara lectores. Con `(reading (files PATRÓN) LECTOR)` (`diseno-leer.md`) los archivos del proyecto que calzan con PATRÓN (la lista de git, si no el recorrido; nunca los generados ni los de `kimun/`) se leen cada vez que se pregunta: el lector recibe `doc` `{:path :front :sections :text}` y las proposiciones que declara salen en `:read-propositions` con `:source {:path}` y `:sources`; la misma proposición declarada a mano y leída es una (conserva su `:at`). Un lector que falla en un archivo (lanza, tarda más del límite, emite algo inválido, el archivo no se lee) no tumba a los demás: su fila va en `:reading-errors` y ese par no aporta nada; `--declared-only` no corre lectores. `terms`, `about`, `anchors` y el `ask` de `generate` ven declaradas y leídas juntas y traen `:reading-errors` solo si los hubo. Un `(reading …)` mal formado es `declare/bad-reading` (3). Evalúa los archivos como **un conjunto** (Clojure aislado en `sci`, `docs/v2/drafts/diseno-evaluar.md`): un contexto puede traer relaciones y funciones públicas (`defn`/`fn`, no otros `def`) de otro del mismo conjunto con `(ns b (:require [a :refer [isa helper]] [c :as c]))`, evaluados en orden de dependencias; `:r` es `"contexto-que-la-define/nombre"` y muestra las proposiciones `{:r :a :b :context :at {:file :line} :id}` (`:r` y `:context` cadenas; `:a` y `:b` nodos etiquetados, iguales en JSON y EDN: `{:term "x"}`, `{:proposition id}`, `{:anchor …}`, `{:files …}` o un literal escalar; un vector o mapa como argumento es `declare/bad-node`); no escribe nada. Archivo ausente ⇒ `declare/missing` (1); un archivo que no evalúa ⇒ `declare/*` (3, p. ej. `declare/relation-redefined`, y del conjunto `declare/unknown-context`, `declare/duplicate-context`, `declare/require-cycle`, `declare/unknown-relation`, `declare/relation-conflict`; también `declare/reserved-context` para un `ns` como `clojure.core`, `user` o `kimun.declare.*`, `declare/bad-locator` si un `(at …)` está mal formado y `declare/timeout` si un archivo tarda más del límite: 10 s por archivo, o `$KIMUN_DECLARE_TIMEOUT_MS`) con `:file` y `:line`. Con FILE bajo `kimun/`, los contextos que requieren y que ningún FILE define se buscan en el resto de `kimun/` y se cargan como dependencias; la respuesta los lista en `:required [rutas]` (solo si hubo; también en `anchors`, `terms` y `about`) y `:files` solo trae los FILE nombrados |
| `declare anchors` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`), `--since COMMIT`; sin store | `{:files :anchors [{:proposition :role :r :other :anchor {:path :locator} :kind :declared-at {:file :line} :status :candidates :opened :hash? :before? :reason? :why?}] :summary {:files :anchors :opened :by-status} :since :pointer :head}`. Evalúa los archivos y, para cada `(at …)` usado como `:a` o `:b`, lo resuelve contra los archivos del proyecto (el cwd) con las lenguas de `kimun.lib.languages` (las formas las documenta `kimun.kernel.anchoring.declared`): `(at "r")` es el archivo entero, de cualquier tipo; en Markdown, `(at "r" [TÍTULOS])` una sección (`"T"` o `["T" K]`, K 1-based), `(at "r" [TÍTULOS] {:type T :n N})` un bloque (`N` 1-based) y `(at "r" [TÍTULOS] {:type T :n N} [S E])` un rango de grafemas del texto del bloque (fin excluido), con `kimun.lib.markdown.anchors`; en `.clj`/`.cljc`, un selector de un solo par `(at "r" {:defn "nombre"})` (también `:def`, `:ns`, `:docstring` y `:ns-docstring`) de un elemento de nivel superior, sin formas descartadas, citadas, condicionales de lector ni anidadas, con rango de líneas y huella canónica de la forma, con `kimun.lib.clojure.anchors`; en Python/JS/TS/TSX/SQL, `(at "r" {:symbol "Foo.bar"})` o `{:docstring "Foo.bar"}` con `kimun.lib.code.anchors`. Un localizador interno sobre un archivo que ninguna lengua acepta queda `:unsupported` (el archivo entero se puede anclar igual). Sin comparación (`:since` nil): `:resolved \| :unresolved \| :file-missing`. Con `--since`, o con el puntero válido de `.kimun/seen.edn` en el cwd (`:pointer`), git dice qué archivos cambiaron y solo esos se abren: `:anchored \| :mutated \| :ambiguous \| :missing` (con `:candidates`, sin elegir) o `:unknown` con `:reason`; un archivo no cambiado sale `:anchored` con `:opened false`. Un localizador interno de Markdown sobre un archivo que no es `.md` es `:unsupported`; en `.clj`/`.cljc` solo se acepta `{:defn "nombre"}` (con una clave y nombre no vacío). Dos definiciones del mismo nombre dejan el ancla `:ambiguous` con todas como candidatas, sin elegir; mover la definición conserva la huella y sale `:anchored`, editar el cuerpo sale `:mutated` y borrarla bajo `--since`, `:missing`. Localizador mal formado ⇒ `declare/bad-locator` (3) con `:file` y `:line`; errores `git/*` como `stores changed`; no escribe nada |
| `declare add` | `--to ARCHIVO`, `--context NOMBRE`, `--by NOMBRE`, `--entry NOMBRE` (autor de la forma: `$KIMUN_AUTHOR`, `git config user.name` o `kimun-<entry>`), `'FORMA'` | agrega el texto de FORMA (exactamente una forma, leída con el lector; varias o ninguna es `cli/usage`; en una línea nueva al final) a un archivo de declaración; con `--context` y sin el archivo, lo crea con su `(ns NOMBRE)`; si el archivo existe y `--context` no es su `ns`, `cli/usage`; sin archivo ni `--context`, `cli/usage`. Antes de escribir evalúa en memoria el conjunto con la forma (el proyecto `kimun/` si ARCHIVO cuelga de él, si no ese archivo solo): si no evalúa devuelve el error `declare/*` y no escribe; si la forma no aporta proposición ni relación nuevas, `:added false` con `:reason` y no escribe. Escritura atómica (temporal + renombrado) y solo de ese archivo: es la única escritura del grupo. Data `{:file :added :propositions [las nuevas] :relations [nombres nuevos]}` |
| `declare terms` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`; sin store) | `{:root :terms [{:term :count :ancestors :implicit}] :files :summary {:terms :implicit}}`. Todos los términos `{:term}` de las proposiciones, ordenados, con cuántas proposiciones los nombran y sus ancestros por puntos (`UI.view.dashboard` → `UI.view`, `UI`); un ancestro que nadie escribió sale con `:count` 0 e `:implicit true`. No interpreta el nombre de ninguna relación; no escribe nada |
| `declare about` | `TÉRMINO [FILE…] [--exact]`, `--path RUTA [FILE…]` o `--proposition ID [FILE…]` (RUTA relativa al cwd y traducida a la raíz, fuera de ella es `cli/usage`, nunca se abre; `--exact` solo con término); sin store | Con término: `{:root :term :exact :levels 1 :results [{:via :term :proposition :side :matched :other}…{:via :proposition :proposition :side :about :other}] :files :summary}`. Las proposiciones donde el término aparece como `:a` o `:b` (por defecto también los más específicos: `UI.view` incluye `UI.view.dashboard`; `--exact` no), con el lado y lo que hay al otro; después, un solo nivel, las proposiciones que tienen como término a una ya incluida (`:via :proposition`). Con `--path`: `{:root :path :results [{:via :anchor\|:files :proposition :side :other :locator?\|:pattern?}] :files :summary}`: las proposiciones con un `(at …)` sobre esa ruta y las con un `(files patrón)` que la cubre (`*` dentro de un segmento, `**` entre segmentos); varias clases por varios patrones dan varias filas. `--path` es la opción compartida con `docs create`. Sin `--path` ni término ⇒ `cli/usage`; no escribe nada |
| `declare members` | `'PATRÓN'` relativo a la raíz (un solo argumento, más es `cli/usage`; sin store; no lee declaraciones) | `{:root :pattern :members [ruta…] :files-from :git\|:walk :summary {:members}}`. Las rutas del proyecto que calzan con el patrón, expandidas ahora y nunca guardadas. La lista del proyecto sale de git (`ls-files --cached --others --exclude-standard`, los que existen) cuando el cwd es un repositorio, y del recorrido del directorio (sin `.git` ni `.kimun`) si no; `:files-from` lo dice. No escribe nada |
| `declare generate` | `[--check]`; sin FILE (trabaja sobre el proyecto `kimun/`; un FILE es `cli/usage`); sin store | `{:root :check :files [{:path :status :bytes :declared-at {:file :line}}] :summary {:files :created :updated :unchanged}}` (más `:orphans [rutas]` cuando las hay). Corre las recetas de cada `(generated RUTA RECETA)` de las declaraciones (`diseno-generar.md`) y escribe cada archivo (escritura atómica, crea directorios; dos corridas seguidas dan los mismos bytes). Solo escribe rutas declaradas, dentro de la raíz, nunca bajo `kimun/`, `.git/` ni `.kimun/` ni a través de un enlace simbólico que salga de la raíz o entre en esos lugares (`declare/bad-generated`, sin escribir nada). Se corren todas las recetas antes de escribir: si una falla (`declare/bad-recipe` si no devuelve cadena, `declare/recipe` si lanza, `declare/timeout`) o una ruta se rechaza, no se escribe ninguno. Un archivo generado cuya receta desapareció es `:status :orphan` (se detecta por `.kimun/generated-manifest.edn` y, sin store, por las declaraciones de `git HEAD`; nunca se borra solo) y se lista en `:orphans`. Con `--check` no escribe y `:status` es `:missing\|:differs\|:same\|:orphan` (`:summary` con esas claves); si alguno no es `:same` la respuesta es el fallo `declare/generated-differs` (exit 3, como `include/drift`) con los mismos datos. `declare about --path RUTA` de un archivo generado incluye una fila `:via :generated`; de un archivo leído, filas `{:via :source :proposition p}` con lo que ese archivo dice |
| `declare preview` | `[PATH…]` (relativos al cwd y normalizados a la raíz; sin PATH, todas las recetas declaradas) | `{:root :files [{:path :text :bytes :declared-at {:file :line} :projection}] :summary {:files :bytes}}`; cada fila lleva además `:blocks` si la receta devolvió bloques, y la respuesta `:reading-errors` si algún lector falló. Corre las recetas en memoria (no escribe nada, no valida el destino como `generate`) y valida antes las rutas seleccionadas (`declare/bad-generated`); un PATH vacío es `cli/usage` |

**Raíz del proyecto** (los ocho comandos de `declare`): el directorio más cercano, subiendo desde el cwd, que contiene la carpeta `kimun/`; si ninguno la tiene, la raíz del repositorio git del cwd; si tampoco, el cwd. Las rutas de `(at …)`/`(files …)`, las de `members`, `--path` y las de salida son relativas a esa raíz; un FILE, `--to` o `--path` dado se interpreta relativo al cwd. Cada respuesta lleva `:root` (ruta absoluta). El puntero `.kimun/seen.edn` de `anchors` se busca en la raíz.

### serve

`serve [start] [--port N] [--host H] [--token T] [--cors]`. Bloquea hasta interrupción; def. `127.0.0.1:8787`. `--token` (o `$KIMUN_SERVE_TOKEN`) exige `Authorization: Bearer TOKEN` (comparación en tiempo constante). Contrato de seguridad (evidencia `runs/subagents/2026-11-16-serve-seguro/`):

- **Arranque.** Un `--host` que no sea loopback (`127.0.0.0/8`, `::1`, `localhost`) sin token no arranca (`cli/usage`); `--token ""` o variable vacía es `cli/usage`, no «sin auth»; `--cors` sin token es `cli/usage`. No hay `--insecure`.
- **Rutas confinadas al proyecto** (solo HTTP; la CLI no cambia). La raíz es el cwd del servidor. Un parámetro que nombra un archivo (`path` de `/docs`, `/docs/create`, `/docs/track`) se rechaza si es absoluto, trae `..`, nombra `.git` o `.kimun`, o —tras seguir enlaces simbólicos, también los rotos— sale de la raíz; en las rutas que escriben, `name`, `id`, `doc` y `model` (a cualquier profundidad del cuerpo) no admiten `/`, `\` ni `.`/`..`. Rechazo: 400 `serve/path-outside-project`, sin leer ni escribir nada. Un solo punto de validación (`kimun.surface.http.guard`), declarado por ruta con `:paths`.
- **Sin token (solo loopback):** `Host` debe ser un nombre/IP loopback con el puerto del servidor (si no, 403 `serve/host-not-allowed`); un `Origin` que no sea el propio se rechaza en toda ruta salvo `/health` (403 `serve/origin-not-allowed`); todo `POST` con cuerpo exige `Content-Type: application/json` (415 `serve/unsupported-media-type`).
- **Con token:** no se mira `Host` (puede haber nombre público o proxy); `Origin` ajeno se rechaza salvo con `--cors`, que es lo único que lo relaja; el `Content-Type` JSON se exige igual.
- Orden: `OPTIONS` (404 sin `--cors`), `Host`, `Origin`, 401, 405/404, 415, 400 (cuerpo o ruta fuera del proyecto).

### mcp

`mcp`: un servidor MCP (Model Context Protocol) por stdio sobre los comandos que ya existen; no tiene opciones. Se arranca como proceso hijo del cliente (`kimun mcp`, con el directorio de trabajo del proyecto): lee de stdin un mensaje JSON-RPC 2.0 por línea, escribe una línea por respuesta en stdout y nada más (registros y errores propios, solo por stderr). EOF en stdin termina con 0. Implementa `initialize`, `notifications/initialized`, `ping`, `tools/list` y `tools/call`; declara solo `capabilities {tools {}}`. Método desconocido `-32601`, JSON inválido `-32700`, parámetros inválidos (herramienta desconocida, argumento fuera del esquema, de otro tipo o faltante) `-32602`; una notificación (sin `id`) nunca se responde.

Las herramientas son una tabla de datos (`kimun.face.mcp/tools`, como las rutas de `serve`): `{:name :description :inputSchema :argv :read-only}`. `tools/call` traduce los argumentos a argv y llama a `kimun.face.cli.main/run` (inyectada por el comando) con el cwd del servidor; el **envelope tal cual** va como JSON en `content [{type "text" text …}]`, con `isError true` si `:ok` es false (un fallo del comando no es un fallo del protocolo). Los nombres de archivo se pasan a la CLI sin abrirlos. No hay forma de ejecutar un comando fuera de la tabla.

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
| `kimun_declare_preview` | `paths?` | `declare preview [PATH…]` |
| `kimun_code_catalog` | — | `code catalog` |
| `kimun_code_eval` | `code` | `code eval CODE` (SCI aislado, subproceso) |
| `kimun_eval` | `code` | `eval --read-only -- CODE` |
| `kimun_eval_write` | `code` | `eval -- CODE` (escribe) |
| `kimun_sexpr_catalog` | — | `eval --read-only -- "(sdk-catalog)"` |
| `kimun_plugins_list` | — | `plugins list` |
| `kimun_types_list` | — | `types list` |
| `kimun_types_check` | — | `types check` |
| `kimun_types_compact` | `paths?` | `types compact [PATH…]` |

Lo que supone del protocolo (sin poder contrastarlo con la especificación): `tools/list` devuelve `{tools [{name description inputSchema annotations {readOnlyHint bool}}]}`; `tools/call` recibe `{name arguments}` y devuelve `{content [{type "text" text}] isError bool}`; `initialize` devuelve `{protocolVersion capabilities serverInfo {name version}}`, con la versión pedida si es `2024-11-05`, `2025-03-26` o `2025-06-18`, y `2024-11-05` si no; `ping` devuelve `{}`; las notificaciones (sin `id`) y las respuestas del cliente nunca se contestan; un método desconocido es `-32601` y unos `params` inválidos `-32602`; no hay lotes JSON-RPC (un arreglo es `-32600`); un valor de cadena (suelto o dentro de un arreglo) que empieza por `-` es `-32602` y `run` no se llama, para que ninguna herramienta reciba opciones que su esquema no declara.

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

Tabla de rutas como datos en `src/kimun/face/http/routes.cljc`; cada ruta delega en un comando
de §3 o en una vista de `face/http/views.cljc`. La tabla vigente (2026-12-14):

| método | ruta | qué hace |
|---|---|---|
| GET | `/health` | `stores health`, siempre 200 con `{:status :verdict :moved :loose :missing}` |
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
| GET | `/api/author/document` | bloques, localizadores y AST de un documento de autoría |
| POST | `/api/author/save`, `/api/author/declare` | guarda bloques y agrega una declaración (escriben) |

`/stores/sense` y `/stores/health` son lecturas puras (no escriben en el store ni en `cache/`);
`stores heartbeat` no tiene ruta: es un flujo NDJSON, no un envelope. `POST /docs/ingest` fue
retirado por la decisión `SERVE-4` y la ruta ya no existe (404 de ruta desconocida); la CLI
local conserva `docs ingest FILE`.

## 5. Mapeo sldb v1 → kimun

| v1 (sldb) | kimun | nota |
|---|---|---|
| `stores init` | `stores init [--name]` | `init` es explícito y falla si ya existe (`cli/store-exists`, 5) |
| `stores add`, `store update` | `stores link NAME PATH` | enlaces federados con ruta relativa al store |
| `stores list`, `store show` | `stores show` | descriptor y cabeceras sin replay |
| `stores check` | `stores check` | abre por replay; findings como warnings |
| — | `stores verify` | nuevo: recomputa hashes y verifica el replay |
| — | `stores health`, `stores update`, `stores reconcile [--apply]` | nuevos: diagnóstico, reparación sin decisión, federación |
| `stores semantic-map` | `rebuild-indexes` | solo reconstruye bajo orden; leer nunca escribe |
| `stores semantic-export`, `query` | `graph export\|snapshot\|query`, `semantic export` | export con rutas relativas, `producer kimun`, contrato v2 |
| `models add\|update` | `models define` | modelo = datos en el árbol, no clase Python |
| `models list\|show\|validate\|template\|schema\|fields` | `models list\|show\|check\|history\|template\|field-add\|field-remove` | |
| `extract`, `render`, `validate` | mismos | CST/AST, sin store en modo directo |
| `docs create\|track\|update\|untrack\|show\|list\|recover\|compose` | mismos | más `docs ingest\|render\|delete\|status` |
| `fields show\|query\|clean`, `doc … fields` | `fields get\|schema\|query\|set\|append\|unset\|clean\|clear` con alias `show\|create\|update\|remove` | un solo parser de `--where` |
| `sections show\|find\|fields` | `sections list\|find\|fields` | las secciones salen del Markdown, sin índice persistido |
| `predicates add\|list\|show\|validate\|remove` | `predicates` (mismos) | predicados como nodos del árbol `relations` |
| `edges …` | `edges …` | grafo como vista derivada |
| `graph …` | `graph …` | |
| `find`, `serve` | `find`, `serve` | |

Retirados, no portados: `explore`, `faq`, `inbox`, `ast show|schema` (→ `docs show --ast`), `lint`, `legacy ls|get|glob|raw-find`, textos de `help` hardcodeados (→ `--help` genérico), `project init|example`, la materialización de kgdb (`project`), y las banderas `--kgdb-output`/`--kgdb-command`.

## 6. No implementado

- **Evaluador anclado (S4/S5 de la planificación retirada)**: un primer token desconocido sigue
  devolviendo `eval/not-available` (6). No hay `next`, `check`, `rel`, `anchors` (de grupo),
  `anchor add`, `derive` ni `materialize`; tampoco `.kimun/session.edn` ni outbox. Diseño
  histórico en `docs/archive/v2/09-evaluador-anclado.md`.
- **Cliente Python y wheels** (tarea `C2` diferida el 2026-11-15, decisión 47 del dueño: el
  wrapper Python se agrega después de `RS1` y `RS2`, `12 §1`): no existe código Python en el
  repositorio (`python/` se borró el 2026-11-15) ni la task `bb wheel`.
- **Capa G, embeddings y consultas justificadas** (`12 §1`, filas `G1`–`G3`): pendientes de
  `D-G`; el motor de `wittgenstein` no está integrado.
- **Host Node y paridad de hosts**: el kernel es `.cljc` pero solo Babashka está probado; la
  paridad Node quedó en el drawer.
