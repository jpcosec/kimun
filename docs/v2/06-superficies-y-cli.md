# kimun — Superficies y CLI

> Inventario real de la CLI de `kimun`: grupos, subcomandos, opciones, forma de `:data` y
> códigos de salida. Cada afirmación de aquí corresponde a `src/kimun/cli/**`
> (`main.cljc`, `args.cljc`, `out.cljc`, `errors.cljc`, `store.cljc`, `commands/*`).
> Autoridad según `docs/v2/README.md`. El kernel es `docs/v2/02`; los modelos, `07`; la
> distribución, `08`; los formatos del store y la escala, `10`; la inclusión en
> git, `13`. Los anillos y reglas de dependencia son `03`.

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
> globales y códigos de salida: `src/kimun/face/cli/out.cljc`, `src/kimun/ops/envelope.cljc`,
> `src/kimun/face/errors.cljc`) sigue siendo la parte viva, con las correcciones del 2026-12-14
> dentro de la propia §1 (envelope sin store, `eval` existente, `cli/no-store` sin productor). Los **grupos vivos** son los de
> `src/kimun/face/cli/main.cljc:26-50` y `bin/kimun --help` los lista así, con su propósito en una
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
>
> Ninguno de los grupos retirados tiene subcomando vivo. No cuento los grupos a propósito:
> caduca a la semana siguiente. Para el contrato de superficie del consumidor manda
> `18-superficie-para-consumidores.md`; aquí queda la historia, útil para leer lo que se retiró
> y por qué.

## 1. Envelope, opciones globales y códigos de salida

Todo comando escribe **un** valor en stdout, construido por `kimun.cli.out`:

```clojure
{:ok true  :command "stores check" :store {:name "kimun" :path ".kimun"}
 :revision "<rev-id>|nil" :data {…} :warnings [{:type … :message …}]}
{:ok false :error {:type "store/corrupt" :message "…" :data {…}} :exit 5}
```

En un proyecto sin store (declaraciones en `kimun/`, sin `.kimun/`), `:store` y `:revision` salen
`null` (comprobado el 2026-12-14 con `declare read` y `eval`).

**`--` corta las opciones** (`src/kimun/face/cli/args.cljc`): lo que va detrás es posicional tal cual,
incluso `--format`; una opción tiene que ir antes. `kimun graph find -- -x` busca el texto `-x`.
Un valor que empieza por `:` es un valor, no una opción: `models remove-field NoteDoc :note.model/tags`
y `models remove-field NoteDoc note.model/tags` son lo mismo (2026-12-14).

- `:type` es el keyword del error (`03 §2`) impreso como `"ns/name"`; el stacktrace solo con `--debug` (a stderr).
- Un comando con `:warnings` sigue en `:ok true`.
- Un exit distinto de 0 siempre lleva `:ok false` y `:exit` repetido en el envelope.
- **Excepción explícita: `stores heartbeat`.** Es el único comando que escribe una secuencia en stdout (NDJSON, un registro JSON compacto por línea) en vez de un envelope; su contrato está en §3, «El latido». Un fallo anterior al primer registro (opción inválida, sin store) sí es el envelope de fallo habitual.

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
| 3 | rechazo de entrada: namespaces `models` `validate` `docs` `fields` `graph` `semantic` `include` `declare` `git` `code-mode` `session` `author` `types` `plugins` `ref` `view` `notation` `export` `projection`, más las familias que rompe la entrada del usuario `action` `amend` `canon` `datalog` `db` `pkg` `propagate` `reason` `repl` `sparql` `support` `trees` `vocab` (auditado el 2026-12-14: eran 70); `:plan/rejected` salvo chequeo de capability; `:eval/read-only`, `:validate/missing`, `:doctor/failed` |
| 4 | `*/conflict`, `*/stale`, `plan/conflict`, `store/stale`, `store/busy`, `pkg/exists`, `resident/already-running`, `write/*` (dos caminos reclamando un destino) |
| 5 | namespaces `markdown` `serve` `ingest`; `store/corrupt`, `mcp/no-runner`; `cli/no-store`, `cli/store-exists` (estos dos viven en `errors.cljc` pero no tienen productor en `src/` el 2026-12-14: sin store, los comandos leen las declaraciones del proyecto) |
| 6 | `cli/usage`, `org.babashka/cli`, `eval/not-available` |
| 7 | capability que la operación no tiene: `plan/rejected` con `{:check :capability}`, `path/forbidden`, `path/not-a-file`, `sparql/read-only`, `datalevin/unavailable`, `engine/unsupported`, `pkg/engine-not-synced`, `authoring/locked-sources-required`, `rdf/*` |
| 70 | cualquier otra cosa, y los internos deliberados: `action/failed`, `cli/unexpected`, `datalevin/missing-fn`, `detector/closed` |

## 2. El store `.kimun/` (formato 4; 2/3 legados)

Descubrimiento (`kimun.cli.store/resolve-store`): `--store` > `$KIMUN_STORE` > walk-up buscando `.kimun/store.edn` desde el cwd. Un valor de `--store` que no es ruta existente y parece nombre de enlace se busca como enlace del store actual o de un ancestro; si tampoco, `cli/no-store` (exit 5). Sin store, todo comando que lo exige falla con `cli/no-store` (exit 5).

Layout de un store formato 4 (`kimun.kernel.store`; detalle en `10`):

```
.kimun/
  store.edn      ; {:format-version 4 :hash-alg :sha-256 :capabilities {…} :name :links}
  objects/<id>   ; CAS: EDN canónico del objeto; H(fichero) == id (registro y estructura referenciada)
  cache/objects/<id>  ; derivado (tree objects, nodos block/text/opaque de docs con archivo), gitignored
  cache/docs/<key>.edn ; índice por documento: {fingerprint, class, root-hash, tree}
  log.edn        ; una Transaction por línea, append-only
  heads.edn      ; {:head rev-id :heads-root <id-mmap>}  (commit point)
  lock           ; fichero vacío; lock exclusivo de commit
  index/<head>.edn   ; índice derivado por cabecera (`rebuild-indexes`), gitignored
```

- Un store de formato anterior al 4 o sin esquema de rutas 2 no se abre: cualquier comando que lo abra falla con `store/unsupported-format` (exit 5) y pide reconstruir con `include build --rebuild` (`10 §8`). No hay `stores upgrade`.
- Los enlaces (`:links`) son `{:name :path}` con `:path` **relativo al store**; un enlace absoluto o duplicado es `store/invalid-links` (exit 5). `stores link NAME PATH` enlaza un `.kimun` o su proyecto; `stores links` informa `ok | missing | not-a-store`.
- Capacidades por defecto al crear: `{actor :all "kimun/derive" :all "kimun/materialize" :all}`.
- `index/` es derivado: leer nunca escribe; `rebuild-indexes` lo reconstruye bajo orden.

## 3. Grupos de la CLI

### stores

> **Vivo (2026-12-13):** además de las filas de la era del store, `stores ingest --from-v1 PATH` lee
> un store SLDB v1 (`.sldb`) y devuelve sus documentos como registros kimun, con cada documento o
> campo descartado en `:lost` y su motivo (`src/kimun/ops/ingest.cljc`); no escribe nada bajo PATH.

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
función es sensar**. Código: `kimun.surface.heartbeat` (el bucle, sin proceso ni reloj propios) y
`kimun.cli.commands.stores/heartbeat`.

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

### docs

#### Nombres de documento (K8)

Un documento tipado tiene tres formas de nombrarse; ninguna de las dos primeras es su identidad.

| forma | qué es | estabilidad |
|---|---|---|
| nombre corto (`:name`) | un **alias**: por defecto el nombre del archivo sin extensión | varios documentos pueden compartirlo |
| nombre cualificado (`:qualified`) | la **ruta** del archivo, relativa al proyecto y normalizada (`/`, sin `./`, NFC); es el localizador del anclaje | sigue al archivo: si la ruta cambia, cambia |
| id de árbol (`:tree`) | la referencia estable del documento en el store | no cambia |

- `a/README.md` y `b/README.md` son dos documentos con alias `README`. Antes de K8 el segundo se
  rechazaba con `docs/exists`.
- Todo comando que recibe un documento (`docs show|update|untrack|delete|recover|compose`, `fields`,
  `sections`) acepta cualquiera de las tres formas. Orden: id de árbol, nombre corto, nombre cualificado.
- **Un alias que nombra a más de un documento no se resuelve nunca**: falla con `docs/ambiguous`
  (exit 2) y `:candidates [{:name :qualified :tree :path :model}]`. No se elige por orden, por hash
  ni por última escritura.
- `docs/exists` (3) queda para lo que nada distingue: el mismo nombre sobre el mismo archivo, o el
  mismo nombre cuando alguno de los dos documentos no tiene archivo.
- El diagnóstico (`stores check|health|sense|heartbeat`) sigue dando `:document` = nombre corto, con
  `:path`, y añade `:qualified` y `:tree` al finding. Si el alias es compartido, `:action` y el mensaje
  nombran el documento por su nombre cualificado. `stores update` repara por id de árbol.
- La ruta **no es identidad**: un archivo movido es una fuente ausente (`source/missing`), no se
  reapunta solo. Cuando su archivo se mueve, la continuidad se **declara** (contrato D0, `14 §21`):
  `docs reanchor NAME FILE [--reason TEXT]` conserva la unidad; sin declaración sigue ausente.

Fuera de este corte:

- **`include`** sigue nombrando por el nombre del archivo sin extensión y rechaza dos declarados
  con el mismo (`include/conflict`, `13`). Compara lo declarado con el store por nombre; pasarlo a
  ruta va con el registro de rutas de K2a (corte C2 de
  `runs/research/2026-11-14/concilio/k2a-implementacion.md`), que aún no existe.
- Los documentos **no tipados** (`docs ingest`) siguen con nombre único.
- Enlaces: `docs recover|compose ALIAS` con un alias compartido falla con `docs/ambiguous`. Dentro de
  un documento, `[[alias]]` compartido **no** se liga a ningún documento del store: se resuelve solo
  si nombra un archivo (junto al documento o bajo la raíz) y, si no, queda en `:unresolved`
  (`links/missing`). `[[a/README.md]]` se resuelve por ruta, como antes.
- Buscar por nombre cualificado lee todos los documentos (no hay índice por ruta hasta C2); por
  nombre corto e id de árbol cuesta lo de antes.

#### Rutas de lo trackeado (K2a, corte C2b)

Cada documento registrado con archivo —tipado o de clase genérica— lleva una **ruta** en el mapa
de rutas del store (`kimun.kernel.route`, `10 §11`), cuya raíz es el Merkle de `14 §20`. La
superficie `docs` la mantiene en cada escritura; la entrada es:

| campo | qué cubre | tipado | `generic/md` |
|---|---|---|---|
| `:path` | localizador: la ruta cualificada | igual | igual |
| `:fingerprint` | los bytes de la fuente | hash del texto | igual |
| `:class` | qué clase selecciona | id del descriptor del modelo | `"generic/md"` |
| `:projection-hash` | la estructura leída: digest canónico del AST neutro, **antes** de ponerle el id del documento | igual | igual |
| `:content-hash` | lo que la clase selecciona de esa estructura | hash del payload extraído | el mismo que `:projection-hash`: la clase selecciona la estructura entera |

- **La raíz no depende de ids nominales.** Registrar los mismos archivos de nuevo, con ULID nuevos,
  da la misma raíz. El `tree-id` va en la entrada como localizador, fuera de la raíz.
- **Qué mueve la raíz:** una edición (fingerprint, proyección y, en tipados, contenido), un
  reformateo (solo el fingerprint; la proyección no cambia), un cambio de clase y una ruta que entra
  o sale. **No** la mueve un cambio de contrato de parse que deja la misma estructura: eso lo
  sensoriza K6 (`contract/changed`).
- **Mover** un documento a otra ruta (`docs update OTRO.md --name N` en un genérico; `:path` en
  `update-plan` para un tipado) retira la ruta anterior y registra la nueva **en el mismo commit**.
- **`docs untrack|delete`** retira la ruta junto con el anclaje; la ruta queda libre. Son un
  **cierre declarado**: `--reason TEXT` es opcional; `:closure {:file :reason}` de la respuesta lleva
  la razón y el estado del archivo antes de actuar (`present | missing | none`).
- **`docs mark|unmark|marks`** son las **unidades estructurales** (K1e): una sección o un
  bloque se marca por **declaración** (nada se marca solo), con id propio acuñado al marcarla
  y localizador + contrato como anclaje. `docs marks` calcula un estado contra el texto leído
  ahora —`anchored`, `mutated` (el lugar resuelve y lo registrado no está en otra parte),
  `ambiguous` (el lugar resuelve a otra cosa y lo registrado aparece en otro sitio) o
  `missing`— y, si hay evidencia, **candidatos**; kimun **nunca decide** que una unidad se
  movió, se partió o es otra: lista todos los candidatos y el actor declara (`docs mark --unit
  … --reason …`). Una escritura normal registra la huella nueva de una marca `mutated` y no
  toca las demás; una marca no se quita en una escritura (`docs unmark` lo declara). Los
  ordinales del localizador se desplazan al insertar: eso es exactamente lo que `ambiguous`
  señala sin resolver.
- **`docs anchors NAME`** devuelve las **anclas** de un documento como evidencia: secciones
  (encabezado y lo que sigue hasta el siguiente de nivel menor o igual, anidadas) y bloques
  (hijos directos del documento), cada uno con un **localizador** —camino de títulos con ordinal
  entre hermanas, o `{:section :type :n}`—, la huella de su sub-AST y, cuando la capa de bloques
  concuerda 1:1 con el AST neutro, línea y bytes. Un localizador **no es identidad**: insertar un
  bloque desplaza los ordinales de los siguientes del mismo tipo en esa sección (lo que justifica
  que `K1e` acuñe identidad al marcar). Es solo lectura y no baja dentro de un bloque; los rangos
  en grafemas son de `S2b`.
- **`docs reanchor NAME FILE [--reason TEXT]`** declara que el documento está anclado ahora en FILE:
  conserva id de documento e id de árbol, libera la ruta vieja y toma la nueva en una sola
  revisión. La ausencia no termina una unidad y el sensor no decide continuidad: eso lo declara
  este comando. kimun **no mueve ni borra** el archivo; si el viejo sigue ahí, warning
  `docs/previous-file-present`. Límites: no hay detección de movimientos, `--reason` es
  opcional, no existen copiar/dividir/fusionar con linaje declarado, y un
  `kimun.include.edn` que declara la ruta vieja hay que cambiarlo a mano.
- **Una ruta, un documento.** Registrar un documento nuevo —tipado o genérico— sobre un archivo cuya
  ruta tiene otro es `docs/exists` (3) y nombra al que la tiene.
- **Archivo fuera del proyecto.** La API admite `--store` desde otro directorio y guarda una ruta
  relativa con `..`. El mapa de rutas rechaza una ruta así (`kimun.kernel.route/valid-path?`), de
  modo que ese documento sigue funcionando **sin ruta** y `stores check` lo declara
  (`:routes-outside`, warning `routes/outside-project`). Admitir `..` en el mapa cambiaría una
  guarda del kernel; queda como decisión aparte.
- La ruta es **localizador, no identidad**: nada aquí decide qué pasa con un documento cuyo archivo
  se movió por fuera (sigue siendo `source/missing`).

**Raíz parcial (stores anteriores a las rutas).** Un documento registrado antes de C2 no tiene
ruta, y la raíz cubre solo lo escrito después. Eso **se declara, nunca se informa como completo**:
`stores check` da `:routes-complete? false`, `:routes-missing [rutas]` y el warning `routes/partial`
con cuántos documentos cubre la raíz; el store sigue válido. `:routes-complete?` también es false
mientras haya documentos en `:routes-outside`: la raíz no los cubre. Cada documento gana su ruta al
volver a registrarse, aunque su archivo no haya cambiado: `docs update NAME` (tipado) o
`docs update FILE --name NAME` (genérico). `include build --rebuild` la completa de una vez.

**Pendiente, tarea C4:** no hay todavía un comando que registre de una vez las rutas que faltan en
un store existente sin reconstruirlo (por ejemplo dentro de `stores update`), y `stores sense` /
`heartbeat` no informan la cobertura: solo `stores check`.

**Esquema del mapa (K2a, corte C5; `10 §11.2`).** Un store nuevo guarda el mapa como **árbol
Merkle por ruta** (esquema 2): una escritura reescribe solo los nodos del camino que tocó (cada uno
entero: un directorio ancho cuesta en proporción a sus hijos, `10 §11.2`), abrir lee solo el nodo
raíz y dos raíces se comparan bajando por donde difieren. `stores check`
informa `:route-count` y `:routes-root`. Un nodo dañado del árbol es `route/corrupt` (5) al leer esa rama.

El objeto del mapa de rutas (en esquema 2, su nodo raíz) es, junto con la revisión de cabecera y la raíz de cabeceras por árbol,
uno de los tres que la apertura misma verifica: dañado o ausente, todo comando falla con
`store/corrupt-head` (5).

Límites: los documentos `:inline`, los sin archivo y los no tipados con árbol persistido no tienen
ruta ni cuentan para la cobertura.

#### Documentos sin modelo: clase genérica (K3)

`14 §18.1`: no hay documentos sin clase. Un archivo ingerido sin modelo se registra como un
documento tipado con archivo (`10 §11`): entra al store su **anclaje externo** (ruta relativa y
fingerprint, con el contrato de parse de K6), la **clase** `generic/md` en el descriptor del árbol y
el **hash raíz**; el árbol y sus bloques son **caché**, recalculable desde el archivo. Antes de K3 se
persistía el árbol entero y el archivo no quedaba anclado.

- Vale para stores por referencia (el defecto) con el archivo dentro del proyecto. En un store
  `:inline`, o con un archivo fuera del proyecto, el árbol se persiste como antes.
- El documento **queda sensorizado**: `stores check|health|sense|heartbeat` lo cuentan en `:tracked` y
  dan `source/missing`, `source/mutated` (cambió la estructura), `source/reformatted` (cambió el texto,
  no la estructura) y las señales de contrato de K6. El finding lleva `:generic true` y `:model nil`.
  `stores update` vuelve a registrar lo que no requiere decisión, sin reescribir el archivo.
- **Una ruta, un documento**: ingerir un archivo que ya ancla otro documento (tipado o genérico), o
  reanclar sobre él, es `docs/exists` (3). Es unicidad del localizador, no identidad; coincide con el
  rechazo de rutas duplicadas del registro de rutas de K2a.
- `docs list` lo muestra entre los no tipados con `:class "generic/md"`. No es un documento tipado:
  `docs show NAME` (sin `--ast`) y `fields` siguen sin verlo (no tiene modelo ni campos; `sections fields`
  da `cli/usage`). `find` y `sections list|find` sí lo ven (ver `find` y `sections` abajo).
- El nombre sigue siendo único entre documentos sin modelo.
- `docs untrack NAME` y `docs delete NAME --yes` valen también para estos documentos (por nombre,
  ruta o id de árbol): se retira el anclaje, el archivo deja de sensorizarse y su ruta y su nombre
  quedan libres; el árbol queda en la historia, oculto.
- Tipados y genéricos se resuelven **juntos** (regla de K8): un alias que comparten un documento
  tipado y uno genérico es `docs/ambiguous` (exit 2) con ambos candidatos (el genérico lleva `:class`
  en vez de `:model`), en `docs show|render|update|untrack|delete`. El nombre cualificado o el id de
  árbol los distingue; el diagnóstico nombra al genérico por su id de árbol si el alias es compartido.

Compatibilidad: un documento sin modelo ingerido antes de K3 conserva su árbol persistido y se lee
y actualiza como antes; no hay migración automática (se vuelve a ingerir con otro nombre o tras
`docs untrack`). No cambia la versión de formato.

Fuera de este corte: el **perfil de indexación por tipo de archivo** y su granularidad por store
(`14 §18.5`) no existen todavía: `generic/md` es el árbol SLDB-MD completo, y otros tipos de
archivo esperan al spec 16 (M1). `include` sigue sin admitir documentos sin modelo (`13`).

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `docs ingest FILE` | `--name N` | `{:name :tree :path :blocks}` más `:class "generic/md" :anchor <ruta relativa>` cuando se registra bajo la clase genérica (K3, abajo); `docs/exists` (3) si el nombre ya existe o el archivo ya está trackeado |
| `docs update FILE --name N` | — | reingesta de un documento sin modelo (edición externa); si está registrado bajo la clase genérica vuelve a registrar el archivo y añade `:class :anchor :unchanged?` |
| `docs update NAME [FILE]` | `--data F`, `--set k=v` | reingesta/edición parcial de un documento tipado; `:unchanged?` |
| `docs render NAME\|TREE` | — | Markdown canónico como string de `:data` (`--format text` lo imprime crudo) |
| `docs list` | `--model M` | untyped `{:name :tree :root}`; typed añade `:model :model-version :state :path` |
| `docs create MODEL NAME` | `--data F` \| `--set k=v…`, `--path P`, `--inline` | mapa del documento (con payload, hashes, path); `--inline` guarda el texto en el store |
| `docs track MODEL FILE` | `--name N`, `--force`, `--inline` | mapa del documento; `--force` para un fichero que no ida-vuelta; `--inline` guarda el texto en el store Con una clase spec 16 (M1g, sin `:template`): extrae con el selector compuesto de la clase (propio + heredado por `:base`); no hay ida-vuelta ni ruido que comprobar (no hay renderizador, M2); `docs create` y `docs update --data/--set` se rechazan por lo mismo; las mutaciones de `fields` y `sections fields` también se rechazan; `stores health/sense/check` y `find` sí leen el documento |
| `docs show NAME` | `--format md`, `--ast` (equivale a `--format ast`) | mapa con `:markdown` y, en un documento tipado, `:units [{:field :id :status}]` (`anchored \| missing`, K1c); `--ast` ⇒ `{:name :tree :ast}`. Un documento de clase spec 16 añade `:class` (dirección del descriptor con el que se ancló) y `:ancestors` (direcciones de los ancestros con los que se compuso su selector); **[inferencia del equipo]** la cadena se fija por revisión exacta: si se redefine la clase o un ancestro, el documento sigue leyéndose bajo la cadena registrada y pasa a `:superseded` hasta `docs update`. Un documento v1 no lleva esas claves |
| `docs anchors NAME` | `--sections` | anclas estructurales del documento como **evidencia, sin identidad** (S2a): `{:name :tree :path :parse-contract :sections [{:locator :level :hash :lines :bytes :blocks}] :blocks [{:locator :hash :lines :bytes}]}`; `--sections` omite `:blocks`. Solo lectura: no escribe store ni caché y no acuña ids. Tipado o genérico |
| `docs mark NAME` | `--locator L` o `--field F` con `--index N` / `--path a.b`, `--label TEXT`, `--unit ID`, `[--reason TEXT]` | **declara** una unidad estructural (sección o bloque) de un documento por referencia: sin `--unit` acuña su id; con `--unit` re-ancla la **misma** unidad (`--reason` opcional). `L` es el localizador que imprime `docs anchors` (EDN o JSON). Con `--field F --index N` (ítem de un campo lista) o `--field F --path a.b` (clave anidada de un campo estructurado, claves separadas por `.`; una clave con punto se da con `--locator '{"field":F,"path":[…]}'`) marca un valor **de un documento tipado** (K1h; localizador `{:field :index}` / `{:field :path}`, `:kind :item` / `:nested`); un documento genérico no tiene campos (`docs/not-anchored`). Con `--locator B --range S:E` (B = localizador de un **párrafo o encabezado**) marca un **rango de grafemas `[S E)` del texto plano NFC** de ese bloque (S2b-r; localizador `{:block B :range [S E]}`, `:kind :span`, huella del subtexto); un rango vacío o mal formado es `cli/usage`, y uno que pasa del texto o un bloque sin texto plano (código, lista, opaco) es `docs/anchor-unresolved`. Data: el documento más `:marked {:kind :locator :hash :label}` y `:id`. Rechazos sin revisión: `docs/anchor-unresolved`, `docs/exists` (localizador ya marcado), `docs/missing` (unidad desconocida), `docs/not-anchored`, `cli/usage` |
| `docs unmark NAME ID` | `[--reason TEXT]` | **declara** el cierre de la unidad `ID`: la marca sale del descriptor. Con la id de una **unidad de campo** (K1f), la id sale de `:units` y no se reutiliza (`--reason` opcional); un campo aún presente recibe una id nueva en la escritura siguiente. Data: el documento más `:unmarked` |
| `docs mark OTHER --unit ID --from NAME` | `--locator L` o `--field F`, `[--reason TEXT]` | **declara el traslado** (K1f) de la unidad `ID` de NAME a OTHER con la misma id, en una sola revisión (`--reason` opcional). `--locator` traslada una marca (documentos tipados o genéricos); `--field` una unidad de campo (dos tipados; `F` es clave del payload de OTHER y no tiene unidad). Rechazos sin revisión: `cli/usage` (ni uno ni ambos de `--locator`/`--field`, mismo documento), `docs/exists` (localizador o campo ya con unidad: no se fusiona), `docs/missing`, `docs/anchor-unresolved`, `docs/not-anchored`. Data: el documento de OTHER más `:id` y `:moved` |
| `docs marks NAME` | — | estado derivado de las marcas: `[{:id :kind :label :locator :status :candidates}]` por id y `:parse-contract`. Estados `anchored \| mutated \| ambiguous \| missing`; los candidatos son **propuestas** (`:locator`, `:reason :locator\|:hash`), nunca una decisión. Solo lectura |
| `docs reanchor NAME FILE` | `[--reason TEXT]` | declara el ancla nueva conservando ids: `:reanchored {:from :to :previous-file :reason}` + warning si el archivo viejo sigue |
| `docs untrack NAME` | `[--reason TEXT]` | desrastrea; `:closure {:file :reason}` |
| `docs delete NAME` | `--yes`, `[--reason TEXT]` | desrastrea y borra el fichero; sin `--yes` ⇒ `docs/confirmation-required` (3) |
| `docs recover DOC` | `--depth N`, `--links-only`, `--include-transclusions` (aceptada e ignorada) | `{:root :path :links [...] :unresolved [...]}`; enlaces sin resolver ⇒ `links/missing` (1) |
| `docs compose DOC` | `-o FILE\|-` | Markdown con transclusiones expandidas; sin resolver ⇒ `links/missing` (1) |

**Contrato de lectura (A1, 2026-10-08).** Un documento tipado recuerda el descriptor con el
que se escribió (el `:contract` de la evidencia de su arista de fuente); `docs show|list`,
`fields`, `sections`, `find`, `edges` y `stores check|health` lo leen bajo ESE descriptor
hasta que se actualiza, así que redefinir un modelo no cambia su payload en silencio.
`docs update NAME` (sin FILE ni `--data`/`--set`) y `stores update` mueven el documento al
contrato actual re-renderizando su payload registrado (y reescriben su fichero);
`models define|field-add … --backfill` hace lo mismo en masa. Un documento sin `:contract`
(anterior a A1 o migrado de v1) cae al contrato actual del modelo.

### include

Declaración en `kimun.include.edn`; detalle en `13`.

| subcomando | opciones | notas |
|---|---|---|
| `include check` | `--staged` | deriva entre declaración, git y store; `include/drift` (3) |
| `include gitignore` | `--write` | sin `--write` imprime el bloque gestionado en vez de escribirlo |
| `include hook` | `--install` \| `--uninstall` | hook pre-commit; encadena uno ajeno |
| `include build` | `--rebuild` | construye el store; `--rebuild` mueve el existente a `<store>.bak-<marca>-<ulid>` (nombre único; nunca pisa un respaldo anterior) y **arrastra la identidad de los documentos** (id de documento e id de árbol, leídos del store viejo por ruta cualificada antes de moverlo): :identities {:source :available :carried :minted :units-carried :models {:tree-carried :kept :advanced :new} :models-not-carried :not-carried :ambiguous :without-file}` (`:source` es el `.bak` del que se leyeron; `:without-file` cuenta los documentos sin archivo, que no tienen ruta por la que seguirlos). Lo que no se puede seguir se declara: warning `include/identities-not-carried` (rutas que ya no están, documentos que la declaración no construye —también los de clase genérica ingeridos a mano— o duplicadas) y `include/identities-unavailable` si el store viejo no se pudo abrir (el rebuild sigue con ids nuevos). Los modelos son **clases**: el rebuild conserva el id del árbol `models` y la versión y el contrato de cada modelo (`:kept` misma versión, `:advanced` contrato distinto ⇒ versión + 1, `:new` nombre nuevo); un modelo que la declaración ya no define se nombra en `:models-not-carried` y en el warning `include/identities-not-carried`. La dirección del descriptor (su hash) es la de un valor, no la identidad de una unidad: si un modelo pasa a ser unidad del grafo lo decide `M1`. Límite: el **historial** de versiones (`models history`) no se arrastra, ni el historial de documentos (`14 §21`, K1a, K1d) |
| `include status` | — | recuentos de la declaración |

### models

Validación del descriptor (tipos, bases, `:state`, template, `py•` rechazado) en `07`.

| subcomando | opciones | notas |
|---|---|---|
| `models define` | `-f X.edn`, `--dry-run`, `--backfill` | nombre nuevo ⇒ `:add-node`; existente ⇒ versión+1 y `supersedes`; el descriptor es v1 (`:template`) o spec 16 (`:anchoring`), nunca ambos; `:document-role :generated` se rechaza (F10) |
| `models field-add` | `NAME --field F --type T --description TEXT [--default D] [--required]` | nueva versión del descriptor |
| `models field-remove` | `NAME --field F` | nueva versión del descriptor |
| `models template` | `NAME [-f FILE]` | sin `-f` muestra el template; con `-f` lo reemplaza (nueva versión) |
| `models list` | `[--isa BASE]` | `[{:name :version :id :fields :documents :not-intact}]`; `--isa BASE` filtra a BASE y sus subclases transitivas por `:base` (spec 16 §4.1) |
| `models show` | `NAME [--format md]` | descriptor, bases, template, historial, documentos que lo referencian |
| `models history` | `NAME` | versiones (cadena `supersedes`) |
| `models check` | `[NAME] [-f DRAFT.edn]` | valida descriptores y documentos; `models/*` (3) |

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
> y responde `{:path :nodes :links}`) y `graph find TEXT [--kind K] [--limit N]` (los nodos cuyo id o etiqueta contiene TEXT, sin distinguir
> mayúsculas, mejor coincidencia primero: etiqueta exacta, prefijo de etiqueta, id exacto, y el resto);
> todas leen las declaraciones del proyecto
> (`src/kimun/face/cli/commands/graph.cljc`): `data` devuelve `{:nodes :edges :stats}` del mismo
> `(graph-data …)` que sirve `GET /api/graph` —nodos `{:id :label :kind :semantics :types}`, aristas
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

### fields

Campos de documentos tipados. `DOC` es nombre, tree-id o `Model:doc`; un campo de modelo se direcciona `models/Model[/field]`.

| subcomando | opciones | notas |
|---|---|---|
| `fields get DOC PATH` | — | valor con su sección (alias `show`) |
| `fields schema MODEL [FIELD]` | — | esquema del campo |
| `fields query FIELD` | `--where EXPR`, `--model M` | un campo a través de los documentos |
| `fields set DOC PATH VALUE` | — | crea si falta (alias `create`; `update` exige existir) |
| `fields unset DOC PATH` | — | elimina campo o elemento de lista (alias `remove`) |
| `fields append DOC PATH VALUE` | — | añade a una lista |
| `fields clean DOC PATH` | `--dedupe`, `--drop-empty` | limpia una lista |
| `fields clear DOC PATH` | — | vacía una lista |

### sections

| subcomando | opciones | `:data` |
|---|---|---|
| `sections list DOC` (alias `show`) | — | `{:document :model :path :sections [{:path :title …}]}`; un documento genérico (sin modelo) también: `:model nil`, `:class`, sin tags; si no se puede leer ⇒ `sections/unreadable` |
| `sections find [TERM]` | `--in physical\|semantic\|both` (both), `--regex`, `--fuzzy`, `--where EXPR` | `{:term :results [{:kind :store :name …}]}`; incluye las secciones de los genéricos (`:model nil`, `:class`), que `--model M` deja fuera; busca por título, no por texto (el texto es de `find`) |
| `sections fields DOC SECTION` | — | `{:document :section :fields [{:field_path :value …}]}`; sobre un genérico ⇒ `cli/usage` (6): no tiene campos |

### semantic

| subcomando | opciones | `:data` |
|---|---|---|
| `semantic show [TAG]` | — | un tag (`{:tag :parents :children :below :above :equivalents :documents}`) o el DAG (`{:roots :nodes :equivalences}`) |
| `semantic tags [PREFIX]` | — | `{:prefix :tags :documents}` |
| `semantic parent-add CHILD PARENT` | — | `{:changed …}` |
| `semantic parent-remove CHILD PARENT` | — | `{:changed …}` |
| `semantic equivalent-add A B` | — | `{:changed …}` |
| `semantic export` | `-o FILE` | payload (productor `kimun`, rutas relativas) |

### declare

| subcomando | opciones | `:data` |
|---|---|---|
| `declare read` | `[FILE…]` (rutas relativas al cwd; sin ellas, los `*.clj` bajo `kimun/` del cwd, recursivo y por ruta; sin carpeta o vacía, respuesta vacía y `:ok true`; sin store), `--declared-only` | `{:files [{:file :context :relations :propositions :readings}] :summary {:files :relations :propositions} :readings [{:pattern :at :context :matched :propositions :errors}] :read-propositions [p…] :reading-errors [{:path :pattern :at :type :message}]}`; el resumen suma `:readings :read-propositions :reading-errors` (cuentas) solo si el proyecto declara lectores. Con `(reading (files PATRÓN) LECTOR)` (`diseno-leer.md`) los archivos del proyecto que calzan con PATRÓN (la lista de git, si no el recorrido; nunca los generados ni los de `kimun/`) se leen cada vez que se pregunta: el lector recibe `doc` `{:path :front :sections :text}` y las proposiciones que declara salen en `:read-propositions` con `:source {:path}` y `:sources`; la misma proposición declarada a mano y leída es una (conserva su `:at`). Un lector que falla en un archivo (lanza, tarda más del límite, emite algo inválido, el archivo no se lee) no tumba a los demás: su fila va en `:reading-errors` y ese par no aporta nada; `--declared-only` no corre lectores. `terms`, `about`, `anchors` y el `ask` de `generate` ven declaradas y leídas juntas y traen `:reading-errors` solo si los hubo. Un `(reading …)` mal formado es `declare/bad-reading` (3). Evalúa los archivos como **un conjunto** (Clojure aislado en `sci`, `docs/v2/drafts/diseno-evaluar.md`): un contexto puede traer relaciones de otro del mismo conjunto con `(ns b (:require [a :refer [isa]] [c :as c]))`, evaluados en orden de dependencias; `:r` es `"contexto-que-la-define/nombre"` y muestra las proposiciones `{:r :a :b :context :at {:file :line} :id}` (`:r` y `:context` cadenas; `:a` y `:b` nodos etiquetados, iguales en JSON y EDN: `{:term "x"}`, `{:proposition id}`, `{:anchor …}`, `{:files …}` o un literal escalar; un vector o mapa como argumento es `declare/bad-node`); no escribe nada. Archivo ausente ⇒ `declare/missing` (1); un archivo que no evalúa ⇒ `declare/*` (3, p. ej. `declare/relation-redefined`, y del conjunto `declare/unknown-context`, `declare/duplicate-context`, `declare/require-cycle`, `declare/unknown-relation`, `declare/relation-conflict`; también `declare/reserved-context` para un `ns` como `clojure.core`, `user` o `kimun.declare.*`, `declare/bad-locator` si un `(at …)` está mal formado y `declare/timeout` si un archivo tarda más del límite: 10 s por archivo, o `$KIMUN_DECLARE_TIMEOUT_MS`) con `:file` y `:line`. Con FILE bajo `kimun/`, los contextos que requieren y que ningún FILE define se buscan en el resto de `kimun/` y se cargan como dependencias; la respuesta los lista en `:required [rutas]` (solo si hubo; también en `anchors`, `terms` y `about`) y `:files` solo trae los FILE nombrados |
| `declare anchors` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`), `--since COMMIT`; sin store | `{:files :anchors [{:proposition :role :r :other :anchor {:path :locator} :kind :declared-at {:file :line} :status :candidates :opened :hash? :before? :reason? :why?}] :summary {:files :anchors :opened :by-status} :since :pointer :head}`. Evalúa los archivos y, para cada `(at …)` usado como `:a` o `:b`, lo resuelve contra los archivos del proyecto (el cwd) con los localizadores de `kimun.surface.markdown.anchors` (formas en `kimun.surface.declared-anchors`: `(at "r")` archivo entero, `[títulos]` sección, `{:type :n}` bloque, `[inicio fin]` rango; `:n` y los ordinales de título son 1-based) o, en `.clj`/`.cljc`, con el selector de definición `(at "r" {:defn "nombre"})`: `defn`, `defn-` y `defmacro` directos del árbol raíz, con metadatos en el nombre, sin formas descartadas, citadas, condicionales de lector ni anidadas (`kimun.surface.clojure-anchors`; rango de líneas `[inicio fin)` y huella canónica del texto exacto de la forma). Sin comparación (`:since` nil): `:resolved \| :unresolved \| :file-missing`. Con `--since`, o con el puntero válido de `.kimun/seen.edn` en el cwd (`:pointer`), git dice qué archivos cambiaron y solo esos se abren: `:anchored \| :mutated \| :ambiguous \| :missing` (con `:candidates`, sin elegir) o `:unknown` con `:reason`; un archivo no cambiado sale `:anchored` con `:opened false`. Un localizador interno de Markdown sobre un archivo que no es `.md` es `:unsupported`; en `.clj`/`.cljc` solo se acepta `{:defn "nombre"}` (con una clave y nombre no vacío). Dos definiciones del mismo nombre dejan el ancla `:ambiguous` con todas como candidatas, sin elegir; mover la definición conserva la huella y sale `:anchored`, editar el cuerpo sale `:mutated` y borrarla bajo `--since`, `:missing`. Localizador mal formado ⇒ `declare/bad-locator` (3) con `:file` y `:line`; errores `git/*` como `stores changed`; no escribe nada |
| `declare add` | `--to ARCHIVO`, `--context NOMBRE`, `'FORMA'` | agrega el texto de FORMA (exactamente una forma, leída con el lector; varias o ninguna es `cli/usage`; en una línea nueva al final) a un archivo de declaración; con `--context` y sin el archivo, lo crea con su `(ns NOMBRE)`; si el archivo existe y `--context` no es su `ns`, `cli/usage`; sin archivo ni `--context`, `cli/usage`. Antes de escribir evalúa en memoria el conjunto con la forma (el proyecto `kimun/` si ARCHIVO cuelga de él, si no ese archivo solo): si no evalúa devuelve el error `declare/*` y no escribe; si la forma no aporta proposición ni relación nuevas, `:added false` con `:reason` y no escribe. Escritura atómica (temporal + renombrado) y solo de ese archivo: una de las dos escrituras del grupo. Data `{:file :added :propositions [las nuevas] :relations [nombres nuevos]}` |
| `declare remove` | `--to ARCHIVO`, `'FORMA'` | saca del archivo la forma de nivel superior que coincide con FORMA (la última coincidencia estructural, ignorando la metadatos de firma `^{:by … :at …}`) y deja el resto del texto; git guarda la historia (no hay forma de retractación). Antes de escribir evalúa el proyecto sin esa forma: si no evalúa devuelve el error `declare/*` y no escribe. Sin coincidencia, `:removed false` con `:reason` y no escribe. Escritura atómica y solo de ese archivo. Data `{:root :file :removed :propositions [las que se van] :relations [las que se van] :declarations [las que se van]}`; `declare/missing` si el archivo no existe, `cli/usage` si FORMA está vacía o hay más de una, o falta `--to` |
| `declare terms` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`; sin store) | `{:root :terms [{:term :count :ancestors :implicit}] :files :summary {:terms :implicit}}`. Todos los términos `{:term}` de las proposiciones, ordenados, con cuántas proposiciones los nombran y sus ancestros por puntos (`UI.view.dashboard` → `UI.view`, `UI`); un ancestro que nadie escribió sale con `:count` 0 e `:implicit true`. No interpreta el nombre de ninguna relación; no escribe nada |
| `declare about` | `TÉRMINO [FILE…] [--exact]` o `--path RUTA [FILE…]` (RUTA relativa al cwd y traducida a la raíz, fuera de ella es `cli/usage`, nunca se abre; `--exact` con `--path` es `cli/usage`); sin store | Con término: `{:root :term :exact :levels 1 :results [{:via :term :proposition :side :matched :other}…{:via :proposition :proposition :side :about :other}] :files :summary}`. Las proposiciones donde el término aparece como `:a` o `:b` (por defecto también los más específicos: `UI.view` incluye `UI.view.dashboard`; `--exact` no), con el lado y lo que hay al otro; después, un solo nivel, las proposiciones que tienen como término a una ya incluida (`:via :proposition`). Con `--path`: `{:root :path :results [{:via :anchor\|:files :proposition :side :other :locator?\|:pattern?}] :files :summary}`: las proposiciones con un `(at …)` sobre esa ruta y las con un `(files patrón)` que la cubre (`*` dentro de un segmento, `**` entre segmentos); varias clases por varios patrones dan varias filas. `--path` es la opción compartida con `docs create`. Sin `--path` ni término ⇒ `cli/usage`; no escribe nada |
| `declare members` | `'PATRÓN'` relativo a la raíz (un solo argumento, más es `cli/usage`; sin store; no lee declaraciones) | `{:root :pattern :members [ruta…] :files-from :git\|:walk :summary {:members}}`. Las rutas del proyecto que calzan con el patrón, expandidas ahora y nunca guardadas. La lista del proyecto sale de git (`ls-files --cached --others --exclude-standard`, los que existen) cuando el cwd es un repositorio, y del recorrido del directorio (sin `.git` ni `.kimun`) si no; `:files-from` lo dice. No escribe nada |
| `declare generate` | `[--check]`; sin FILE (trabaja sobre el proyecto `kimun/`; un FILE es `cli/usage`); sin store | `{:root :check :files [{:path :status :bytes :declared-at {:file :line}}] :summary {:files :created :updated :unchanged}}`. Corre las recetas de cada `(generated RUTA RECETA)` de las declaraciones (`diseno-generar.md`) y escribe cada archivo (escritura atómica, crea directorios; dos corridas seguidas dan los mismos bytes). Solo escribe rutas declaradas, dentro de la raíz, nunca bajo `kimun/`, `.git/` ni `.kimun/` ni a través de un enlace simbólico que salga de la raíz o entre en esos lugares (`declare/bad-generated`, sin escribir nada). Se corren todas las recetas antes de escribir: si una falla (`declare/bad-recipe` si no devuelve cadena, `declare/recipe` si lanza, `declare/timeout`) o una ruta se rechaza, no se escribe ninguno. Con `--check` no escribe y `:status` es `:missing\|:differs\|:same` (`:summary` con esas claves); si alguno no es `:same` la respuesta es el fallo `declare/generated-differs` (exit 3, como `include/drift`) con los mismos datos. `declare about --path RUTA` de un archivo generado incluye una fila `:via :generated`; de un archivo leído, filas `{:via :source :proposition p}` con lo que ese archivo dice |

**Raíz del proyecto** (los siete comandos de `declare`): el directorio más cercano, subiendo desde el cwd, que contiene la carpeta `kimun/`; si ninguno la tiene, la raíz del repositorio git del cwd; si tampoco, el cwd. Las rutas de `(at …)`/`(files …)`, las de `members`, `--path` y las de salida son relativas a esa raíz; un FILE, `--to` o `--path` dado se interpreta relativo al cwd. Cada respuesta lleva `:root` (ruta absoluta). El puntero `.kimun/seen.edn` de `anchors` se busca en la raíz.

### serve

`serve [start] [--port N] [--host H] [--token T] [--cors]`. Bloquea hasta interrupción; def. `127.0.0.1:8787`. `--token` (o `$KIMUN_SERVE_TOKEN`) exige `Authorization: Bearer TOKEN` (comparación en tiempo constante). Contrato de seguridad (evidencia `runs/subagents/2026-11-16-serve-seguro/`):

- **Arranque.** Un `--host` que no sea loopback (`127.0.0.0/8`, `::1`, `localhost`) sin token no arranca (`cli/usage`); `--token ""` o variable vacía es `cli/usage`, no «sin auth»; `--cors` sin token es `cli/usage`. No hay `--insecure`.
- **Rutas confinadas al proyecto** (solo HTTP; la CLI no cambia). La raíz es el cwd del servidor. Un parámetro que nombra un archivo (`path` de `/docs`, `/docs/create`, `/docs/track`) se rechaza si es absoluto, trae `..`, nombra `.git` o `.kimun`, o —tras seguir enlaces simbólicos, también los rotos— sale de la raíz; en las rutas que escriben, `name`, `id`, `doc` y `model` (a cualquier profundidad del cuerpo) no admiten `/`, `\` ni `.`/`..`. Rechazo: 400 `serve/path-outside-project`, sin leer ni escribir nada. Un solo punto de validación (`kimun.surface.http.guard`), declarado por ruta con `:paths`.
- **Sin token (solo loopback):** `Host` debe ser un nombre/IP loopback con el puerto del servidor (si no, 403 `serve/host-not-allowed`); un `Origin` que no sea el propio se rechaza en toda ruta salvo `/health` (403 `serve/origin-not-allowed`); todo `POST` con cuerpo exige `Content-Type: application/json` (415 `serve/unsupported-media-type`).
- **Con token:** no se mira `Host` (puede haber nombre público o proxy); `Origin` ajeno se rechaza salvo con `--cors`, que es lo único que lo relaja; el `Content-Type` JSON se exige igual.
- Orden: `OPTIONS` (404 sin `--cors`), `Host`, `Origin`, 401, 405/404, 415, 400 (cuerpo o ruta fuera del proyecto).

### mcp

`mcp`: un servidor MCP (Model Context Protocol) por stdio sobre los comandos que ya existen; no tiene opciones. Se arranca como proceso hijo del cliente (`kimun mcp`, con el directorio de trabajo del proyecto): lee de stdin un mensaje JSON-RPC 2.0 por línea, escribe una línea por respuesta en stdout y nada más (registros y errores propios, solo por stderr). EOF en stdin termina con 0. Implementa `initialize`, `notifications/initialized`, `ping`, `tools/list` y `tools/call`; declara solo `capabilities {tools {}}`. Método desconocido `-32601`, JSON inválido `-32700`, parámetros inválidos (herramienta desconocida, argumento fuera del esquema, de otro tipo o faltante) `-32602`; una notificación (sin `id`) nunca se responde.

Las herramientas son una tabla de datos (`kimun.surface.mcp/tools`, como las rutas de `serve`): `{:name :description :inputSchema :argv :read-only}`. Los tipos del esquema son `string`, `boolean`, `array` de `string`, `integer` y `number` (`limit` de las herramientas del grafo es el primer argumento numérico, 2026-12-13). `tools/call` traduce los argumentos a argv y llama a `kimun.cli.main/run` (inyectada por el comando) con el cwd del servidor; el **envelope tal cual** va como JSON en `content [{type "text" text …}]`, con `isError true` si `:ok` es false (un fallo del comando no es un fallo del protocolo). Los nombres de archivo se pasan a la CLI sin abrirlos. No hay forma de ejecutar un comando fuera de la tabla.

| Herramienta | Argumentos | Comando |
|---|---|---|
| `kimun_declare_read` | `files?`, `declared_only?` | `declare read [FILE…] [--declared-only]` |
| `kimun_declare_anchors` | `files?`, `since?` | `declare anchors [FILE…] [--since C]` |
| `kimun_declare_terms` | `files?` | `declare terms [FILE…]` |
| `kimun_declare_about` | `term` o `path` (uno), `exact?`, `files?` | `declare about TERM [FILE…] [--exact]` / `--path PATH` |
| `kimun_declare_members` | `pattern` | `declare members PATTERN` |
| `kimun_changed` | `since?` | `stores changed [--since C]` |
| `kimun_seen` | — | `stores seen` |
| `kimun_health` | — | `stores health` |
| `kimun_declare_generate_check` | — | `declare generate --check` (solo lectura; falla con exit 3 si algo difiere) |
| `kimun_declare_generate` | — | `declare generate` (escribe los archivos generados) |
| `kimun_declare_add` | `to`, `form`, `context?` | `declare add --to FILE FORM [--context N]` (escribe en un archivo de declaración) |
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
| `kimun_graph_find` | `text`, `kind?`, `limit?` (número) | `graph find TEXT [--kind K] [--limit N]` |
| `kimun_declare_preview` | `paths?` | `declare preview [PATH…]` |
| `kimun_eval` | `code` | `eval --read-only -- CODE` |
| `kimun_eval_write` | `code` | `eval -- CODE` (el único `readOnlyHint: false` junto con `declare_add`/`declare_generate`) |
| `kimun_sexpr_catalog` | — | `(sdk-catalog)` por `eval --read-only` |
| `kimun_code_catalog` | — | `code catalog` |
| `kimun_code_eval` | `code` | `code eval CODE` |
| `kimun_plugins_list` | — | `plugins list` |
| `kimun_types_list` | — | `types list` |
| `kimun_types_check` | — | `types check` |
| `kimun_types_compact` | `paths?` | `types compact [PATH…]` |

La tabla es una muestra y `tools/list` es la autoridad: el 2026-12-13 el servidor anunciaba
**29** herramientas (las 19 de arriba más estas diez), y la familia `graph_*` ya está expuesta
por el grupo `graph` del árbol. El protocolo contesta `initialize` con
`protocolVersion 2024-11-05` y `serverInfo {name kimun, version <VERSION>}`, y `tools/call`
devuelve el envelope de siempre como `content[{type text, text "<json>"}]`.

Lo que supone del protocolo (sin poder contrastarlo con la especificación): `tools/list` devuelve `{tools [{name description inputSchema annotations {readOnlyHint bool}}]}`; `tools/call` recibe `{name arguments}` y devuelve `{content [{type "text" text}] isError bool}`; `initialize` devuelve `{protocolVersion capabilities serverInfo {name version}}`, con la versión pedida si es `2024-11-05`, `2025-03-26` o `2025-06-18`, y `2024-11-05` si no; no hay lotes JSON-RPC (un arreglo es `-32600`); un valor de cadena (suelto o dentro de un arreglo) que empieza por `-` es `-32602` y `run` no se llama, para que ninguna herramienta reciba opciones que su esquema no declara.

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

Tabla de rutas como datos en `src/kimun/face/http/routes.cljc` (el módulo se llamó
`kimun.surface.http` antes de la reorganización por anillos); cada ruta delega en un comando de
§3 o en una vista de `views.cljc`.

**Vivo el 2026-12-13**, comprobado con `curl` contra `serve` (35 rutas en la tabla del código):

- lectura: `GET /health`, `/schema`, `/graph`, `/doctor`, `/lint`, `/ast`, `/fields`,
  `/extract`, `/render`, `/stores/sense`, `/stores/health`, `/plugins`, `/types/check`,
  `/detector/status`;
- grafo de las declaraciones: `GET /api/graph` (`graph data`) y
  `/api/graph/{node,edges-from,edges-to,neighbors,descendants,parent,roots,cycles,find,export}`, cada
  uno el envelope de su subcomando de `kimun graph`; `node`/`edges-from`/`edges-to` piden
  `?node=ID`, `neighbors` acepta además `?relation=`, `descendants` lo exige, `cycles` acepta
  `?relation=` y `?limit=`, `parent` exige `?node` y `?relation`, `roots` exige `?relation`, y
  `find` pide `?q=` y `export` acepta `?relation=`. Falta un parámetro es `serve/missing-parameter` (400); un nodo que el
  grafo no nombra es `graph/missing` (404);
- escritura: `POST /save` (`{changes:[…]}` o `{doc,payload}`, ver §3), `/api/author/{declare,document,save}`,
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

Comprobado el 2026-12-13 con el binario; lo que sigue es lo que **no** contesta:

- **Evaluador anclado** (S4/S5 de la planificación retirada). El grupo `eval` **sí** existe
  (`kimun eval '(+ 1 2)'` → exit 0), pero no hay evaluador anclado: `next`, `check`, `rel`,
  `anchors`, `anchor add` y `derive` devuelven `eval/not-available` (exit 6), y tampoco hay
  `.kimun/session.edn` ni outbox. Diseño en `docs/archive/v2/09-evaluador-anclado.md`.
- **Task `bb wheel`**: no existe (el envoltorio se distribuye como árbol, no como wheel).
  El *cliente Python* **sí** existe desde el 2026-12-13: `python/kimun/` (ocho módulos,
  contrato en `18 §6`, con su gate en `ci.yml`). La nota que daba `python/` por borrado el
  2026-11-15 hablaba del adaptador viejo.
- **Motores de derivados**: las capacidades `kimun/derive` y `kimun/materialize` ya no se
  registran —no hay store que las registre desde el 2026-12-02— y ningún comando las
  ejercita; `derive` no es un grupo.

