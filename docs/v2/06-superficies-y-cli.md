---
estado: vigente
posee: inventario de la CLI, envelope, códigos de salida y rutas de serve
fuentes: [bases/cli/src/kimun/cli/**, test/fixtures/cli/]
al: 2026-12-28
---

# kimun — Superficies y CLI

> Inventario de la CLI de `kimun`: grupos, subcomandos, opciones, forma de `:data` y
> códigos de salida. Corresponde a `bases/cli/src/kimun/cli/**` (`main.cljc`, `args.cljc`,
> `errors.cljc`, `commands/*`), con `out.cljc` en `components/out/src/kimun/out/out.cljc`.
> Autoridad según `docs/v2/README.md`. El sustrato es `docs/v2/02`; la
> distribución, `08`; la inclusión en git, `13`. Los anillos y reglas de dependencia son `03`.

> La superficie es la de `kimun help all`: `eval`, `repl`, `plugins list|show`, `types list|check|compact`,
> `doctor`, `check`, `pkg check|list|new`, `sparql`, `vocab check|compile`, `view export`, `publications [list]|show|diff`, `stores health|sense|changed|seen|heartbeat`,
> `include check|gitignore|hook`, `extract`, `render`, `validate`, `fields get|set`, `declare
> read|add|anchors|terms|about|members|generate|preview`, `serve`, `mcp` y `code catalog|eval`; los
> módulos viven en `bases/cli/src/kimun/cli/**`, `bases/http/src/kimun/http/**` y
> `bases/mcp/src/kimun/mcp/**`, y los componentes en `components/<nombre>/src/kimun/<nombre>/**`.
> Para el contrato de superficie del consumidor manda `18-superficie-para-consumidores.md`.

## 1. Envelope, opciones globales y códigos de salida

Todo comando escribe **un** valor en stdout, construido por `kimun.envelope.interface` y escrito con `kimun.out.interface.out`, salvo los dos
que transmiten en flujo (`stores heartbeat`: NDJSON; `mcp`: una línea JSON-RPC por respuesta, ver
§3):

```clojure
{:ok true  :command "declare read" :store nil :revision nil
 :data {…} :warnings [{:type … :message …}]}
{:ok false :error {:type "declare/missing" :message "…" :data {…}} :exit 1}
```

En un proyecto sin store (declaraciones en `kimun/`, sin `.kimun/`), `:store` y `:revision` salen
`null` (comprobado el 2026-12-14 con `declare read` y `eval`).

**`--` corta las opciones** (`components/command/src/kimun/command/args.cljc`): lo que va detrás es posicional tal cual,
incluso `--format`; una opción tiene que ir antes. `kimun graph find -- -x` busca el texto `-x`.
Un valor que empieza por `:` es un valor, no una opción: `models remove-field NoteDoc :note.model/tags`
y `models remove-field NoteDoc note.model/tags` son lo mismo (2026-12-14).

- `:type` es el keyword del error (`03 §2`) impreso como `"ns/name"`; el stacktrace solo con `--debug` (a stderr).
- Un comando con `:warnings` sigue en `:ok true`.
- **Documentos con problemas.** Un documento ilegible, con un frontmatter YAML roto o con un valor que no calza con el tipo de su relación (`graph/bad-object-kind` desde una proyección) no falla el comando: queda fuera lo que no se puede leer (con un valor malo, solo ese campo) y el resto entra. Toda consulta que abre una sesión dice en una línea de `:warnings` cuántos documentos son, y `declare read` del proyecto entero trae en `:reading-errors` una fila por caso `{:path :field? :type :message}`. Un documento sin frontmatter no es un problema. Con la sesión abierta desde la base se dicen los mismos: las filas se guardan junto a ella. `fields set` puede corregir el valor malo; escribir uno nuevo se rechaza. Un error en `kimun/*.clj` sigue deteniendo con su mensaje.
- Un exit distinto de 0 siempre lleva `:ok false` y `:exit` repetido en el envelope.
- **Excepciones explícitas: `stores heartbeat` y `mcp`.** `stores heartbeat` escribe una secuencia en stdout (NDJSON, un registro JSON compacto por línea) en vez de un envelope; su contrato está en §3, «El latido» (`mcp` escribe una línea JSON-RPC por respuesta, §3 `mcp`). Un fallo anterior al primer registro (opción inválida, sin store) sí es el envelope de fallo habitual.

Opciones globales (`kimun.command.args`):

| opción | significado |
|---|---|
| `--store PATH` | directorio del store (`.kimun` o su proyecto); si falta, `$KIMUN_STORE`; si falta, walk-up |
| `--format FMT` | `json` (defecto) · `edn` · `text` · `md` · `yaml` · `ast`. En `text`, un `:data` que trae `:report` (el texto que un comando escribió para leerse) se imprime solo: lo traen `languages`, `declare about`, `declare sharing`, `declare without` y `publications [list]|show|diff` (una fila por afirmación o por respaldo, ids abreviados a 12 caracteres, que `--proposition` acepta; `kimun.command.report`). `json` y `edn` traen lo mismo como datos, con ese texto en `:report`. Un `:data` que es una cadena (un documento, como el de `graph export --rdf`) se imprime tal cual |
| `--actor NAME` | actor de las transacciones (defecto `$KIMUN_AUTHOR`, si no `git config user.name`; una sola función, `kimun.git.author/resolve-author`, decide quién firma toda escritura) |
| `--debug` | imprime el stacktrace de un error inesperado en stderr |
| `--wait` | si otro proceso escribe, espera en vez de fallar con `store/busy` |
| `--help`, `--version` | uso y versión |
| `-o FILE`, `--output FILE` | solo `extract`, `render` y `graph export` escriben su resultado en FILE. Cualquier otro comando de kimun la rechaza con `cli/usage` (6) y no escribe nada (antes la aceptaba, imprimía la respuesta y no dejaba archivo): la respuesta se guarda redirigiendo, `kimun eval '(summary)' > FILE`. Un grupo de un plugin del proyecto lee sus propias opciones (`kimun.surface.interface/output-takers`) |

**La ayuda** (`kimun.surface.interface`; el texto es dato de `components/surface/src/kimun/surface/core.cljc` y
ahí se cambia, no aquí). Siempre sale como texto, se pida el formato que se pida.

| se pide | contesta |
|---|---|
| `kimun`, `kimun help`, `kimun --help` | la primera pantalla: ordenada por lo que se quiere hacer (qué dice un archivo, qué se dice de un nombre, qué decía antes, si algo cambió, por qué se sostiene una afirmación, comprobar las reglas, exportar y consultar en un lenguaje estándar, buscar, escribir), una línea por tarea con el comando o la forma de `eval` que la resuelve; lo que va entre acentos graves corre tal cual, con las MAYÚSCULAS reemplazadas. Termina con «not yet» (lo que ningún comando hace todavía) y los nombres de los grupos |
| `kimun help GRUPO`, `kimun GRUPO --help` | la ayuda de ese grupo: para qué es, sus comandos, sus opciones con lo que significan (las de `kimun.surface.specs` que sus líneas nombran), una línea `example: kimun …` que corre tal cual en un proyecto, o por qué no tiene una, y sus notas, entre ellas lo que el grupo no hace todavía |
| `kimun help GRUPO SUB`, `kimun GRUPO SUB --help` | solo las líneas de ese subcomando |
| `kimun help all` | todos los comandos de todos los grupos en una página, las opciones globales y los códigos de salida |
| `kimun help forms [PALABRA]` | las formas de `eval` (`(sdk-catalog)`), una por línea bajo su categoría, con la primera frase de lo que hacen y `(w)` en las que escriben. Con PALABRA: las de esa categoría (`kernel` son las de `(help)`), o las que la nombran en su nombre, firma o descripción, cada una con su descripción entera y un ejemplo. Lo mismo como dato: `(sdk-catalog)` y `(sdk-catalog "PALABRA")` |
| `kimun help start` | cómo empezar en un proyecto que ya existe |

Un grupo que no existe con `--help` contesta la primera pantalla. Cada comando de la primera
pantalla y el ejemplo de cada grupo los corre un test sobre el proyecto de
`docs/v2/tests/agente-nuevo/` (`bases/cli/test/kimun/cli/help_test.cljc`); la ayuda entera está
fijada en `test/fixtures/cli/s0/commands.edn`.

Una línea que no se pudo leer (una opción desconocida, un valor que falta) contesta en el formato
pedido, escrito `--format text` o `--format=text` (`kimun.surface.interface/format-of`); sin formato
legible, en JSON.

Un primer token que no sea grupo conocido devuelve `eval/not-available` (exit 6) nombrando los grupos; el evaluador sí existe hoy: el grupo `eval` y la forma suelta `'(...)'` evalúan S-expressions sobre el kernel (`eval '(+ 1 2)'` → `:ok true`, exit 0; comprobado el 2026-12-14).

Códigos de salida (`kimun.errors.interface.errors`): 0 ok, 1 `missing`/`empty`, 2 `ambiguous`, 3 rechazo de entrada, 4 `conflict`/`stale`, 5 fallo de la maquinaria (store, serve, markdown, MCP), 6 uso, 7 capability, 70 inesperado. La tabla explícita:

| exit | cuándo |
|---|---|
| 0 | ok |
| 1 | `*/missing` o `*/empty` por nombre (`graph/empty`, `docs/missing`, `models/no-file`, `eval/missing`, `file/not-found`), y los `unknown` de catálogo: `eval/ambiguous`, `ref/unknown`, `view/unknown`, `notation/unknown`, `scxml/unknown-machine`, `cli/unknown-model`, `publication/unknown` (los `*/ambiguous` van a 2) |
| 2 | `*/ambiguous` |
| 3 | rechazo de entrada, y el bundle/pod que no verifica (`:pod/verify-failed`): namespaces `models` `validate` `docs` `fields` `graph` `semantic` `include` `declare` `git` `code-mode` `session` `author` `types` `plugins` `ref` `view` `notation` `export` `projection`, más las familias que rompe la entrada del usuario `action` `amend` `canon` `datalog` `db` `pkg` `persist` `propagate` `reason` `repl` `sparql` `support` `trees` `vocab` `database` `proposition` (auditado el 2026-12-14: eran 70); `:plan/rejected` salvo chequeo de capability; `:eval/read-only`, `:validate/missing`, `:check/violated`, `:check/failed` (`check` sin nombre: la base de conocimiento tiene un error) |
| 4 | `*/conflict`, `*/stale`, `plan/conflict`, `store/stale`, `store/busy`, `database/conflict`, `database/locked`, `pkg/exists`, `resident/already-running`, `write/*` (dos caminos reclamando un destino) |
| 5 | namespaces `markdown` `serve`; `store/corrupt`, `mcp/no-runner`, `graph-store/not-storable` (una forma del grafo para la que la base no tiene atributo), `database/needs-whole` (una publicación que la base no puede escribir sobre la anterior en una transacción); `doctor/store` (`doctor`: la base local no se puede escribir); `cli/no-store`, `cli/store-exists` (estos dos viven en `errors.cljc` pero no tienen productor en `src/` el 2026-12-14: sin store, los comandos leen las declaraciones del proyecto) |
| 6 | `cli/usage`, `:pod/usage`, `org.babashka/cli`, `eval/not-available` |
| 7 | capability que la operación no tiene, y el pod que no se puede bajar o no existe para esta plataforma (`:pod/download-failed`, `:pod/unsupported-platform`): `plan/rejected` con `{:check :capability}`, `path/forbidden`, `path/not-a-file`, `sparql/read-only`, `engine/unsupported`, `pkg/engine-not-synced`, `authoring/locked-sources-required`, `rdf/*`, `database/needs-jvm`, `publication/no-database` (la sesión trabaja en memoria y no guarda publicaciones), `doctor/incomplete` (`doctor`: falta un componente de la instalación), `check/unavailable` (`check` sin nombre: la instalación no tiene lo que una parte necesita) |
| 70 | cualquier otra cosa, y los internos deliberados: `action/failed`, `cli/unexpected`, `database/closed`, `detector/closed` |

## 2. Estado en disco

La verdad son los archivos. `stores seen` mantiene el puntero `.kimun/seen.edn` y
`kimun.include.edn` declara qué versiona el repo (`13`).

Lo que se deriva de un proyecto se guarda además en su **base** (`database`, brick `graph-store`),
una por rama de git, sin pedirlo: en `.kimun/database` si el proyecto tiene `.kimun/`, y si no en
el directorio de caché del usuario (`$XDG_CACHE_HOME` o `~/.cache`, `kimun/database/`); nunca se
crea `.kimun/`. Se escribe **después de responder**: un solo escritor por base, que escribe lo
último; lo transactado en la sesión no se guarda. Cerrar la sesión o `resident stop` esperan lo
pendiente, con plazo; lo cortado se rehace desde los archivos al reabrir. Un fallo al escribir no
falla el comando: sale en `:warnings` del siguiente y en `doctor` (`store/not-written`, código 5). Una forma
que los atributos de la base no pueden decir no se guarda a medias: esa publicación falla
(`graph-store/not-storable`) y el mensaje dice la proposición, la clave y el valor. Con la base
tomada por otro proceso, con `--no-reading` o con `--memory`, la sesión trabaja solo en memoria.

Un texto que el motor no admite en un valor (más de `database/max-string` caracteres) se guarda como
una marca con su sha256 y, aparte, entero en trozos (`graph-store`); al leer vuelve idéntico, y la
vista de consulta compara con la misma marca, así que igualdad y unión no cambian. Una base guardada
antes de esto se lee tal cual; la que no llegó a escribirse se rehace desde los archivos.

La base y las consultas Datalog (`q`, vistas `{:query …}`) necesitan la JVM, que es donde corre el
servicio: en un proceso de Babashka, consultar con Datalog o abrir una sesión sobre una base ya
escrita es `database/needs-jvm` (7). Sin base escrita la sesión abre y el guardado falla aparte
(`store/not-written`).

Lo que dicen un lector y una proyección con los mismos nodos, relación y contexto es **una**
proposición con sus dos fuentes. El documento como término (`(rel id …)`) y como ancla
(`(rel (at ruta) …)`, lo que emite la proyección) son dos nodos distintos, y cada uno cuenta lo suyo.
`q`, `graph data` y `sparql` cuentan las mismas proposiciones por relación; `sparql` suma además las
triplas que la exportación RDF genera por su cuenta (`rdf:type`, `rdfs:comment`, `rdfs:label` de
los autores, listas).

El servicio deja además sesiones **en memoria y de solo lectura** abiertas para los comandos que
solo leen (`fields get`, `graph`, `models`, `search`, `related`/`rel`/`common`, `check`): se abren
la primera vez y se ponen al día con los archivos en cada pedido, con la misma regla que las de
`eval`; lo que un usuario evalúa no llega a ellas. Un cambio en las reglas de git que dicen qué
archivos se ven (`.gitignore` e `info/exclude`) cuenta como un cambio de declaraciones: la sesión
se abre de nuevo. `repl`, `serve` y `mcp` no las usan.

## 3. Grupos de la CLI

### Los dos diagnósticos (`doctor`, `check` sin nombre)

Son dos preguntas distintas y cada comando contesta una (JP, 2026-12-29; el diseño y la
clasificación de cada comprobación, en `docs/v2/drafts/diseno-contexto-como-propiedades.md` §6).
El código es de `components/doctor` (`installation.cljc`, `base.cljc`, `command.cljc`). Con
`--format text` los dos imprimen un texto para leer, que en `json` y `edn` viene en `:report`,
también cuando fallan.

| comando | opciones | `:data` y notas |
|---|---|---|
| `doctor` | — | **La instalación**, en cualquier directorio; no lee lo que el proyecto dice. `{:root :verdict :complete? :components [{:component :state :detail :repair}] :project {:here? :root :declarations :git} :findings :report}`. Una fila por componente, en este orden: `kimun` (versión y qué lo corre), `pod` (el de tree-sitter, con el mismo lookup de `pod path`), `python` (el intérprete del motor de reglas y sus paquetes, preguntándole sus versiones), `database` (la base local del directorio: si se puede leer y escribir, sus publicaciones, la versión de esquema que escribe este kimun, y lo que quedó de otras), `resident` (si el comando corrió en uno, y su socket) y `project` (si hay declaraciones `kimun/*.clj` y un repositorio git). `:state` es `present`, `missing` (un componente que kimun necesita y no encuentra), `broken` (la base local no se puede escribir o leer), `absent` (no está y no hace falta: sin proyecto, sin residente, sin base todavía) o `unchecked`. `:findings` son los de la base local, con los códigos de siempre: `store/obsolete` (quedó `.kimun/datalevin`), `store/not-written` (la última publicación no se escribió) y `store/set-aside` (bases que no se pudieron leer y se apartaron). `:verdict`: `complete`; `incomplete` ⇒ `doctor/incomplete` (7); `store` ⇒ `doctor/store` (5). Nunca 3. No tiene opciones: `--strict`, `--full`, `--only` y `doctor check` responden `cli/usage` (6) nombrando `kimun check` |
| `check` (sin nombre) | `--strict`, `--full`, `--only expected\|repairable\|error`, `--as-of FECHA` (§declare, «La vigencia») | **La base de conocimiento**; no mira la instalación. `{:root :project? :verdict :ok? :summary {:error :repairable :expected :total :groups} :parts {:structure n… :backing n… :rules n…} :unchecked [{:part :why :see}] :by-severity :findings :report}`. Cada hallazgo es `{:severity :category :code :doc :detail :part}` (+`:repair`, `:count`, `:examples`), uno por causa (`--full`: uno por caso), y `:part` dice su parte: `structure` (¿se puede leer la base?: declaraciones y lectores, paquetes, `kimun.include.edn`, modelos, documentos generados), `backing` (¿lo dicho sigue teniendo su fuente?: anclas, enlaces `[[…]]`; los de un documento que un glob de `:exclude` de kimun.include.edn reclama no se juzgan como rotos y `:links-excluded` dice cuántos documentos quedaron fuera por eso) o `rules` (¿lo dicho se sostiene?: formas SHACL y tipos que no validan, juzgados con los hechos de todos los contextos juntos). Algún `error`, o con `--strict` algún `repairable` ⇒ `check/failed` (3) con la misma respuesta en `:error :data`. Si la instalación no tiene el motor de reglas, las reglas no se juzgaron: no es un hallazgo, sale en `:unchecked` remitiendo a `kimun doctor` ⇒ `check/unavailable` (7) si no hay errores. `--context` sin nombre es `cli/usage`. `check NOMBRE [--context C]` es otro comando (§6) |

### kernel y plugins (`eval`, `repl`, `plugins`, `types`, `pkg`, `sparql`, `languages`, `view`, `code`)

Esta es la superficie del núcleo actual (2026-12-14), sin store; trabaja sobre las
declaraciones de `kimun/` y una sesión en memoria, guardada además en la base (§2); `--memory` la deja solo en memoria.

| comando | opciones | `:data` y notas |
|---|---|---|
| `eval [EXPR \| -f FILE \| --stdin]` | `--memory` \| `--engine ENGINE`, `--read-only`, `--no-reading`, `--tolerant` | `{:root :backend :value :summary}` (+`:declaration-errors`); con `--read-only`, si la expresión cambia la base es `eval/read-only` (3) |
| `repl [--memory\|--engine ENGINE]` | — | REPL de S-expressions sobre la misma sesión, por stdin/stdout; no imprime un envelope |
| `plugins list` \| `plugins show NAME` | — | `list`: `{:root :plugins :summary {:total :base :governed}}`; `show`: la entrada del plugin con `:root` |
| `types list` | — | `{:root :types :bindings :summary {:types :bindings}}` |
| `types check [FILE…]` | — | resultado del validador universal con `:root`; si algo no valida, `types/invalid` (3). Un tipo de `type-of` sin `def-type` no valida; una clase afirmada solo por `isa` que nadie declaró se cuenta en `:undeclared` y no falla |
| `types compact [PATH…]` | `--cluster`, `--min-run N` | `{:root :files :summary {:files :original-blocks :compacted-nodes}}` (+`:clusters` con `--cluster` o varios archivos) |
| `pkg check [--ring N]` | — | `{:ok :checked :by-ring :by-origin :findings :order :packages :mutual-ring1 :ring-filter}`; violaciones ⇒ `pkg/check-failed` (1) |
| `pkg list [--ring N]` | — | `{:count :ring-filter :by-ring :by-origin :order :packages}` |
| `pkg new --ring <1\|2\|3\|4> <id>` | `--dir DIR`, `--prefix PREFIX`, `--iri IRI`, `--quarantine`, `--retire-when CRITERIA`, `--overwrite` | esqueleto del anillo (pkg.edn, fuente y prueba de contrato) y lo verifica con `pkg check` |
| `sparql QUERY \| -f FILE` | `--context C`, `--limit N` | `{:form :vars \| :rows \| :boolean \| :triples :looked}` de la proyección TriG, de solo lectura; los nombres, abajo. `:looked` dice sobre qué corrió la consulta: `:lost` cuenta las partes del proyecto sin regla RDF (la consulta no las vio) y `:lost-what` dice cuáles, por clase y razón, con el id de una: `[{:what :reason :count :example}]`; cada una, en `(:lost (export-rdf {:format :trig}))` |
| `vocab check [PREFIX]` | — | comprueba los vocabularios compilados (`resources/kimun/vocab/*.clj`): sha de la fuente (si cambió, `:vocab/stale`), ida y vuelta isomorfa salvo `:lost` catalogado; `{:checked :mismatches :stale :results}`; uno declarado a mano (`scxml`) es `:vocab/declared` |
| `vocab compile FILE --prefix P` | `--iri IRI`, `--out FILE`, `--author NOMBRE`, `--url URL`, `--rdf-format turtle\|xml` | compila un vocabulario Turtle/RDF-XML a `vocab.<P>` determinista (`resources/kimun/vocab/<P>.clj` por defecto); `--prefix` y `--iri` son obligatorios si no están en `sources.edn` (`cli/usage`) |
| `languages [LENGUAJE…]` | — | corre la batería de lenguajes formales (diseño: `docs/v2/drafts/bateria-lenguajes-formales.md`; casos y razones: `resources/kimun/battery/`; código: `components/language-battery`) y contesta `{:rows [{:language :level :level-name :result :why :case-node :needs? :delegated? :checks?}] :summary :levels :languages :oracles :report}`: una fila por lenguaje (RDF, SKOS, SPARQL, SHACL, OWL RL, SCXML, Prolog, ELIZA, Lisp, SHRDLU) y nivel (1 representa, 2 conserva el significado, 3 ejecuta igual). `:result` es un resultado de EARL: `passed` solo si todas las comprobaciones (`:checks`, cada una `{:id :says :ok :found :oracle …}` con las dos respuestas) se sostuvieron en esa corrida contra su implementación de referencia; `failed` con la diferencia; `cantTell` si el adaptador semántico o el motor no corren; `untested` con la razón, los nodos del plan que faltan (`:needs`) y lo que es cada uno dicho en palabras (`:missing-first`, de `:missing` en `resources/kimun/battery/languages.edn`); `inapplicable`. `:delegated` dice lo que kimun hoy hace mandando el caso al oráculo (SPARQL, SHACL, OWL RL), que no cuenta como ejecutar. Qué filas corren y qué dan lo dice el comando, no este documento. `--format text` imprime solo `:report` (qué se mide, la tabla y cada comprobación): la tabla no recorta lo que encontró una comprobación (el `:why` de los datos sí, a 120 caracteres por comprobación; `:checks` lo trae entero) y no nombra rutas del repositorio ni nodos del plan, dice lo que falta en palabras. Trae sus casos y no lee el proyecto. Una fila `failed` es una respuesta: sale 0 siempre que la batería corrió; un lenguaje que no tiene es `cli/usage` (6) con `:known`. En `eval`: `(language-battery)`, `(language-battery {:languages ["SPARQL"]})` |
| `view export --view NAME\|EDN --notation ID` | `--out FILE` | `{:root :notation :bytes :projection}` + `:out` si se escribió, o `:yaml` si no; la ruta queda bajo la raíz. Una vista `statechart` con el foco en una máquina (`vocab.scxml/scxml`) exporta la máquina (estados, inicial, finales y transiciones con evento y `cond`), diga lo que diga el resto de la vista. El spec lleva lo que la vista dibujada sabe: la etiqueta de un nodo es el rótulo de su glifo sobre su título declarado (`skos:prefLabel`, si no `rdfs:label`, si no `dcterms:title`; sin ninguno, su nombre), y el título declarado sobre la proposición de una línea es su nota: `(skos/prefLabel (transitions_to A B) "cerrar")`. En `component`, el `kind` es el del glifo y, si es el por defecto, el tipo declarado como texto con `dcterms/type` (que también satisface un `where` de `kind` de la notación; el `kind` de la vista sigue siendo el del grafo). Al dibujar con una notación, la arista de título cuyo texto ya es esa etiqueta o nota no se dibuja ni cuenta como saltada. En `state` el evento es el texto que la notación escribe en la línea (en `statechart`, la nota) y, vacío, el nombre de la relación; en `component` y `class` la nota va en `label`, y en `activity` es la clave de la rama. El `kind` es el que decidió un glifo que no es el por defecto, donde el tipo de spec lo admite (en `state`, solo `final`). `:projection :lost` es `{:nodes :edges :skipped}` (`:skipped`: relaciones que la notación no dibuja), más, solo si los hay, `:labels [[id etiqueta]]`, `:kinds [[id kind]]`, `:notes [[origen relación destino nota]]` y `:relation-names [[origen relación destino]]` (relaciones cuyo nombre reemplazó el evento y la notación no implica), más `:truncated {:limit n}` si la vista se cortó por su límite de nodos y, para una máquina, `:machine` con lo que el tipo `state` no puede llevar (`assign`, la clase que gobierna y su propiedad de estado, …); ambos salen en `:warnings`. Si se perdió alguna relación, sale en `:warnings` y el exit es 0; si la vista mostraba relaciones del grafo y el spec no conserva ninguna, falla con `export/all-relations-lost` (exit 3) sin escribir `--out`. La contención calculada de los nombres con puntos no cuenta como relación del grafo, y una vista sin relaciones no falla. Lo mismo vale para el SDK `export-spec` (también por `eval`, MCP y HTTP); `export-check` no falla, informa |
| `code catalog` | — | el catálogo del SDK de solo lectura de Code Mode (`sdk/*`, límites y ejemplos) |
| `code eval CODE` | — (usar `--` antes de CODE si empieza por `-`) | evalúa en un subproceso SCI aislado y de solo lectura (`$KIMUN_CODE_MODE_TIMEOUT_MS`, 5 s desde que el subproceso cargó; 64 KiB); devuelve el envelope del worker (`{:ns :result :bytes}`) o `code-mode/timeout` / `code-mode/worker-failed` (3) |
| `pod install` | `--version V` | instala el pod tree-sitter de la release `vV` (defecto: la versión de este kimun) en la caché de usuario `~/.kimun/pods/<versión>/<plataforma>/pod-kimun-treesitter`: baja el bundle de la plataforma (`gh` si está, si no `curl`), lo verifica contra el `SHA256SUMS` de la release y el pod contra el `MANIFEST.edn` del bundle, y extrae solo `lib/pod-kimun-treesitter`; `{:data :path :version :platform :sha256 :asset}`. Es la vía soportada para un proyecto que vendoriza kimun (`08 §4`, `18 §5`) |
| `pod path` | — | qué pod resuelve el lookup y por qué: `{:data :path :source :found? :version :platform :candidates [{:source :path :exists?}] :hint}` (sin pod: `:path nil`, `:found? false` y el `:hint` de instalación; contesta ok igual, es una consulta) |

#### specIR en el SDK (`eval`, MCP, HTTP; sin comando de CLI)

- `(spec-diff TEXTO VISTA NOTACIÓN)`, solo lectura: compara el spec YAML TEXTO con lo que `export-spec` diría hoy de la vista, en las dos direcciones: `{:only-in-spec {:nodes :edges :fields} :only-in-view {…} :changed [{… :field :spec :view}] :same?}`. Los nodos se emparejan por su id de spec y las relaciones por `[desde relación hasta]` (`contains` es una); se compara todo campo escrito en cualquiera de los lados (`on`/`event` y `guard`/`cond` son lo mismo). Un spec recién exportado de la misma vista no difiere. Un spec de otro tipo que el de la notación es `export/unsupported`.
- `(import-spec TEXTO [RUTA])`, solo lectura: convierte un spec `state` o `component` en declaraciones sin escribirlas: `{:ns :view :notation :forms :text :lost}`. `:text` es un archivo de declaración (con su `def-view`): `state` es una máquina `vocab.scxml`; `component`, un término por nodo que el término del spec tiene con `dcterms/hasPart`, más `contains`, las relaciones de sus aristas (su `label`, un `skos/prefLabel` sobre la proposición) y `dcterms/type` para un `kind` distinto de `core`; etiquetas de nodos y estados, título y origen (id del spec y RUTA) son `dcterms`. Los id de un spec valen solo dentro de él: cada estado o nodo se nombra bajo su spec (`puerta.espera`, `tienda.part.Canasto`) y lleva su id en `dcterms/identifier`, que es el que escribe la exportación; dos specs que repiten un id no comparten la cosa, y si son la misma se declara aparte (p. ej. `skos/exactMatch`). Un id inválido o repetido se informa. La vista elige por jerarquía, sin Datalog, así que sirve también fuera de la JVM. `:lost` es lo que no vuelve al exportar `:view` con `:notation`: se calcula cargando el texto en memoria y comparándolo con `spec-diff`. Otro tipo es `export/unsupported`.

#### Aserciones persistidas: `assert!` y `retract!` (K5, 2026-12-14)

Lo que una sesión afirma sobrevive a `reload!` solo si se persiste como **declaración**: `(assert! {:r r :a a :b b} opts)` (o `(assert! r a b opts)`) valida la proposición contra la relación declarada y escribe la forma `(r a b)` —firmada `^{:by … :at … :reason …}`— en el archivo de declaraciones del contexto de la proposición (`kimun/<ruta del contexto>.clj`, creado con `(ns ctx "Propositions asserted from a session with assert! …")` si falta; `:context ctx` o `:to "kimun/….clj"` lo eligen), a través del embudo de actividades K1 (`:op :assert!`; `:by`/`:actor`, `:reason` y `:group` pasan a la actividad). La respuesta es la de `declare-add!` (`:file :form :added :content-hash :activity`) más `:persisted true`, `:id` y `:proposition` (con su `:by`/`:how`/`:reason` tal como la forma los expresa). `reload!` la lee como cualquier declaración; `revert!` de su actividad la quita. Escribir de nuevo una proposición con un `:replaces` que cambia qué está vigente (volver a un valor anterior) agrega la forma; sin eso, repetirla no escribe. Manda el orden en que se evalúan las declaraciones: dentro de un archivo, el de escritura; entre archivos, el orden de los archivos por ruta, no el de escritura, así que un `:replaces` que cruza archivos puede leerse distinto de como lo vio la sesión que lo escribió. `(retract! prop-id opts)` (id con o sin `prop:`) saca la forma que declara la proposición (`declare remove`, embudo K1 con `:op :retract!`) y recarga: la respuesta lleva `:retracted`, `:removed true`, `:file` y `:activity`. Una proposición que vive solo en la sesión (`assert-prop`, `:calculated`) no se puede retractar: `persist/not-persisted` (3), sin escribir nada; sin contexto donde declararla, `persist/no-context` (3). `assert-prop` no cambia: es trabajo de borrador solo en memoria y `reload!` lo descarta — la persistencia es opt-in por `assert!`, nunca el defecto. No hay subcomando CLI ni herramienta MCP dedicadas: `assert!`/`retract!` llegan por las superficies `eval` que ya existen (`kimun eval`, `kimun_eval_write`, `POST /api/eval`), igual que el resto del SDK.

#### El grupo `pod` (2026-12-14)

Lookup determinista del pod, el mismo en todo lector (`kimun.tree-sitter.interface/lookup-pod`): **(a)** `$KIMUN_POD`; **(b)** la caché de usuario `~/.kimun/pods/<versión-kimun>/<plataforma>/pod-kimun-treesitter` (donde instala `pod install`); **(c)** el build de desarrollo del checkout `pods/treesitter/target/release/…`; **(d)** el `lib/` del bundle junto al `bb` en ejecución (`<dir del bb>/../lib/…`; el launcher del bundle lo cubre además vía (a) exportando `KIMUN_POD`). Sin pod, leer Markdown sigue siendo `:markdown/parser-unavailable` (exit 5), ahora con `:looked` (cada candidato con su `:exists?`) y el `:hint` «run `kimun pod install`…» en el mensaje. Errores de `pod install`, tipados como el resto de la CLI (§1): uso ⇒ `:cli/usage` / `:pod/usage` (6); bundle o pod que no verifica ⇒ `:pod/verify-failed` (3); descarga fallida o plataforma sin pod publicado ⇒ `:pod/download-failed` / `:pod/unsupported-platform` (7). Dentro del grupo, `--version V` nombra la release a instalar (el parser lo reescribe a `--pod-version` antes de parsear; el `--version` pelado sigue siendo el de la CLI). El grupo no se reenvía al residente. Desde un `bb` propio (proyecto que vendoriza), la misma operación es `(kimun.tree-sitter.interface/install-pod! {:version "…"})`.

### publications

Una **publicación** es lo que kimun escribe en la base del proyecto (§2) cada vez que lo lee después
de que sus fuentes cambiaron: una transacción con su lote y el commit en que estaba git. Un comando
sobre un proyecto que no cambió no escribe ninguna. El grupo las lee; no escribe archivos del
proyecto. Necesita la base: con `--memory`, `--no-reading` o la base tomada por otro proceso, las
formas del SDK responden `publication/no-database` (7).

La historia **empieza cuando se creó la base**: una base que se aparta y se rehace (otra versión de
esquema, una que no abre) no conserva las publicaciones anteriores. Hay una base por rama de git.

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `publications [list]` | | `{:root :count :publications [{:n :at :commit :batch}]}`, de la más antigua a la más nueva: número de orden desde 1, instante ISO, el commit en que estaba git (`:pub/head`; falta fuera de git) y el lote |
| `publications show PUB` | `[--context C] [--about NAME]` | `{:root :publication :count :statements :contexts}`: lo que el proyecto decía en esa publicación. Cada afirmación es `{:statement :context :sources :declared-at :id}`: la proposición como la escribe una declaración, con las proposiciones que nombra escritas enteras y las partes de archivo como `(at "ruta" …)`; los archivos de los que se leyó; y los lugares `archivo:línea` de las declaraciones que la dicen. `--context` deja las de un contexto; `--about` las que nombran un término, una relación (con o sin su contexto) o un archivo, o que se leyeron de él. Sin opciones salen solo las leídas de archivos del proyecto (`:showing` lo dice) y `:contexts` cuenta todas por contexto |
| `publications diff FROM TO` | `[--context C] [--about NAME]` | `{:root :from :to :files-changed :declarations-changed :appeared :disappeared :changed :summary}`: `:appeared` y `:disappeared` son las afirmaciones que solo dice TO o solo FROM; `:changed`, las que dicen las dos y ganaron o perdieron una fuente o un lugar (`:sources-gained`, `:sources-lost`, `:declared-at-gained`, `:declared-at-lost`; `:sources` es lo de TO; una afirmación que perdió un archivo pierde también el lugar que escribió el lector de ese archivo, cuando la sincronización conoce los lectores: `kimun.graph.db/retract-source-files` con `reads?`); `:files-changed`, los archivos leídos cuyo contenido difiere entre las dos, que es la causa, y `:declarations-changed` si cambiaron las declaraciones de `kimun/`. El commit de la causa es `:commit` de `:to` |

`PUB`, `FROM` y `TO` nombran una publicación por su número de orden, por su lote (entero o su
comienzo) o por el comienzo del commit que vio, desde cuatro caracteres. Un nombre que ninguna tiene
es `publication/unknown` (1) y el mensaje lista las que hay; un commit que vieron varias es
`publication/ambiguous` (2). Las mismas respuestas dan en el SDK `(publications)`,
`(publication PUB {:context C :about NAME})` y `(publication-diff FROM TO {…})`, que están en
`(sdk-catalog)` (categoría `publications`, `kimun help forms publications`) y en `(help)`.

Qué se compara: las proposiciones de las que alguna publicación entre las dos escribió algo salen
de la historia de la base (`database/touched`), y cada una se compara como estaba en una y en otra
(`database/db conn t`); el resultado es el mismo que comparar todas
(`kimun.graph-store.publications-test`). No valida reglas en una publicación pasada ni consulta con
Datalog sobre ella.

Las tres traen `:report`, lo que imprime `--format text`: una fila por publicación o por afirmación
(id abreviado, contexto, archivos de los que se leyó, lugares donde se declara y la afirmación), y
en `diff` un bloque por `appeared`, `disappeared` y `changed` con lo que cambió dicho en palabras.

### stores

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `stores health` | `[--full]` | `{:verdict :status :moved :loose :missing :unreadable}`: `needs-human` si hay anclas `:missing`, `degraded` si alguna `:moved`/`:loose` o algún documento no se pudo leer (`:unreadable` dice cuántos), si no `ok`; lee `(certainty)` y `(anchors)` del proyecto, sin store ni escrituras |
| `stores sense` | `[--once] [--full]` | `{:mode :once :observed-at :certainty :consequences}` y, dentro de un repo git, `:changed` (`{:since :head :dirty :files}` + `:pointer` si hay); solo lectura: `(certainty)` y `(consequences)` del proyecto y git/anclas desde el puntero (`seen.edn`) o HEAD; no abre store ni escribe |
| `stores changed` | `[--since COMMIT]` | solo lectura: git entre COMMIT (o el puntero) y el árbol (`:since :head :dirty :files [{:path :anchors}]`, +`:pointer`); sin `--since` ni puntero es `cli/usage`; no mueve el puntero, fuera de git `git/not-a-repository` |
| `stores seen` | `[--set COMMIT]` | el puntero «miré hasta este commit» en `.kimun/seen.edn` (`{:commit sha}`, escritura atómica): sin `--set` solo lee `{:head :behind}`; con `--set` (COMMIT; `HEAD` vale) lo mueve y responde `{:commit :head :behind}`; ilegible o sha desconocido: `git/bad-pointer` |
| `stores heartbeat` | `[--interval SECONDS] [--beats N] [--full]` | daemon NDJSON: un detector residente en memoria (`tick!`) da la observación de `stores sense` en cada latido; `started`/`beat`/`error`/`stopped` abajo |

#### El latido (`stores heartbeat`)

Contrato del daemon de heartbeat (dueño, 2026-11-14): su **única función es sensar**. Código:
`kimun.command.commands.stores/heartbeat`.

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

### extract · render · validate

El modelo es `--model X.edn | module:Class`, o el primer token posicional.

| comando | opciones | `:data` |
|---|---|---|
| `extract [MODEL]` | `--input FILE`, `-o FILE` | `{:model :payload}` (+`:output` si se escribió) |
| `render [MODEL]` | `--data FILE`, `-o FILE` | Markdown (o `{:model :output}`) |
| `validate [MODEL]` | `--input FILE` \| `--data FILE`, `--mode render-validity\|strict-roundtrip` | `{:ok true :model :mode :errors []}`; no valida ⇒ `validate/invalid` (3) |

Un campo `rev` ausente es `validate/missing` (3), nunca vacío silencioso. Sobre un `--input` que la
proyección `MODEL` lee en el proyecto manda la proyección, como en `fields` y en las escrituras: solo
falta un campo que su forma exige y que no está; una sección vacía es `""`, un valor.

**Preguntar** (`eval`, `sparql`). Lo mal escrito falla diciendo qué estaba mal: una clave que `q` no
tiene (las válidas: `:r :a :b :context :exact :vocab :requires`); un vector no vacío de esos mapas une
por variables (un símbolo que empieza con `?` en `:r`, `:a`, `:b` o `:context`) y contesta una fila
`{:row {?var valor} :propositions [p …]}` por cada ligadura distinta, con las proposiciones que la
sostienen; un atributo Datalog que no existe
(`datalog/unknown-attribute`) y una relación que nadie declara ni usa (`graph/unknown-relation`), los
dos últimos con parecidos. Una relación declarada sin usos existe y responde vacío, y las consultas
que corren los handlers y hooks de `kimun/` no comprueban relaciones. En SPARQL, un nombre tal como lo
muestra una respuesta va entre `<>`:

```sh
kimun sparql 'SELECT ?a ?r ?b WHERE { ?a ?r ?b } LIMIT 5'        # corre en cualquier proyecto
kimun sparql 'SELECT ?b WHERE { <Api> <demo/uses> ?b }'          # con los nombres de una respuesta
```

**Consultas de un paquete.** Un paquete de Anillo 1 entrega sus consultas como vistas declaradas
(`def-view` con `:query`) en su fuente; con el paquete cargado, `(view-data "nombre")` responde las filas
en `:rows`. Así lo hace `wiki/core` (`kimun/packages/wiki/core/`, qué es cada cosa en el docstring de su
`ns`):

```sh
kimun eval --read-only '(:rows (view-data "wiki-unsupported"))'
kimun eval --read-only '(filter (fn [[c _]] (= c "term:b/starter")) (:rows (view-data "wiki-uses-of")))'
```

Los nombres de vista son globales en el proyecto, por eso llevan el prefijo del paquete. `wiki-anchors`
lista todas las anclas de la wiki; las vencidas, como `[cosa ancla estado]`, las da:

```clojure
(vec (for [x (distinct (map first (:rows (view-data "wiki-anchors"))))
           s (:supports (certainty x))
           :when (not= :resolved (:status s))]
       [x (:ref s) (:status s)]))
```

### graph

> **Vivo (2026-12-13):** el grupo `graph` de hoy es `graph data [--relation R] [--kind K] [--limit N]` (con las proposiciones calculadas, como `q` y `sparql`; los análisis no las recorren),
> `graph cycles [--relation R] [--limit N]`, y las consultas por nodo `graph node ID`,
> `graph edges-from NODE`, `graph edges-to NODE`, `graph neighbors NODE [--relation R]` y
> `graph descendants NODE --relation R` (cierre transitivo de una relación, sin repetir un ciclo) y
> `graph parent NODE --relation R` (los nodos que alcanzan NODE en un paso sobre R, el reverso de un
> paso de `descendants`), `graph roots --relation R` (las cimas de R: nodos que alcanzan a otro por R
> y que nadie alcanza por R — un nodo fuera de R no es cima suya y un ciclo cerrado no tiene ninguna) y
> `graph export [-o FILE] [--relation R]` (el grafo entero como node-link portable
> `{"directed" "multigraph" "graph" "nodes" "links"}`, `lib/analysis/io`; con `-o` lo escribe bajo la raíz
> y responde `{:path :nodes :links}`; con `--rdf trig|turtle [--context C]` exporta el proyecto como documento RDF, la forma `(export-rdf {:format :contexts})`: sin `-o` el `:data` es el documento, una cadena, así que `--format text > ARCHIVO` lo deja en un archivo en cualquier parte; con `-o` lo escribe bajo la raíz y responde `{:path :format :contexts? :triples :lost :lines-counted}`), `graph find TEXT [--kind K] [--limit N]` (los nodos cuyo id o etiqueta contiene TEXT, sin distinguir
> mayúsculas, mejor coincidencia primero: etiqueta exacta, prefijo de etiqueta, id exacto, y el resto),
> `graph path FROM TO [--relation R] [--directed]` (`{:from :to :path :length}`, `:path` nil si no hay),
> `graph order [--relation R]` (`{:layers :order}`, ciclo ⇒ `graph/cycle`),
> `graph components [--relation R]` (`{:components :isolated}`) y
> `graph similar ID [--relation R] [--limit N]` (`{:node :similar [{:id :shared}]}`);
> todas leen las declaraciones del proyecto
> (`components/command/src/kimun/command/commands/graph.cljc`): `data` devuelve `{:nodes :edges :stats}` del mismo
> `(graph-data …)` que sirve `GET /api/graph` —nodos `{:id :label :kind :semantics :types}` (`:types` lista todas las clases del nodo: una por `isa` o binding; un nodo `prop:<id>` es `kind: proposition` y trae `vocab.rdf/subject`, `predicate` y `object` de la proposición que reifica), aristas
> `{:id :source :target :relation :context :at}` con `:relation` calificada (`contexto/nombre`) y
> `:stats {:nodes :edges :returned-nodes :returned-edges :relations :kinds}`— y `cycles` devuelve los
> caminos `[[id]]` que cierran un ciclo, sin nombrar la relación. Las consultas por nodo devuelven
> `{:node :count :edges [{:node :relation :context :at :proposition}]}` (`edges-from`, `edges-to`),
> `{:node :out :in}` (`node`),
> `{:node :relation :count :neighbors [{:node :relation :direction}]}` y
> `{:node :relation :count :descendants [id]}`; recorren el grafo entero, no la vista recortada.
> **Nombres que el grafo no tiene:** preguntar por un nodo que no existe (`node`, `edges-from`, `edges-to`,
> `neighbors`, `descendants`, `parent`, `path`, `similar`) es `graph/missing` (1), con hasta 5 parecidos en
> `:similar`; un nodo sin aristas responde 0. `--relation` admite el nombre sin contexto si lo declara uno
> solo (la respuesta lo trae calificado); si lo declaran varios es `graph/ambiguous` (2) con `:candidates`,
> y si ninguno, `graph/unknown-relation` (1). Las funciones SDK `graph-*` reciben los nombres tal cual.

### grep

Búsqueda de contenido sobre los archivos del proyecto, en Clojure puro (sin subproceso `rg`/`grep`): el reemplazo del `rg` que un consumidor hacía por su cuenta. Es la misma operación en las cuatro superficies —SDK `(grep pattern opts)`, CLI, MCP `kimun_grep` y `GET /api/grep`— y no abre sesión ni escribe nada.

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `grep PATTERN` | `[--glob G]…`, `--literal`, `--ignore-case`, `--context N`, `--limit N` | `{:matches [{:path :line :column :text :before […] :after […]}] :files-searched n :truncated bool :root r :globs [g…] :sources {nombre ruta…} :skipped {:by-glob n :binary m} :git-ignored :not-searched}`: `PATTERN` es una regex salvo `--literal` (cadena fija); `--glob` (repetible) filtra por los globs de kimun (`*`/`?` en un segmento, `**`, `[…]`, `{a,b}`); `--context N` trae N líneas antes/después de cada coincidencia (recortadas en los bordes del archivo); `--limit N` corta las coincidencias y `:truncated true` lo dice. La lista de archivos es la del proyecto (git: `ls-files` con `--cached --others --exclude-standard`, o el recorrido si no hay repo; nunca `.git`/`.kimun`), los binarios (byte NUL) se saltan y el orden es determinista (ruta, línea; columna 1-based de la primera coincidencia de la línea). Además de los resultados, la respuesta dice el alcance: `:root` desde dónde se buscó, `:globs` los aplicados, `:sources` las carpetas declaradas de `:sources` que existen (cuyos archivos `@nombre/…` entran en la lista), `:skipped` cuántos archivos de la lista quedaron fuera de los globs (`:by-glob`) y cuántos de los que calzaban eran binarios (`:binary`); los ignorados por git no se cuentan porque no se miran (`:git-ignored :not-searched`). Regex malformada u opción inválida ⇒ `cli/usage` (6) |

### fields

Campos de un documento que tiene una `(def-projection …)` en el proyecto (`DOC` es su ruta
relativa a la raíz, p. ej. `docs/a.md`); sin store, la sesión se abre en memoria y de solo
lectura para `get`.

| subcomando | opciones | notas |
|---|---|---|
| `fields get DOC CAMPO` | — | lee el campo con su proyección; data `{:doc :projection :model :field :path :value}` (alias `show`); un documento sin proyección o un campo ausente son `docs/missing` / `fields/missing` |
| `fields set DOC CAMPO VALOR` | — | escribe el valor a través de `(write-projection!)`. Cómo se lee VALOR lo decide el tipo del campo: en un campo de texto (uno solo, sin `sh:in` ni `sh:class`, `xsd:string` o sin tipo) es literal (`null`, `~`, `#` o saltos de línea incluidos), salvo que entero sea un string JSON entre comillas dobles (`""` lo vacía); en los demás es JSON o YAML, y un comentario YAML se rechaza. Un VALOR que empieza con guion va después de `--`. El texto se guarda tal cual, o falla con `projection/field-unlocated` sin escribir (espacios al borde, un título de varias líneas, un encabezado que cortaría la sección); `:value` es lo que quedó guardado. Un documento CRLF conserva sus fines de línea. `create` y `update` son alias del mismo comando. Sobre un documento que existe edita solo el tramo del campo (clave del frontmatter, `# título` o sección `## T`): el resto queda byte por byte igual. El mismo valor no escribe (`:written false`); si el tramo no se ubica sin duda (clave repetida, comentario en sus líneas, sección con más que el valor) falla con `projection/field-unlocated` sin escribir. Solo un documento nuevo se renderiza desde la plantilla. La edición por tramos vale igual para las escrituras de campos de la web y del SDK, que reciben el valor ya tipado. Por cualquier cara, editar un archivo cuyos bytes no son UTF-8 válido falla con `author/not-utf8` sin escribir |
| `history list` | `[--group G] [--actor A] [--path P] [--since ISO]` | las actividades de procedencia que registra cada escritura (`refs/kimun/activities`, o `.kimun/activities/` sin git; nunca en el árbol de trabajo), de la más antigua a la más nueva: `{:root :count :activities [{:id :actor :op :at :reason? :group? :reverts? :entries [{:path :before :after :created-dirs}]}]}` con `:before`/`:after` `{:sha256 :git-blob}` o `:absent` |
| `history show ID` | `ID` | una actividad por id (`write/not-found`, exit 1, si no existe) |
| `history revert` | `ID \| --group G [--actor A] [--reason R]` | revierte LIFO validando primero cada `:after` contra el disco: si algo cambió, `write/conflict` (exit 4) con un diff unificado por archivo y no escribe nada; si ya estaba revertida, responde ok con `:status :already-reverted` y `:reverted []`. `:data` es `{:root :status :reverted :already-reverted :activity}`, igual en CLI, MCP y HTTP. La reversión es en sí una actividad con `:reverts` |
| `edit FILE` | `--edits EDN` \| `-f FILE` (uno de los dos), `--expected-hash H` (obligatorio), `[--actor A] [--reason R] [--group G]` | aplica reemplazos exactos `[{:old s :new s :replace-all? bool}]` a un archivo existente sobre una sola foto del contenido, vía el SDK `edit-file!` (K3): cada `:old` debe aparecer exactamente una vez (salvo `:replace-all?` en la edición), sin solapes; si el exacto falla van los respaldos —líneas recortadas, espacios normalizados, indentación flexible, comillas tipográficas a ASCII—, cada uno aún único y rechazado si abarca más del doble de líneas que `:old`; `:data` trae `:matchers` (el respaldo que usó cada edición), `:replacements`, `:diff` y `:activity` (queda registrado y `history revert` lo deshace). Sin hash o hash viejo ⇒ no escribe nada (`cli/usage` / `authoring/conflict`, exit 4); errores de edición tipados `edit/missing` (1), `edit/ambiguous` (2), `edit/overlap`, `edit/span-too-large`, `edit/invalid` (3), siempre nombrando el índice |

Toda escritura anota qué va a cambiar antes de tocar el primer archivo (en `<git-dir>/kimun-pending/`,
o `.kimun/activities/pending/` sin git). Si el proceso muere a medias, la siguiente escritura o lectura del
registro deja la actividad de los archivos que sí cambiaron, que `history revert` deshace, y borra
las copias a medio escribir; una reversión interrumpida se termina.


### Páginas de wiki en Markdown (`wiki/docs`)

El paquete `kimun/packages/wiki/docs` (sobre `wiki/core`) da una proyección por clase de página,
`DecisionDoc`, `RuleDoc`, `QuestionDoc` y `GuideDoc`; sus claves de frontmatter y relaciones están en
`src/wiki/docs.clj` (`kimun models show DecisionDoc`). No fija rutas: el proyecto lo monta en
`kimun.lock.edn` junto a `wiki/core` y declara qué archivos son de qué clase con `isa`. Las formas
juzgan cada archivo que calza con el patrón, tenga o no proyección, y nunca el patrón:

```clojure
(ns panaderia
  (:require [vocab.rdf :as rdf] [vocab.dcterms :as dcterms] [wiki.core :as wiki]))

(isa (files "decisiones/*.md") wiki/Decision)
(isa (files "reglas/*.md") wiki/Rule)

(rdf/type panaderia/horneado wiki/Context)
;; sobre una página: lo que ella no dice
(wiki/uses (at "decisiones/masa-madre.md") panaderia/masa)
;; una página que no calza con la plantilla se ancla sin tocarla
(rdf/type (at "decisiones/horno.md") wiki/Decision)
```

```markdown
---
id: panaderia/masa-madre
status: current
context: panaderia/horneado
decided_by: panaderia/nora
date: 2026-01-05
source: acta de enero
---

# Mantener una masa madre
```

- Lo que dice la página entra `:observed` sobre `(at "ruta")`; el texto bajo el título es prosa de la
  página y ninguna proyección lo lee ni lo escribe. El `id` nombra la cosa:
  `(prov/specializationOf (at "ruta") id)`. Una página cita a otra (`replaced_by`, `closed_by`) por su
  `id`; en `kimun/*.clj` se la cita por `(at "ruta")`. Si ninguna página tiene ese `id`, la cita queda
  como texto y `(view-data "wiki-docs-dangling")` la muestra.
- Lo declarado vive en `kimun/*.clj`, sobre `(at "ruta")` o sobre la cosa. Si la página se mueve,
  `declare anchors` muestra el ancla perdida. `(view-data "wiki-missing")` mira la página: un campo que
  la página no dice se declara sobre `(at "ruta")`, no sobre la cosa.
- `(view-data "wiki-docs-clash")` da los campos en que página y declaración dicen cosas distintas, con
  las dos; las dos proposiciones quedan.
- `fields get|set` lee y edita un campo sin tocar el resto, y `(write-projection! "ruta.md" {…} {…})`
  escribe una página que no existe con los campos que se le den, tomados del grafo.
- No se expresan en la página `wiki/uses`, `rdfs/comment` (por qué se reemplazó) ni
  `wiki/verifiedBy` (un ancla): se declaran.

### declare

| subcomando | opciones | `:data` |
|---|---|---|
| `declare read` | `[FILE…]` (rutas relativas al cwd; sin ellas, los `*.clj` bajo `kimun/` del cwd, recursivo y por ruta; sin carpeta o vacía, respuesta vacía y `:ok true`; sin store), `--declared-only` | `{:files [{:file :context :relations :propositions :readings}] :summary {:files :relations :propositions} :readings [{:pattern :at :context :matched :propositions :errors}] :read-propositions [p…] :reading-errors [{:path :pattern :at :type :message}]}`; el resumen suma `:readings :read-propositions :reading-errors :documents-read :documents-failed` (cuentas; los documentos son los archivos distintos que alcanzan los lectores, fallidos los que algún lector no pudo leer) solo si el proyecto declara lectores. Con `(reading (files PATRÓN) LECTOR)` (`diseno-leer.md`) los archivos del proyecto que calzan con PATRÓN (la lista de git, si no el recorrido; nunca los generados ni los de `kimun/`) se leen cada vez que se pregunta: el lector recibe `doc` `{:path :front :sections :text}` (y `:ids`, `{ruta id}` de los documentos del proyecto que declaran `id`, si la lectura se registró con `:ids`: `(reading (files PATRÓN) LECTOR :ids)`) y las proposiciones que declara salen en `:read-propositions` con `:source {:path}` y `:sources`; la misma proposición declarada a mano y leída es una (conserva su `:at`). Un lector que falla en un archivo (lanza, tarda más del límite, emite algo inválido, el archivo no se lee) no tumba a los demás: su fila va en `:reading-errors` y ese par no aporta nada; `--declared-only` no corre lectores. `terms`, `about`, `anchors` y el `ask` de `generate` ven declaradas y leídas juntas y traen `:reading-errors` solo si los hubo. Un `(reading …)` mal formado es `declare/bad-reading` (3). Evalúa los archivos como **un conjunto** (Clojure aislado en `sci`, `docs/v2/drafts/diseno-evaluar.md`): un contexto puede traer relaciones y funciones públicas (`defn`/`fn`, no otros `def`) de otro del mismo conjunto con `(ns b (:require [a :refer [isa helper]] [c :as c]))`, evaluados en orden de dependencias; `:r` es `"contexto-que-la-define/nombre"` y muestra las proposiciones `{:r :a :b :context :at {:file :line} :id}` (`:r` y `:context` cadenas; `:a` y `:b` nodos etiquetados, iguales en JSON y EDN: `{:term "x"}`, `{:proposition id}`, `{:anchor …}`, `{:files …}` o un literal escalar; un vector o mapa como argumento es `declare/bad-node`); no escribe nada. Archivo ausente ⇒ `declare/missing` (1); un archivo que no evalúa ⇒ `declare/*` (3, p. ej. `declare/relation-redefined`, y del conjunto `declare/unknown-context`, `declare/duplicate-context`, `declare/require-cycle`, `declare/unknown-relation`, `declare/relation-conflict`; también `declare/reserved-context` para un `ns` como `clojure.core`, `user` o `kimun.declare.*`, `declare/bad-locator` si un `(at …)` está mal formado y `declare/timeout` si un archivo tarda más del límite: 10 s por archivo, o `$KIMUN_DECLARE_TIMEOUT_MS`) con `:file` y `:line`. Con FILE bajo `kimun/`, los contextos que requieren y que ningún FILE define se buscan en el resto de `kimun/` y se cargan como dependencias; la respuesta los lista en `:required [rutas]` (solo si hubo; también en `anchors`, `terms` y `about`) y `:files` solo trae los FILE nombrados |
| `declare anchors` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`), `--since COMMIT`; sin store | `{:files :anchors [{:proposition :role :r :other :anchor {:path :locator} :kind :declared-at {:file :line} :status :candidates :opened :hash? :before? :reason? :why?}] :summary {:files :anchors :opened :by-status} :since :pointer :head}`. Evalúa los archivos y, para cada `(at …)` usado como `:a` o `:b`, lo resuelve contra los archivos del proyecto (el cwd) con las lenguas de `kimun.languages.interface.languages` (las formas las documenta `kimun.anchoring.interface.declared`): `(at "r")` es el archivo entero, de cualquier tipo; en Markdown, `(at "r" [TÍTULOS])` una sección (`"T"` o `["T" K]`, K 1-based), `(at "r" [TÍTULOS] {:type T :n N})` un bloque (`N` 1-based) y `(at "r" [TÍTULOS] {:type T :n N} [S E])` un rango de grafemas del texto del bloque (fin excluido), con `kimun.markdown.interface.anchors`; en `.clj`/`.cljc`, un selector de un solo par `(at "r" {:defn "nombre"})` (también `:def`, `:ns`, `:docstring` y `:ns-docstring`) de un elemento de nivel superior, sin formas descartadas, citadas, condicionales de lector ni anidadas, con rango de líneas y huella canónica de la forma, con `kimun.clojure.interface`; en Python/JS/TS/TSX/SQL, `(at "r" {:symbol "Foo.bar"})` o `{:docstring "Foo.bar"}` con `kimun.code.interface`. Un localizador interno sobre un archivo que ninguna lengua acepta queda `:unsupported` (el archivo entero se puede anclar igual). Sin comparación (`:since` nil): `:resolved \| :unresolved \| :file-missing`; un `:unresolved` de un localizador de bloque de Markdown trae `:why` y `:candidates` con los bloques de otro tipo que hay en esa sección (p. ej. el `:opaque` en que lee un párrafo con `[[enlace]]`), sin renumerar nada. Con `--since`, o con el puntero válido de `.kimun/seen.edn` en el cwd (`:pointer`), git dice qué archivos cambiaron y solo esos se abren: `:anchored \| :mutated \| :ambiguous \| :missing` (con `:candidates`, sin elegir) o `:unknown` con `:reason`; un archivo no cambiado sale `:anchored` con `:opened false`. Un localizador interno de Markdown sobre un archivo que no es `.md` es `:unsupported`; en `.clj`/`.cljc` solo se acepta `{:defn "nombre"}` (con una clave y nombre no vacío). Dos definiciones del mismo nombre dejan el ancla `:ambiguous` con todas como candidatas, sin elegir; mover la definición conserva la huella y sale `:anchored`, editar el cuerpo sale `:mutated` y borrarla bajo `--since`, `:missing`. Localizador mal formado ⇒ `declare/bad-locator` (3) con `:file` y `:line`; errores `git/*` como `stores changed`; no escribe nada. `:lines-counted` dice cómo cuentan las `:lines` de sus filas: posiciones entre líneas desde 0, la segunda donde empieza la línea siguiente (`[6 7]` es la séptima línea), que no es como las cuenta un respaldo |
| `declare add` | `--to ARCHIVO`, `--context NOMBRE`, `--require NS` (repetible), `--by NOMBRE`, `--entry NOMBRE` (autor de la forma: `$KIMUN_AUTHOR`, `git config user.name` o `kimun-<entry>`), `'FORMA'` | agrega el texto de FORMA (exactamente una forma, leída con el lector; varias o ninguna es `cli/usage`; en una línea nueva al final) a un archivo de declaración; con `--context` y sin el archivo, lo crea con su `(ns NOMBRE)` y un `:require` por cada `--require` (`vocab.X` con el alias `X`; con el archivo ya creado, `cli/usage`); si el archivo existe y `--context` no es su `ns`, `cli/usage`; sin archivo ni `--context`, `cli/usage`. Antes de escribir evalúa en memoria el conjunto con la forma (el proyecto `kimun/` si ARCHIVO cuelga de él, si no ese archivo solo): si no evalúa devuelve el error `declare/*` y no escribe; si la forma no aporta proposición ni relación nuevas, `:added false` con `:reason` y no escribe (salvo que repita una proposición con un `:replaces` que cambia qué está vigente: se escribe). Escritura atómica (temporal + renombrado) y solo de ese archivo: una de las dos escrituras del grupo. Data `{:file :added :propositions [las nuevas] :relations [nombres nuevos]}` |
| `declare remove` | `--to ARCHIVO`, `'FORMA'` | saca del archivo la forma de nivel superior que coincide con FORMA (la última coincidencia estructural, ignorando la metadatos de firma `^{:by … :at …}`) y deja el resto del texto; git guarda la historia (no hay forma de retractación). Antes de escribir evalúa el proyecto sin esa forma: si no evalúa devuelve el error `declare/*` y no escribe. Sin coincidencia, `:removed false` con `:reason` y no escribe. Escritura atómica y solo de ese archivo. Data `{:root :file :removed :propositions [las que se van] :relations [las que se van] :declarations [las que se van]}`; `declare/missing` si el archivo no existe, `cli/usage` si FORMA está vacía o hay más de una, o falta `--to` |
| `declare terms` | `[FILE…]` (como `declare read`: sin archivos, el proyecto `kimun/`; sin store) | `{:root :terms [{:term :count :ancestors :implicit}] :files :summary {:terms :implicit}}`. Todos los términos `{:term}` de las proposiciones, ordenados, con cuántas proposiciones los nombran y sus ancestros por puntos (`UI.view.dashboard` → `UI.view`, `UI`); un ancestro que nadie escribió sale con `:count` 0 e `:implicit true`. No interpreta el nombre de ninguna relación; no escribe nada |
| `declare about` | `TÉRMINO [FILE…] [--exact]`, `--path RUTA [FILE…]` o `--proposition ID [FILE…]` (RUTA relativa al cwd y traducida a la raíz, fuera de ella es `cli/usage`, nunca se abre; `--exact` solo con término); sin store | Con término: `{:root :term :exact :levels 1 :results [{:via :term :proposition :side :matched :other}…{:via :proposition :proposition :side :about :other}] :files :summary}`. Las proposiciones donde el término aparece como `:a` o `:b` (por defecto también los más específicos: `UI.view` incluye `UI.view.dashboard`; `--exact` no), con el lado y lo que hay al otro; después, un solo nivel, las proposiciones que tienen como término a una ya incluida (`:via :proposition`). Con `--path`: `{:root :path :results [{:via :anchor\|:files :proposition :side :other :locator?\|:pattern?}] :files :summary}`: las proposiciones con un `(at …)` sobre esa ruta y las con un `(files patrón)` que la cubre (`*` y `?` dentro de un segmento, `**` entre segmentos, `[abc]`/`[a-z]` un carácter del conjunto —nunca `/`— y `{a,b}` cualquiera de sus alternativas); varias clases por varios patrones dan varias filas. `--path` es la opción compartida con `docs create`. Sin `--path` ni término ⇒ `cli/usage`; no escribe nada. Con `--path`, además de `:anchor`, `:generated`, `:files` y `:source`, `:via :term` es un término (o texto) que es esa misma ruta; una proposición no se repite como `:term` ni `:source` si ya alcanza el archivo, y sin filas el envelope lo avisa en `:warnings`. **El respaldo hasta la fuente.** Sin FILE, `--path` y `--proposition` contestan además `:backing`, la forma `(backing {:path RUTA})` o `(backing {:node "prop:ID"})` evaluada en una sesión de solo lectura en memoria, con las publicaciones leídas de la base que el proyecto ya tiene (`kimun.project-session.interface/statement-history`; `declare about` no crea la base ni publica, así que la última publicación es la última vez que `eval` o `publications` leyeron el proyecto): una fila por ancla `{:of :file :part :lines :text :status :since :ref :proposition :declared-at}`: el nodo respaldado, el archivo y la parte (`[]` es el archivo entero), la primera y la última línea contadas desde 1 (`declare anchors` cuenta desde 0 y deja fuera la última), el texto de esas líneas hoy (cortado a 2000 caracteres con `:text-cut true`), el estado como en `certainty`, y `:since`, la publicación (`{:n :at :commit :batch}`) desde la que el proyecto lo dice sin interrupción: la primera vez que kimun lo leyó así y el commit en que estaba git. `--proposition` suma `:certainty`, la forma `(certainty "prop:ID")`: una proposición que el proyecto ya no dice no tiene filas y su `:certainty` es `{:state :not-said :statement :said-since :last-said :stopped-at :history}` (`:stopped-at` es la primera publicación que ya no la dijo; `:history`, una entrada por publicación en que empezó, dejó de decirse o cambió de archivos), o `{:state :never-said}` si ninguna publicación de la base la dijo. Que no se diga es que ninguna fuente la respalda hoy, no que sea falsa. Sin base (o en `eval --memory`) no hay `:since` y la historia es `:unavailable`; si los archivos cambiaron después de la última publicación y esa todavía la dice, `:stopped-at` es `:unpublished`. En `eval`, `(certainty REF)` da `:since` y `:said-since` solo para una proposición (`prop:ID`); para un término, `(backing {:node REF})`. **Lo que se suma para leerla.** `ID` puede ser el comienzo del id (seis caracteres o más) de una sola proposición, de las de hoy o de las que alguna publicación dijo (`project-session/statement-ids`); varias es `proposition/ambiguous` (2) con los candidatos en `:ids`, menos de seis caracteres es `proposition/short-id` (3) y `:proposition` contesta el id entero. La regla es una sola, `kimun.proposition.core/whole-id`, y vale igual en `declare without --proposition` y en las formas de `eval` que reciben `prop:ID` (`certainty`, `backing`, `backing-without`, `consequences`, `operational-value`, `retract!`, `correct!`): el id de 12 caracteres que muestra un texto nombra la misma proposición en todas, y `:never-said` solo se contesta de un id que ni la sesión ni una publicación tienen. `:lines-counted` dice cómo se cuentan las líneas (desde 1, la última incluida), y `:report` es la respuesta en texto. De una proposición que ya no se dice, `:last-backing {:publication :backing}` es lo que la respaldaba en la última publicación que la dijo: una fila por ancla con la parte, las líneas y el texto del archivo como estaba en el commit de esa publicación (`git show`, nunca el archivo de hoy; sin commit la fila solo trae archivo y parte, `:status :missing`); en `eval`, `(backing {:node "prop:ID" :publication PUB})` **Las propiedades.** Con término y con `--proposition`, además `:properties` (ver «Indexar un hecho»): de una proposición, `{:brought [fila] :written [fila] :shortened [fila]}`. `:brought` es lo que trae por cómo fue dicha, leído de sus campos y escrito por nadie, cada fila `{:property :value}`: `context` (su contexto de origen), `how`, `reader` (el `(reading …)` que la leyó) o `by` (quien la firmó, si fue declarada), `declared-at` (con `:lines`), `source` (con `:parts`, las partes de ese archivo que la respaldan, `{:part :lines :since}`), `source-language` (el lenguaje de la fuente, deducido del tipo de archivo, con `:from`) y `said-since` (con `:publication`: el cuándo es la publicación en que kimun la vio; sin base no sale). `:written` es lo que alguien escribió sobre ella, una fila por proposición cuyo `:a` es ella: `{:property RELACIÓN :value :node :by :declared-at {:file :line} :context :id :since}`; `:by` nil es una forma que nadie firmó. Las que la tienen como `:b` (las que la unen a su fuente) no son propiedades suyas. `:shortened` son las que nombran el comienzo de su id: en un archivo de declaraciones el id va entero, así que no son propiedades de nadie y se muestran aparte. De un nombre, `{:written …}` y, si hay proposiciones escritas bajo él, `:origin {:statements :files}`. Nada de esto se lee al juzgar |
| `declare sharing` | `NOMBRE=VALOR…` (uno o más; ninguno es `cli/usage`); sin store | `{:root :properties [{:property :value}] :results [proposición] :statements [fila] :summary {:results} :report}`. Las proposiciones del proyecto que tienen TODAS esas propiedades: un contexto son las propiedades que comparte una serie de hechos. NOMBRE es una de las que una proposición trae (`context`, `how`, `by`, `reader`, `declared-at`, `source`, `source-language`, `said-since`) o una relación escrita sobre ella (`vocab.dcterms/subject`; la de un vocabulario que kimun trae admite omitir `vocab.`, y `:properties` contesta el nombre como se leyó); otro nombre es `cli/usage`. Una proposición como valor es su id o su comienzo; `declared-at` recibe el archivo o `archivo:línea`; `said-since=N` es el número de una publicación y se contesta con la base que el proyecto ya tiene (sin ella, ninguna, con un aviso). Solo cuenta lo escrito sobre la proposición misma: lo dicho del nombre de su contexto no se le traslada. Lee y cuenta (`kimun.proposition.properties/sharing`): no escribe, no corre ninguna regla y no dice si algo se sostiene |
| `declare without` | `--path RUTA` (relativa a la raíz), `[--part EDN]` (la `:part` que muestra una respuesta), `[--proposition ID]` (un solo hecho, por su id o su comienzo); sin store | `{:root :source {:path :part?} :proposition? :summary {:backed-by-it :still-backed :without-backing} :facts [{:of :statement :context :answer :state-now :state-without :silenced [fila] :remaining [fila]}] :counted :lines-counted :report}`. Si esa fuente dejara de decirlo: por cada nodo que respalda, `:answer` es `:still-backed` cuando queda un respaldo de otra fuente (`:remaining`, filas como las de `:backing`) o `:without-backing` cuando no queda ninguno; `:silenced` son los respaldos que hoy da esa fuente, y `:state-now` y `:state-without` la certeza con todos y con los que quedan. Es una cuenta sobre los respaldos que kimun ya conoce (`kimun.support.support/without` sobre las filas de `(backing)`): no relee nada, no escribe, no corre ninguna regla, no dice si una afirmación es verdadera o se aceptaría y no prueba una afirmación nueva. Un archivo que no respalda nada contesta `:facts []`; sin `--path`, o con una `--part` que no es un vector, `cli/usage`. En `eval`: `(backing-without {:path RUTA :part LOCALIZADOR :node REF})` |
| `declare members` | `'PATRÓN'` relativo a la raíz (un solo argumento, más es `cli/usage`; sin store; no lee declaraciones) | `{:root :pattern :members [ruta…] :files-from :git\|:walk :summary {:members}}`. Las rutas del proyecto que calzan con el patrón, expandidas ahora y nunca guardadas. La lista del proyecto sale de git (`ls-files --cached --others --exclude-standard`, los que existen) cuando el cwd es un repositorio, y del recorrido del directorio (sin `.git` ni `.kimun`) si no; `:files-from` lo dice. No escribe nada |
| `declare generate` | `[--check]`; sin FILE (trabaja sobre el proyecto `kimun/`; un FILE es `cli/usage`); sin store | `{:root :check :files [{:path :status :bytes :declared-at {:file :line}}] :summary {:files :created :updated :unchanged}}` (más `:orphans [rutas]` cuando las hay). Corre las recetas de cada `(generated RUTA RECETA)` de las declaraciones (`diseno-generar.md`) y escribe cada archivo (escritura atómica, crea directorios; dos corridas seguidas dan los mismos bytes). Solo escribe rutas declaradas, dentro de la raíz, nunca bajo `kimun/`, `.git/` ni `.kimun/` ni a través de un enlace simbólico que salga de la raíz o entre en esos lugares (`declare/bad-generated`, sin escribir nada). Se corren todas las recetas antes de escribir: si una falla (`declare/bad-recipe` si no devuelve cadena, `declare/recipe` si lanza, `declare/timeout`) o una ruta se rechaza, no se escribe ninguno. Un archivo generado cuya receta desapareció es `:status :orphan` (se detecta por `.kimun/generated-manifest.edn` y, sin store, por las declaraciones de `git HEAD`; nunca se borra solo) y se lista en `:orphans`. Con `--check` no escribe y `:status` es `:missing\|:differs\|:same\|:orphan` (`:summary` con esas claves); si alguno no es `:same` la respuesta es el fallo `declare/generated-differs` (exit 3, como `include/drift`) con los mismos datos. `declare about --path RUTA` de un archivo generado incluye una fila `:via :generated`; de un archivo leído, filas `{:via :source :proposition p}` con lo que ese archivo dice |
| `declare preview` | `[PATH…]` (relativos al cwd y normalizados a la raíz; sin PATH, todas las recetas declaradas) | `{:root :files [{:path :text :bytes :declared-at {:file :line} :projection}] :summary {:files :bytes}}`; cada fila lleva además `:blocks` si la receta devolvió bloques, y la respuesta `:reading-errors` si algún lector falló. Corre las recetas en memoria (no escribe nada, no valida el destino como `generate`) y valida antes las rutas seleccionadas (`declare/bad-generated`); un PATH vacío es `cli/usage` |

**Indexar un hecho** (JP, 2026-12-29: un contexto son «propiedades compartidas sobre una serie de hechos», de qué se habla y cómo se dice, y lo ideal es que un hecho venga indexado al escribirse). Una propiedad de un hecho es otra proposición, cuyo `:a` es ese hecho (`prop:ID`, con el id entero en el archivo) o el nombre de un contexto: tiene su autor (`declare add --by NOMBRE` la firma) y su lugar, se puede retirar sola y no cambia ningún identificador. Cada una se escribe con la relación del vocabulario que kimun ya trae, y con la de `vocab.kimun`, el vocabulario propio (`resources/kimun/vocab/kimun.clj`, cada relación con su etiqueta y su comentario), solo donde ninguno la tiene:

| Qué se dice | Forma | Vocabulario |
|---|---|---|
| de qué habla | `(dcterms/subject prop:ID TEMA)` | `vocab.dcterms` |
| en qué idioma está | `(dcterms/language prop:ID "es")` | `vocab.dcterms` |
| por qué canal llegó | `(kimun/channel prop:ID CANAL)` | `vocab.kimun` |
| está deprecado | `(owl/deprecated prop:ID true)` | `vocab.owl` |
| vale hasta una fecha | `(prov/invalidatedAtTime prop:ID #xsd/dateTime "…")` | `vocab.prov` |
| fue sobreescrito por otro | `(dcterms/isReplacedBy prop:ID prop:NUEVO)` | `vocab.dcterms` |
| vale mientras otro se diga | `(kimun/validWhile prop:ID prop:OTRO)` | `vocab.kimun` |
| es parte de (entre nombres de contextos) | `(skos/broader qa despliegue)` | `vocab.skos` |
| pesa más que, al resolver un choque | `(kimun/outweighs ESTO AQUELLO)` | `vocab.kimun` |
| la regla no admite excepción | `(kimun/absolute prop:REGLA true)` | `vocab.kimun` |

El lenguaje de la fuente (Markdown, YAML…) no se escribe: kimun lo deduce del tipo de archivo. Cuándo se dijo tampoco: es la publicación en que kimun lo vio (`said-since`); una fecha escrita a mano no es el cuándo. `declare about --proposition ID` contesta todas las propiedades de un hecho, separando las que trae de las escritas; `declare about NOMBRE`, lo dicho sobre un contexto; `declare sharing`, los hechos que comparten un conjunto. Al juzgar se leen las cuatro de vigencia (abajo); las otras todavía no, y una regla se sigue juzgando con los hechos de todos los contextos, hablen de lo que hablen (`bases/cli/test/kimun/cli/index_test.cljc`). `declare add` escribe entero el id de un `prop:` dado por su comienzo (seis caracteres o más) cuando nombra una sola proposición de las que el proyecto dice hoy, y lo informa en `:expanded [{:given :id}]`; si no nombra ninguna (`proposition/names-none`), nombra varias (`proposition/ambiguous`) o es más corto (`proposition/short-id`), no escribe nada.

**La vigencia** (JP, 2026-12-29: «la fecha debería permitir indexar contextos: esta regla está deprecada, o fue válida cuando usábamos tal librería que ahora reemplazamos, o es válida hasta tal fecha, o fue sobreescrita por esta regla nueva»). Un hecho o una regla que no está vigente en la fecha de la consulta no se borra ni es falso: se sigue diciendo, con su fuente y su historia, y deja de contar al juzgar. La lectura está en un solo lugar, `kimun.proposition.validity`, que es puro: recibe las proposiciones, la fecha y lo que dicen las publicaciones.

| Propiedad escrita sobre el hecho | Deja de estar vigente |
|---|---|
| `(owl/deprecated prop:ID true)` | desde la publicación en que kimun vio esa propiedad |
| `(prov/invalidatedAtTime prop:ID FECHA)` | cuando la fecha de la consulta llega a FECHA, se haya escrito cuando se haya escrito: es una propiedad del hecho, no su cuándo |
| `(dcterms/isReplacedBy prop:ID prop:NUEVO)` | desde la publicación en que kimun vio esa propiedad y mientras el nuevo esté vigente; si el nuevo cae, el viejo vuelve |
| `(kimun/validWhile prop:ID prop:OTRO)` | cuando el otro no está vigente o no se dice |

- **Qué deja de contar.** Antes de mandar los grafos al motor (`kimun.shacl.core/in-force`) se sacan de los datos y de las formas las proposiciones no vigentes. Una regla es la proposición que dice `(rdf/type NOMBRE sh/NodeShape)`: si no está vigente, la regla no juzga. Vale para `check`, `check NOMBRE`, `(validate-shapes)`, `(operational-value)` y los guardas que juzgan una escritura. Qué contextos entran no cambia: todos, menos lo no vigente.
- **Nada sale en silencio.** Cuando algo quedó fuera, o se pidió una fecha, la respuesta trae `:not-in-force {:as-of :at :count :rules [fila] :statements [fila] :not-yet-said {:count :ids} :unread [fila]}`. Cada fila es `{:id :rule? :statement :why :because}`: `:why` es `{:reason :property :value :by :declared-at :id :since}` (la propiedad, quién la escribió, dónde, el id de la proposición que la escribe y la publicación desde la que se dice) y `:because` lo mismo en una frase. `:reason` es `:deprecated`, `:valid-until` (con `:until`), `:replaced-by` (con `:replaced-by`), `:valid-while` (con `:while` y `:because`) o `:not-yet-said`. Sin ninguna propiedad de vigencia escrita y sin fecha, la clave no está y toda respuesta es la de antes. En texto, `check` lo dice bajo «rules» y `check NOMBRE` contesta un informe (`:report`) con una fila por hecho.
- **Un hecho no vigente se sigue contestando, marcado.** `(q …)` le agrega `:not-in-force` con su porqué; `declare about` y `declare sharing` traen `:not-in-force` con las proposiciones de la respuesta que no están vigentes y, en texto, una columna `in force`; `about --proposition` dice `in force    no: …`. `(operational-value)` de un hecho no vigente contesta `:value :not-in-force` (no se juzga; no es `:false`), y de uno vigente trae en `:rules-not-in-force` las reglas de su contexto que no juzgaron. `(not-in-force)` contesta todas.
- **La fecha: «como estaba en».** `--as-of FECHA` en `check`, `check NOMBRE`, `declare about` y `declare sharing`; `{:as-of "FECHA"}` en `(validate-shapes)`, `(operational-value id …)`, `(not-in-force)` y `(q …)`. FECHA es un día (`2026-06-01`, entero y en UTC) o un instante (`2026-06-01T12:00:00Z`); sin ella, hoy. «Cuándo se dijo» es siempre la publicación en que kimun lo vio: una proposición que kimun vio después de la fecha pedida no cuenta en esa fecha (`:not-yet-said`), y por eso una fecha pasada necesita la base de publicaciones (`publication/no-database`, salida 7, sin ella). Se juzga lo que el proyecto dice **hoy** con la vigencia de esa fecha: lo que decía entonces y ya no dice no vuelve (`kimun publications show`). Una fecha que no es fecha es `cli/usage`.
- **Lo escrito y no leído se dice.** `:unread` trae las propiedades de vigencia que no cuentan, cada una con su `:why`: escritas sobre un nombre en vez de sobre una proposición (y, si el nombre es de una regla, cuál es su proposición), sobre un id que el proyecto no dice, con una fecha que no es fecha, o un «sobreescrito por» que no nombra una proposición dicha.
- **Lo que no está.** Una propiedad cuenta solo mientras la proposición que la escribe esté vigente (deprecar una deprecación devuelve el hecho); un ciclo de propiedades no saca a nadie donde se cierra. Las reglas de `def-type` no son proposiciones y no tienen vigencia. Juzgar por contexto, lo que pesa más y lo absoluto son cortes siguientes (`docs/v2/drafts/diseno-contexto-como-propiedades.md` §8). Pruebas: `components/proposition/test/kimun/proposition/validity_test.cljc` y `bases/cli/test/kimun/cli/validity_test.cljc`, con los casos de vigencia del prototipo (1d a 1f, 3a a 3e).

**Raíz del proyecto** (todos los comandos; la calculan igual el cliente, que con ella elige el servicio, y el servicio: `kimun.project-root.interface/project-root`): el directorio más cercano, subiendo desde el cwd, que contiene la carpeta `kimun/`, **sin salir del repositorio git del cwd** (un `.git`, carpeta o archivo como en worktrees y submódulos); si no hay ninguno, la raíz de ese repositorio, y sin git, el cwd. Sin git se sube hasta donde haga falta. Una carpeta `kimun/` que es ella misma un repositorio (un clon de kimun) no es de declaraciones: no se lee, y `declare add` no escribe en ella. Las rutas de `(at …)`/`(files …)`, las de `members`, `--path` y las de salida son relativas a esa raíz; un FILE, `--to` o `--path` dado se interpreta relativo al cwd. Cada respuesta lleva `:root` (ruta absoluta). El puntero `.kimun/seen.edn` de `anchors` se busca en la raíz.

### serve

`serve [start] [--port N] [--host H] [--token T] [--cors] [--max-body BYTES]`. Bloquea hasta interrupción; def. `127.0.0.1:8787` y cuerpo hasta 2 MiB (SERVE-4, dueño 2026-12-16); `--max-body BYTES` lo cambia y un cuerpo mayor es 413. `--token` (o `$KIMUN_SERVE_TOKEN`) exige `Authorization: Bearer TOKEN` (comparación en tiempo constante). Contrato de seguridad (evidencia `runs/subagents/2026-11-16-serve-seguro/`):

- **Arranque.** Un `--host` que no sea loopback (`127.0.0.0/8`, `::1`, `localhost`) sin token no arranca (`cli/usage`); `--token ""` o variable vacía es `cli/usage`, no «sin auth»; `--cors` sin token es `cli/usage`. No hay `--insecure`.
- **Rutas confinadas al proyecto** (solo HTTP; la CLI no cambia). La raíz es el cwd del servidor. Un parámetro que nombra un archivo (`path` de `/docs`, `/docs/create`, `/docs/track`) se rechaza si es absoluto, trae `..`, nombra `.git` o `.kimun`, o —tras seguir enlaces simbólicos, también los rotos— sale de la raíz; en las rutas que escriben, `name`, `id`, `doc` y `model` (a cualquier profundidad del cuerpo) no admiten `/`, `\` ni `.`/`..`, salvo en `/save`, donde `doc` y `changes[].id` son rutas relativas y se confinan como un `path`. Rechazo: 400 `serve/path-outside-project`, sin leer ni escribir nada. Ningún enlace entrega `.git` ni `.kimun`: tampoco los lectores que recorren el proyecto (`grep`, búsqueda, proyecciones) siguen un enlace que termina ahí. Un solo punto de validación (`kimun.surface.http.guard`), declarado por ruta con `:paths` (y `:path-lists` para los que vienen en una lista del cuerpo).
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
| `kimun_search` | `query`, `k?`, `class?` | `search QUERY [--k N] [--class C]` (ranker por defecto: `hybrid` si el adaptador de embeddings está activo, si no `bm25`; mientras falten vectores contesta `bm25` sin esperar y dice en `warnings` cuántos faltan, el adaptador los calcula entre pedidos; `:ranker` `embedding`/`hybrid` pedido a mano sí los espera) |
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

`resident [status|stop|start]` inspecciona, detiene o arranca el servicio del proyecto (socket y lock
en `/run/user/<uid>/kimun-resident/<hash>/`, `--idle-ms` para apagarlo solo). `start` es el servicio en primer plano: no vuelve hasta que se
apaga, y cortarlo lo apaga; no hace falta para usar kimun, porque el primer comando lo levanta de
fondo. Los demás comandos se le
reenvían, también `serve`, `mcp`, `repl`, `eval --stdin` y `stores heartbeat`: su respuesta llega en
partes, y `mcp` y `repl` retransmiten la entrada del cliente. El cliente contesta solo `help`,
`--help`, `version`, `--version` y `resident`, sin levantar el servicio; no corre ningún otro comando.
`help forms` es la excepción: las formas de `eval` son las del SDK, que solo tiene el servicio, así
que se le reenvía. El servicio atiende una conexión por hilo con un solo turno de
ejecución: un comando lo toma entero, un flujo por cada mensaje y `code eval` lo suelta mientras espera
a su proceso, que le pregunta al servicio. No se apaga por inactividad con un flujo abierto; al
detenerlo, los flujos terminan. `serve` escucha mientras su cliente siga conectado.

El cliente reemplaza al servicio de otro build o de otro protocolo. Una petición enviada que queda sin
respuesta es `resident/interrupted` y no se repite. Sin servicio el comando falla: `resident/no-java`
(salida 7: no hay Java o es anterior al mínimo, `kimun.service-link/min-java`) o `resident/unavailable`
(salida 70: no arrancó, con el porqué y el final de su salida de error). El contrato está en
`kimun.service-link`.

### Escribir por un enlace simbólico

Vale para todo lo que pasa por el embudo de actividades (`kimun.journal.core`), desde cualquier superficie:

- Una escritura a través de enlaces (el propio archivo, una carpeta o una cadena) cambia el **destino**; el enlace sigue siendo enlace, también al revertir. La actividad registra la ruta del destino.
- Lo prohibido se rechaza antes de leer o guardar nada: `path/forbidden` si el destino está en `.git` o `.kimun`, si un enlace del proyecto sale hacia un lugar que no es raíz externa declarada, o si los enlaces hacen un ciclo. Deshacer una escritura rechazada solo toca lo que ella cambió.
- Borrar un enlace borra el enlace, no el destino; la actividad guarda a dónde apuntaba y revertir lo recrea.
- Una escritura que nombra dos veces el mismo archivo (por su nombre y por un enlace) es `write/duplicate-path`.

Que las escrituras del SDK además exijan su propia regla de rutas (un enlace colgante, por ejemplo, se rechaza) es cosa de cada función. Pruebas: `components/journal/test/kimun/journal/link_write_test.cljc`.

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
de §3 o en una vista de `bases/http/src/kimun/http/views.cljc`. La tabla vigente (2026-12-14):

| método | ruta | qué hace |
|---|---|---|
| GET | `/health` | `stores health`, siempre 200 con `{:status :verdict :moved :loose :missing :unreadable}` |
| GET | `/doctor` | `doctor`: la instalación (componentes, y si hay un proyecto); no lee lo que el proyecto dice |
| GET | `/check` | `check` sin nombre (con `?only=` para una severidad; un hallazgo por causa, el detalle por caso es `check --full` en el CLI): la base de conocimiento, por parte |
| GET | `/stores/sense` | envelope de `stores sense`, sin transformar |
| GET | `/stores/health` | envelope de `stores health`, sin transformar |
| GET | `/detector/status` | foto del detector residente de mutaciones |
| POST | `/detector/tick` | avanza el detector residente un ciclo (escribe) |
| GET | `/schema`, `/graph`, `/lint`, `/ast` | vistas de proyección y análisis sobre las declaraciones |
| POST | `/save` | guarda documentos con proyección desde sus campos, todos o ninguno (escribe; `expected` es la `version` de `/graph` y es obligatorio sobre un archivo que existe: sin él o con uno viejo, `serve/stale` (409) sin escribir) |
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
| POST | `/api/author/save` | guarda `{path, blocks\|content, expected_hash?, base?}` (escribe). Sobre un archivo que existe, `expected_hash` es obligatorio: sin él o con uno viejo, `authoring/conflict` (409) sin escribir; con `base` (el texto leído) un hash viejo se fusiona por líneas. Un archivo nuevo no lo pide. Unos `blocks` sin contenido sobre un archivo con contenido se rechazan (`author/empty-blocks`) sin escribir. `write-file!` y `save-blocks!` por `eval` o MCP solo comprueban el hash si se les pasa |
| POST | `/api/author/declare` | agrega una declaración (escribe) |
| POST | `/api/author/edit` | aplica reemplazos exactos (`edit-file!`) por `{path, edits, expected_hash}` (escribe; hash obligatorio, sin escribir si no calza) |
| GET | `/api/history` | `history list` (`?group=&actor=&path=&since=`) |
| GET | `/api/history/show` | una actividad (`?id=`) |
| POST | `/api/history/revert` | revierte por `{id}` o `{group}` (escribe; conflicto ⇒ diffs sin escribir) |

`/stores/sense` y `/stores/health` son lecturas puras (no escriben en el store ni en `cache/`);
`stores heartbeat` no tiene ruta: es un flujo NDJSON, no un envelope.

**Vivo el 2026-12-13**, comprobado con `curl` contra `serve` (46 rutas en la tabla del código al
2026-12-14; la tabla vigente es la de arriba):

- lectura: `GET /health`, `/schema`, `/graph`, `/doctor`, `/check`, `/lint`, `/ast`, `/fields`,
  `/extract`, `/render`, `/stores/sense`, `/stores/health`, `/plugins`, `/types/check`,
  `/detector/status`;
- grafo de las declaraciones: `GET /api/graph` (`graph data`) y
  `/api/graph/{node,edges-from,edges-to,neighbors,descendants,parent,roots,cycles,find,export,path,order,components,similar}`, cada
  uno el envelope de su subcomando de `kimun graph`; `node`/`edges-from`/`edges-to` piden
  `?node=ID`, `neighbors` acepta además `?relation=`, `descendants` lo exige, `cycles` acepta
  `?relation=` y `?limit=`, `parent` exige `?node` y `?relation`, `roots` exige `?relation`, y
  `find` pide `?q=` y `export` acepta `?relation=`. Falta un parámetro es `serve/missing-parameter` (400); un nodo que el
  grafo no nombra es `graph/missing` (404), y una relación, `graph/unknown-relation` (404) o
  `graph/ambiguous` (409), como en la CLI;
- escritura: `POST /save` (`{changes:[…]}` o `{doc,payload}`, ver §3), `/api/author/{declare,document,save,edit}`,
  `/api/eval`, `/db/query`, `/detector/tick`;
- agregadas: `GET /db/summary`, `/api/catalog`, `/api/types`, `/api/plugins`;
- modelos declarados: `GET /api/models` (`models list`) y `GET /api/models/show?name=`
  (`models show NAME`); un nombre que el proyecto no declara es `models/unknown` (404).
- `GET /api/models/check[?name=]` (`models check NAME`): 200 si los documentos que esos modelos
  ligan se leen y se escriben; `models/unreadable`, `models/roundtrip` o `models/shape` dan 3 y 400/409.

## 6. No implementado

Comprobado el 2026-12-13 con el binario; lo que sigue es lo que **no** contesta:

- **Evaluador anclado: primer corte hecho (2026-12-16, diseño aprobado en
  `docs/v2/drafts/diseno-evaluador-anclado.md`).** `kimun related A`, `rel A B`, `common A B`,
  `check A` y `next A` resuelven sus símbolos contra el grafo (nombre exacto o único nombre local,
  si no un título o etiqueta declarada; ambiguo exit 2, inexistente exit 1 con sugerencias de
  `search-terms`, nunca adivina) y delegan en lo que ya existe (recorridos de `graph`,
  `operational-value`, máquinas SCXML; `check` también muestra el estado de las anclas de A con `declare anchors`, y con `--context C` juzga los hechos contra las formas del contexto C en vez del propio; si algún hecho da `:false` responde el fallo `check/violated` con exit 3, como `check` sin nombre, y la misma respuesta en `:error :data`. Cada resultado dice en `:shape-context` el contexto que declara su forma: un hecho `:unknown` con `:shapes []` puede traer en `:results` los de formas de otros contextos, que no lo juzgaron en C. `eval '(validate-shapes)'` y `eval '(operational-value …)'` salen con 0 aunque reporten violación: `eval` sale según si la forma corrió y el veredicto es el valor, que leen los plugins, las guardas SCXML y `check`). `anchors`, `anchor add` y `derive` se retiraron:
  responden `cli/usage` nombrando su reemplazo. `next A --advance [--event E]` toma la
  transición: la evalúa con `scxml-transition` y aplica cada cambio con `assert!` (con
  `:replaces`), así que queda en el registro de actividades y `history revert` la deshace.
- **Capa G, embeddings y consultas justificadas** (`12 §1`, filas `G1` y `G3`): pendientes de
  `D-G`; el motor de `wittgenstein` no está integrado.
