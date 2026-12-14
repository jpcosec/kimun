# Impacto de docs/v2 en producto y superficies: CLI, modelos, adapters, distribución e include

Autor: Claude (Fable 5.1). Fecha: 2026-10-13. Solo lectura: no se cambió código ni se ejecutaron
suites. No resuelve D0 ni la capa G; donde algo depende de ellas se dice y se para ahí.

Leyenda: **E** existe hoy (verificado en código o fixture) · **C** cambia según la dirección vigente
(`14 §18–§21`, decisiones 41–46, `12 §1`) · **P** plausible, no verificado por mí · **D** depende de
decisión abierta (D0, D-G) · **R** riesgo.

## 0. Método

Dirección leída: `AGENTS.md`, `docs/v2/README.md`, `05`, `06` (completo), `07` (completo), `08`
(completo), `11` (completo), `13` (completo), `14` (recuadro, §1–§2, §9, §11–§14, §16–§21),
`12 §1`, `10 §11`, `04 §11`, `drafts/preguntas-abiertas.md`, `drafts/sesion-2026-10-08-09.md`,
`runs/research/2026-10-08/R3-report.md` (spike del selector). Código: docstrings de los 72
namespaces de `src/`, `cli/main.cljc`, cabecera de `surface/docs.cljc`, `surface/include.cljc`
(validación), `host/treesitter.cljc`, `pods/treesitter/README.md`, `resources/kimun/adapters/models/`,
`test/fixtures/models/`, `test/fixtures/cli/`, inventario de los 109 namespaces de test.

## 1. Resumen

La dirección de 2026-10-08/09 **no toca la forma de la CLI** (grupos, envelope, códigos de salida
siguen tal cual en `06`), pero cambia **lo que hay detrás** de cuatro superficies:

| superficie | hoy (E) | cambia (C) | bloqueado por |
|---|---|---|---|
| CLI (`06`) | 21 grupos, envelope único, paridad v1 cerrada | nada en sintaxis; semántica de `docs ingest` (K3), de los diagnósticos (K6) y del grupo `models` (M1) | M1 para `models`; D0 para K1/K2b |
| Modelos (`07`) | descriptor EDN = template v1 (extract+render en uno), `:base` como MRO plana | spec 16: modelo de **anclaje** (selector EDN sobre tree-sitter) + modelo de **generación**; clases inmutables con herencia `derive/isa?`; clase genérica por perfil | spec 16 (M1) no escrito; implementación ← P1 y K1 (D0) |
| Adapters (`11`) | protocolo 1 `symbols\|cli`, 4 adaptadores Python, planificador puro, 3 modelos congelados v1 | perfil `propositions` `(R A B) @ctx` (G); los 3 modelos congelados son templates v1 y caen bajo M1 | G1 (D0, D-G) para `propositions`; M1 para los modelos |
| Distribución (`08`) | `bb jar`/`bb release`, launcher, pod por plataforma, CI verde | nada estructural; paquete `kimun.graph.*` aparte (P1) añade un anillo y, a futuro, un artefacto | — (P1 es independiente) |
| Include (`13`) | formato 1: `:models` + `:documents {:glob :model}`; sin modelo no hay documento | formato 2 (no especificado): perfil de indexación por tipo de archivo **por store** (`14 §18.5`), documentos genéricos sin `:model`, Merkle por ruta (K2a), nombres cualificados (K8) | M1 (perfil), K2a/K8 |

El punto duro: **el desk de este repo está vacío** (`kimun.include.edn` `:models []
:documents []`) hasta M1→M2, así que hoy no hay ningún store real sobre el que probar los cambios
de modelos e include. La paridad v1 (518/590, 0 brechas) es la regresión que protege lo que existe.

## 2. CLI (`06`)

**E.** Los 21 grupos de `src/kimun/cli/main.cljc:32-56` coinciden uno a uno con `06 §3`; `--help`
(`main.cljc:66-137`) los enumera; envelope y exit codes en `out.cljc`/`errors.cljc`. Golden
envelopes: solo 3 (`test/fixtures/cli/s0/{init,check,version}.json`); el resto de la CLI se prueba
por tests de comportamiento (`test/kimun/cli/*_test.cljc`, 29 ficheros) y de paridad
(`test/kimun/parity/*`, 21 ficheros).

**C.** Lo que la dirección cambia **detrás** de comandos existentes, sin cambiar su sintaxis:

| comando | hoy | con la dirección | id `12 §1` |
|---|---|---|---|
| `docs ingest FILE` (sin modelo) | persiste el árbol entero en el CAS (`12 §1` deuda; agy H2) | registra con la clase genérica del perfil (`generic/<ext>` según `10 §11`) y el árbol pasa a caché, como los tipados | K3 |
| `stores check\|health` | `:edited`/`:reformatted`/`:missing`/`:contract-moved` | añade `contract-changed` / `parser-unavailable` / `rebuild-mismatch` para no confundir "cambió el archivo" con "cambió el parser" (`store_cache.cljc` lleva `parser-version "1"` fijo, agy H4) | K6 |
| `docs show\|list`, `fields`, `sections`, `find` | leen bajo el `:contract` (decisión 40) | igual; con clases inmutables (`14 §18.3`) el "contrato" es la clase, y `docs update`/`--backfill` pasan a ser **reclasificación explícita** | M1 |
| `models *` | template único; `field-add` edita el template | dos modelos por documento (anclaje, N generación); `models define` deberá aceptar selector y proyecciones; `field-add/remove/template` quedan como azúcar sobre el selector (`14 §9`) | M1 |
| `extract\|render\|validate` (modo directo) | `validate --mode strict-roundtrip` existe (`06 §3`) | el round-trip estricto **deja de ser obligación** (`14 §18.7`): `strict-roundtrip` pasa a ser opcional o se retira | M1 |
| `docs track --force` | para ficheros que no ida-vuelta | con anclaje ≠ generación, "no ida-vuelta" deja de ser anomalía: `--force` pierde sentido para documentos **source** | M1 |
| `include build` | solo documentos con `:model` | documentos genéricos; perfil por store | M1, formato 2 de include |
| ids de nodo/arista en todo `:data` (`:tree`, `:root`, `edges show`, `graph`) | content-addressed | D0 puede cambiar qué es un id (`14 §21`): **todo consumidor que guarde ids de kimun** se vería afectado | D0 → K1 |

**Riesgos UX/compat (R).**
- `docs/exists`, `--force`, `strict-roundtrip`, `--backfill`: cuatro verbos de la CLI cuya semántica
  descansa en "un documento = un template". Si M1 los redefine sin alias, se rompe la paridad v1
  medida (`tests/parity-v1.md`) y los tests de `cli/typed_docs_test`, `cli/models_test`,
  `cli/docs_parity_test`.
- `serve`: 27 menciones a `models|extract|render` en `surface/http/routes.cljc`; toda ruta
  `/models/*`, `/extract`, `/render`, `/document/segments` sigue al grupo `models`. Cambio de
  contrato de modelos = cambio de API HTTP (las UIs de `12 §2` entran por HTTP).
- Ningún comando expone hoy la **clase** de un documento como concepto; `docs list` muestra
  `:model :model-version`. Con `14 §18` la UX natural es `docs list` → clase (+ modelo de
  generación opcional). Es un cambio de forma de `:data`.

## 3. Modelos (`07` → spec 16)

**E (verificado).**
- Descriptor y validación: `surface/models/descriptor.cljc`; nodo `edn/model` en el árbol `models`
  con sucesión por `:replace`: `surface/models/store.cljc`. Receta/marcadores/extract/render/validate/
  segments/noise: 11 namespaces en `surface/models/`. Edición del descriptor: `models/edit.cljc`.
- Herencia hoy = `:base` como lista MRO **exportada desde Python** y resolución de campos por orden
  (`07 §2`); `find --where [:model<= Base]` la consulta. **No hay** `derive`/`isa?` en `src/`
  (grep: solo capacidades `kimun/derive` y `derive-layers` del stand-off). La herencia de clases que
  pide `14 §18.2` no existe como mecanismo.
- Goldens: 23 descriptores deskops + 6 hum-scrapper (`test/fixtures/models/`), todos templates v1.
- Spike R3 (`runs/research/2026-10-08/R3-report.md`): selector EDN 428/428 sobre el desk, 100 ms,
  herencia demostrada como `(into pasos-padre pasos-hijo)`; Datalog y tree-sitter 423/428 por
  peculiaridades de v1. Hallazgo de substrato: ninguna vista actual trae a la vez posiciones +
  anidamiento + tabla; **un selector debe declarar su substrato**.
- El template **no** se ingesta como documento `model/<Name>/template` (`07 §4`, diseño no
  implementado y hoy descartado por duplicar revisiones).

**C (lo que spec 16 tiene que fijar; nada de esto está escrito).**
1. Forma del **modelo de anclaje**: selector EDN (R3) + substrato declarado + qué campos se anclan.
   Lo no seleccionado **no entra al store** (`14 §18.7`): cambia qué persiste `docs track`.
2. Forma del **modelo de generación**: template v1 como caso particular (`14 §9`); un documento con
   N proyecciones. ¿Dónde se registra cuál generación produjo un fichero? Hoy la arista `derived`
   root→descriptor dice "bajo qué contrato se extrajo"; haría falta otra para "con qué generación se
   escribió".
3. **Clases inmutables con herencia** (`14 §18.2–3`): la jerarquía como dato del store
   (`derive`/`isa?`). Hoy "sucesión de modelo" (`supersedes`) y "clase nueva" son la misma operación;
   con §18.3 redefinir un modelo **no** sucede al anterior: crea otra clase y los documentos siguen en
   la original hasta reclasificación. Esto **invierte** la decisión 2 aplicada a modelos (hoy las
   `reference` doc→modelo siguen al sucesor) y la decisión 40 queda subsumida (el contrato *es* la
   clase). Cambio de kernel de superficie, no de CLI.
4. **Clase genérica por perfil** (`14 §18.1`, `10 §11` nombra `generic/<ext>`): dónde se declara el
   perfil (por store, `14 §18.5`): ni `store.edn` ni `kimun.include.edn` tienen hoy un campo para ello.
5. **Documentos source vs generados** (`14 §18.9`): el desk se regenera como source (M2); los
   generados exigen "datos de instancia durables" que hoy no existen fuera del `.md`.
6. **Azúcar observado en el nodo** (`14 §18.8`): sin anclaje = azúcar. Requiere que el store sepa
   qué nodos tienen algo anclado: hoy el árbol del documento es caché (formato 4) y no hay aristas
   por nodo salvo las tres del documento; el dato "este nodo tiene anclaje" aparece con G.
7. Los tres modelos congelados de adapters (`resources/kimun/adapters/models/*.edn`) y los 29 goldens
   son templates v1: spec 16 debe decir si siguen válidos como "modelo de generación + selector
   derivado del template" (`14 §9`: el template es un selector que exige la secuencia exacta).

**Dependencias.** M1 (spec) no depende de nada; su implementación depende de P1 (paquete grafo) y
K1 (D0). La task `desk/tasks/task-markdown-v2-anchoring-and-generation-models.md` dice "Blocked by
Q4 de preguntas-abiertas": **referencia muerta**, Q4 ya está respondida (`14 §17`) y
`preguntas-abiertas.md` solo tiene D0 y D-G.

**Pruebas/evidencia (huecos).** No hay test de herencia de clases (no existe el mecanismo). No hay
test que separe anclaje de generación (no existe). La paridad v1 cubre `extract(render(d)) == d`
(`07 §6`), exactamente la obligación que `14 §18.7` retira: al implementar M1 hay que decidir qué
tests de paridad pasan a "comportamiento de un modelo de generación v1" y cuáles se retiran como
bug de v1 (`sesión §8`, Q14: features sí, bugs no). R3 ya lista 5 casos de ese tipo.

## 4. Adapters (`11`)

**E.** Protocolo 1 completo: planificador puro `surface/adapters.cljc` (358 l), grupo
`cli/commands/adapters.cljc` (412 l), 4 adaptadores Python con `--describe`, validación de salida,
`sync-plan`, adopción, `owned?`, alias v1. Tests: `surface/adapters_test`, `cli/adapters_test`,
`parity/adapters_parity_test`, `adapters/python_unittest_test` (corre `python/tests` desde bb),
`adapters/treesitter_test`. Tree-sitter como **pod** (`host/treesitter.cljc`: `blocks`,
`parse-block`, `parse-inline`, `parse-lang` con `markdown`/`markdown-inline`/`python`, `query`).

**C.**
- Perfil `propositions` (`14 §11`): hechos `(R A B) @ctx` con `prov`. Es la puerta de G: no se
  diseña sin G1 (D0, D-G). Hoy `validate` solo admite `symbols|cli` (`11 §4.3`).
- Parseo de **código** como superficie de modelos (`12 §1` deuda): hoy `treesitter-symbols` (Python,
  fuera de proceso, `tree_sitter` pip) y el pod (`parse-lang python`) **coexisten** para lo mismo.
  Con `14 §18.1` (documento genérico = estructura tree-sitter a una granularidad) el camino natural
  es el pod; el adaptador Python queda como paridad v1. Decisión pendiente de M1: ¿los documentos
  de símbolos son instancias de una clase genérica `python` o de `PythonSymbolDoc`?
- Los documentos que escribe `sync` (`<output>/symbols/<id>.md`) son **generados** en el sentido de
  `14 §18.9` (la verdad son los hechos del adaptador, el `.md` es proyección), pero el store los
  trata como source (anchor al archivo, `docs create`). Aquí sí existe la "instancia durable" que
  al desk le falta: el JSON del adaptador. Es el primer caso real para el modelo de generación.
- Regla `owned?` y colisión por id (`11 §6.2`) se cruzan con K8 (nombres cualificados por ruta).

**Riesgos.** `KIMUN_ADAPTER_PYTHON` y `tree_sitter` pip son dependencias de runtime fuera del bundle
(`08 §2` dice "ninguna"); `click-cli` necesita `click`. Un bundle "que no necesita nada" tiene un
grupo entero que sí necesita Python.

## 5. Distribución (`08`)

**E.** `bb jar`, `bb release` (`scripts/release.clj`), launcher con `KIMUN_POD`, `release.edn` con
bb pinado y pods por plataforma, `release_test` (tarball sin bb en PATH, symlink, arranque < 500 ms),
CI verde en `main` (8 corridas, 2026-10-09). Sin tag `v*`, sin release publicada, `:pods :sha256
nil` en las cinco plataformas, CI no construye el pod (ver `claude-madurez.md §4.4`).

**C.**
- P1 (`kimun.graph.*` como paquete aparte, `14 §19.3`): hoy es **una regla de anillo** nueva en
  `scripts/check_rings.clj` (`03 §1` tiene 5 anillos; `kimun.graph.*` sería un anillo entre 2 y 3 o
  un catch-all distinto). Como artefacto, nada cambia mientras viva en el mismo uberjar; `08 §1` no
  prevé un segundo jar. Primer corte barato: anillo + `bb lint`; el paquete físico, después.
- Acoplamiento a partir: `surface/docs.cljc` requiere `models.extract/render/store` **y**
  `host.store-cache` + kernel (cabecera, líneas 32-48): es a la vez base (resolver de archivo/caché)
  y grafo (tipado). `surface/edges.cljc` requiere `docs`, `links`, `segments`, `mstore`, `semantic`.
  Coincido con agy H5: P1 empieza por partir `docs.cljc`.
- Datalevin (G2) y embeddings (G3) serían **pods/motores nuevos** en `release.edn :pods` (el pod
  1.2.0 de Datalevin no está publicado, `sesión §8`): coste de distribución por plataforma que `08 §5`
  aún no contempla. Fuera de alcance hasta G.
- Cliente Python (C2): sigue como `subprocess` + envelope; depende de K2a y P1 (`12 §1`).

**Riesgo.** Si M1 cambia la forma de `:data` de `models`/`docs`, los **envelopes son el contrato
del cliente Python y de las UIs HTTP**; no hay versión de envelope ni de esquema (`/schema` existe
pero es v1-shaped). Conviene que spec 16 fije una `:schema-version` antes de cambiar `:data`.

## 6. Include (`13`)

**E.** Formato 1 (`surface/include.cljc:86-105`): `:store {:path :git}`, `:models` (globs EDN),
`:documents [{:glob :model :force}]`, `:force`, `:exclude`; **cada regla exige `:model`**
(línea 95). Comandos `check|gitignore|hook|build|status`, tests `surface/include_test`,
`cli/include_test`. Este repo: include vacío por orden del dueño (`13 §3`).

**C (formato 2 de include, no especificado en ningún doc).**
1. **Documentos genéricos** sin `:model` (K3, decisión 41): regla `{:glob …}` sin modelo, o
   `:model :generic`.
2. **Perfil de indexación por tipo de archivo, por store** (`14 §18.5`): ¿vive en
   `kimun.include.edn` (es "qué versiona este repo") o en `store.edn` (es "cómo indexa este store")?
   `13 §1` dice que nada del código fija la elección del repo; `14 §18.5` dice "por store". Hay que
   elegir un dueño del dato.
3. **Modelos como fuentes**: `:models ["desk/models/*.edn"]` presupone descriptor = template. Con
   dos modelos por documento, la regla `{:glob :model}` necesita `:anchoring` y `:generation`, o un
   solo nombre de clase que resuelva ambos.
4. **Merkle por ruta** (K2a, `14 §20`) y **nombres cualificados** (K8): el nombre del documento es hoy
   el *stem* (`13 §1`, conflicto `:include/conflict` exit 4). Con K8 el nombre es la ruta y el stem un
   alias: cambia `docs list`, `find`, `fields DOC`, `sections DOC`, todas las direcciones
   `st.{Model}.doc.field` y los ids de adapters (`11 §6.2`). **Es el cambio de UX más ancho de todo
   el backlog** y no está en `06`.
5. `include check` compara contra git y store; con el store estable "por ruta" el chequeo se vuelve
   un diff de Merkle (`14 §20.2`): más barato, pero otra implementación.

**Riesgo de compat.** `:include/version 1` es el único contrato versionado del producto; cualquier
cambio debe ser `:include/version 2` con lectura de 1. No hay test de "include v1 leído por kimun
v2" porque no hay v2.

## 7. Etapas concretas (orden por dependencias, sin asignar prioridad)

| etapa | contenido | depende de | toca | cierra con |
|---|---|---|---|---|
| **E0 — DOC** | corregir `06:82,307` (replay), FAQ, README desk, `python/README`, `08 §2` toolchain; retirar la referencia muerta "Q4" de la task M1; `AGENTS.md` sin Board | — | docs | diff revisado |
| **E1 — P1a anillo** | regla `kimun.graph.*` en `check_rings.clj` y mover `surface/models/*`, `surface/edges`, `surface/semantic`, `surface/graph/*` bajo ella; partir `surface/docs.cljc` en resolver base (archivo/caché/anchor) y tipado | — | `src/`, `scripts/check_rings.clj`, `03 §1` | `bb lint` verde, suite verde, sin cambio de `:data` |
| **E2 — K6** | registrar contrato de parse (gramática, perfil, normalización, selector, clase) como digest en el registro del documento; distinguir `source-changed`/`contract-changed`/`parser-unavailable`/`rebuild-mismatch` en `stores check\|health` | — (antes de S1 por agy H4) | `host/store_cache.cljc`, `surface/docs.cljc`, `surface/diagnostics.cljc`, `06` | tests de diagnóstico con parser cambiado y sin pod |
| **E3 — M1 spec 16** | documento `16-modelos-como-subgrafos.md`: anclaje, generación, clases/herencia, perfil genérico, substrato del selector, destino de `--force`/`strict-roundtrip`/`--backfill`, forma de `:data` de `models`/`docs list`, `:schema-version`; include formato 2 (o spec 13 v2) | — (spec); implementación ← E1, K1 | `docs/v2/16`, `07` reescrito, `13` v2 | gate de cero contexto (como el 15), **sin** cambiar contratos del kernel (lección de `plan-cierre.md`) |
| **E4 — K3** | `docs ingest` registra con clase genérica y árbol en caché | E3 (perfil) y S1 estable (agy H2) | `cli/commands/docs.cljc`, `surface/docs.cljc`, `10 §11` | `docs ingest` + `stores verify` + borrar caché |
| **E5 — M1 impl + M2** | selector EDN (R3) con substrato declarado; modelo de generación = template v1; herencia `derive/isa?` como dato; regenerar el desk como source | E1, E3, K1 (D0) | `surface/models/*`, `cli/commands/models.cljc`, `include`, `serve` | paridad v1 reclasificada (features sí, bugs no); desk reconstruido; `include check` limpio |
| **E6 — K2a/K8** | Merkle por ruta sobre lo trackeado; nombres cualificados; plan fuera del CAS | agy H1: K8 antes o junto a K2a; K2b espera D0 | kernel/store, `13`, `06` (nombres) | tamaño del store < desk; `include check` como diff de Merkle |
| **E7 — adapters** | `treesitter-symbols` sobre el pod (código como superficie de modelos); perfil `propositions` | E5; G1 para `propositions` | `11`, `python/kimun/adapters` | paridad del adaptador Python |

D0 bloquea E5 (ids de clase/instancia) y E6 (K2b). G bloquea `propositions`, el azúcar observado
(§18.8) y el descubrimiento de modelos (`14 §9`). Nada de E0–E3 los necesita.

## 8. Huecos de pruebas y evidencia

- **Envelopes dorados**: 3 ficheros para 21 grupos. Si M1 cambia `:data`, no hay red que lo detecte
  salvo los tests de comportamiento. Antes de E5 convendría congelar un golden por subcomando de
  `docs`, `models`, `find`, `fields`.
- **Pod en CI**: `ci.yml` no construye el pod; `cst_ast_parity_test`, `treesitter_test` y la vía
  `KIMUN_PARSER=treesitter` solo se prueban localmente. Todo lo que M1 apoye en el pod (selector
  sobre CST) queda sin evidencia de CI.
- **Herencia y clases**: cero tests (no existe el mecanismo). R3 demostró herencia de selectores en
  `~/.cache/spikes/R3/` (efímero); solo el informe está en `runs/`.
- **Include v2**: sin fixture de lectura de v1 por v2.
- **Adapters como generados**: ningún test cubre "el `.md` de un símbolo se regenera desde el JSON";
  hoy `sync` reescribe desde el payload rastreado (`11 §7.2`).
- **Cifra de suite** de `05 §2` sin log en `runs/` (ver `claude-madurez.md §4.2`).
- **Store real**: la única medida con documentos (1.551 migrados de v1, `05 §2`) es de formato 2/3;
  no hay store de formato 4 con contenido desde que el desk se vació.

## 9. Riesgos de UX y compatibilidad (resumen)

| riesgo | origen | alcance | mitigación barata |
|---|---|---|---|
| nombre de documento pasa de stem a ruta | K8 | `docs`, `find`, `fields`, `sections`, direcciones `st.*`, ids de adapters, UIs | alias por stem mientras sea único; `:schema-version` en el envelope |
| ids content-addressed dejan de ser identidad | D0/K1 | cualquier consumidor que guarde `:tree`/`:root`/ids de aristas | no publicar release ni cliente Python antes de D0; documentar que los ids son opacos |
| redefinir un modelo ya no sucede al anterior | `14 §18.3` vs decisión 2 | `models define`, `--backfill`, `docs update`, `models history` | nombrar la operación nueva (`models classify`/`reclassify`) y mantener `define` como "nueva clase" |
| `--force`, `strict-roundtrip`, `docs/exists` pierden sentido | `14 §18.7` | CLI y paridad v1 | mantener como no-op documentado hasta retirar en v2.1 |
| bundle "sin dependencias" con grupo `adapters` y `--from-python` que exigen Python | `08 §2` vs `11 §2` | instalación | decir en `08`/README qué grupos piden Python |
| falso "archivo editado" al cambiar de parser | K6 ausente | `stores check\|health`, `docs update` innecesarios | E2 antes de S1 |
| serve expone modelos v1-shaped | `routes.cljc` | UIs HTTP de `12 §2` | versionar `/schema` |
| include `:include/version 1` sin plan de v2 | `13` | todo repo que adopte kimun | spec de formato 2 dentro de 16 |

## 10. Preguntas que no resuelvo (para el dueño)

1. ¿El **perfil de indexación por tipo de archivo** vive en `store.edn` o en `kimun.include.edn`?
2. Con `14 §18.3`, ¿`models define NAME` sobre un nombre existente crea otra clase (y qué pasa con
   `models history` y `supersedes`), o sigue sucediendo y la "clase inmutable" es la versión?
3. ¿Los documentos de adapters son el primer caso de documento **generado** (verdad = JSON del
   adaptador) o siguen como source?
4. ¿Se mantiene el adaptador Python `treesitter-symbols` cuando el pod ya parsea `python`?

## 11. Fuentes

Las de §0 más: `src/kimun/cli/commands/*.cljc` (docstrings), `src/kimun/surface/{docs,edges,include,
adapters}.cljc` (cabeceras y requires), `src/kimun/surface/models/*.cljc` (docstrings),
`src/kimun/host/{treesitter,store_cache}.cljc`, `pods/treesitter/README.md`, `python/kimun/models.py`
(imports), `resources/kimun/adapters/models/PythonSymbolDoc.edn`, `test/fixtures/{models,cli}/`,
`desk/tasks/task-markdown-v2-anchoring-and-generation-models.md`, `.github/workflows/ci.yml`,
`release.edn`, `runs/research/2026-10-13/concilio/{pi-bugs,agy-pendientes,claude-madurez}.md`.
No leído: cuerpo de `01`, `02`, `04` (salvo §11), `10` (salvo §11); código de `kernel/*` y de los
comandos más allá de docstrings; `docs/reviews/wittgenstein-superset/`.
