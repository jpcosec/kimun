# Spec de kernel/store — revisión para producción

Revisión de lectura. No se ejecutaron suites ni comandos pesados; no se editó producto.
Contrasta el contrato vigente (`docs/v2/README`, `00`, `01`–`04`, `10`, `12`, `14`) con el
kernel/store actual (`src/kimun/kernel`, `src/kimun/host`, `src/kimun/surface/docs.cljc`).
**No resuelve D0 ni D-G**: donde el diseño depende de ellas se dan las ramas, no la decisión.

Etiquetas (según `produccion/README.md`):
**[C]** contrato vigente · **[E]** existe en código · **[P]** propuesta/roadmap · **[F]**
evidencia faltante · **[D]** decisión del dueño pendiente.

Autoridad usada: `README` (tabla) > `01` > `14` > `02` > `03` > `04` > resto; `10` es dueño
del formato en disco y `03` de los anillos/tests. `05` lleva el estado y las decisiones 1–46.

---

## 1. Requisitos de kernel/store que SÍ tienen contrato

### 1.1 Contrato del kernel (`02`) — **[C]** vigente, con nota de revisión por D0

| # | requisito | dónde |
|---|---|---|
| R1 | `id(nodo) = H(canonical-bytes {:class :kind :content})`; `class`/`kind` entran, `address` no | `02 §2.1` |
| R2 | `canonical-bytes`: NFC → EDN con mapas ordenados por `compare` de la clave impresa, sets ordenados, vectores en orden, 1 espacio, sin floats/ratios/`#inst`/`#uuid`/chars | `02 §2.1` |
| R3 | 9 filas class/kind con sus formas (`:sign` text/block/opaque/external/span; `:symbol` term/proposition; `:fact` triple/context) | `02 §2.1` |
| R4 | `id(arista) = H(identity-form)` sin timestamp; evidencia obligatoria por tipo; un solo origen `:actor` o `:engine`+`:version` | `02 §3.2` |
| R5 | árboles = árboles de **posiciones** (un nodo en N posiciones/trees), `ownership` por path, Merkle solo de `ownership`, compartición estructural | `02 §3`, `§3.1` |
| R6 | revisión de **8 campos** (`trees`, `edges`, `incidence`, `parents`, `tx`, `actor`, `engines`, `timestamp`); `revision-id = H(los 8)`; `tx = {:id H(plan-resuelto) :plan :revision}` | `02 §5` |
| R7 | `TransactionPlan` (7 ops) + 7 chequeos (base-cas, ids-exist, tree-integrity, evidence-ref-hash, capability, opaque-replace-only, pure-data); todo-o-nada | `02 §5.1` |
| R8 | su `:replace`/`:add-edge supersedes` re-ancla `reference`/`binding` (cualquier extremo), deja `semantic`/`projection`, invalida `derived` | `02 §6.1` |
| R9 | estados de anclaje `intact/superseded/orphan` derivados, por extremo, el peor de los dos; `:external` resuelve solo si ocupa posición; M/G por existir en el CAS | `02 §6.2` |
| R10 | `:fingerprint` externo `<alg>:<hex>` con el algoritmo del store; solo forma + igualdad | `02 §6.4` |
| R11 | reconciliación de `orphan` fuera del pool (`:position`/`:fingerprint`/`:sample`); aceptar = `supersedes` con actor | `02 §6.5` |
| R12 | stand-off `[leaf-id start end]` virtual; materialización explícita por el plan | `02 §4`, `§4.1` |
| R13 | invariantes 1–18 | `02 §10` |
| R14 | runtime/puertos: kernel `.cljc` puro sin I/O, `Hasher`/`TextNormalizer`/`IdMinter`/`TextSegmenter`/`Backend` inyectados; SHA-256 | `02 §8`, `§8.1` |
| R15 | anillos: 0 kernel (solo `clojure.*`/`kimun.kernel.*`), 1 host (único con `#?`, I/O, `babashka.*`), 2 `surface.markdown.*`, 3 producto, 4 tests; sin `def` mutable | `03 §1` |
| R16 | tests por hito: fixture dorado + propiedades test.check + negativos; promesa→test | `03 §5`, `tests/promises.md` |

> Nota: `02` lleva aviso de revisión 2026-10-09 (`02:3-5`): `14 §21` cuestiona `id = H(contenido)`
> como identidad. Mientras no se confirme, `02` es el contrato implementado.

### 1.2 Contrato de formato en disco (`10`) — **[C]**

- **[C]** Formato 2: `store.edn`, `objects/`, `log.edn`, `heads.edn {:head :heads-root}`, `lock`;
  revisión con `:trees/:edges/:incidence` como raíces mmap; `mmap` hoja ≤16 entradas / rama
  fan-out 16 (un hex por nivel); `heads-root` como mmap `tree-id → rev-id` (`10 §3–§5`).
- **[C]** `open` (≥2, host con LazyMaps) no replaya ni lee el log: comprueba `store.edn`,
  forma de `heads.edn`, y hashea/forma la revisión cabeza y la raíz de cabezas; confía en
  `heads.edn` como punto de commit y en los demás objetos (`10 §6`). `stores check` = `open` +
  `verify` (hash de lo alcanzable + final del log); `stores verify` = `verify-full` (replay +
  hash); `journal verify` = replay-open + DAG (`10 §6`).
- **[C]** CAída: `commit!` escribe objetos y después `commit-tx!` (compare-and-swap del head +
  append del log + reemplazo de heads bajo lock exclusivo); el perdedor no deja línea; la ventana
  de caída la clasifica `log-tail` (`:clean`/`:uncommitted`/`:inconsistent`) (`10 §7`).
- **[C]** Upgrade: 1→2 reconstruye en directorio hermano; 2→3 en el sitio; 3→4 pide
  `include build --rebuild` (`10 §8`, `§10`, `§11`).
- **[C]** Formato 3: sin copia verbatim; texto del archivo; plan solo en CAS; `:contract` en la
  evidencia del anchor; una revisión por `include build` (`10 §10`).
- **[C]** Formato 4: registro por documento (anchor + clase + hash raíz + content hash);
  árbol/bloques/nodos del documento con archivo en `<store>/cache/`; `:register-tree` sin
  posiciones; `reachable`/`verify` no exigen los tree objects derivados (`10 §11`).

### 1.3 Requisitos de superficie que el kernel debe soportar (contrato **[C]**)

- **[C]** Mapeo AST→pool y `store->ast` del perfil SLDB-MD (`04 §8`), con árbol por referencia
  y `:inline` como excepción (`04 §8.1`).
- **[C]** Modelos = descriptor EDN como nodo `:opaque` del árbol `models`, versionado por
  `:replace`⇒`supersedes` (`07`; **conceptualmente superado por `14 §18`**).

---

## 2. Estado de implementación (rutas concretas)

### 2.1 Núcleo de datos — **[E]** completo frente a `02`

| requisito | código | estado |
|---|---|---|
| R1/R2/R3 | `kernel/canon.cljc` (`canon-str`, `digest`, `normalize`); `kernel/node.cljc` (`shapes`, `address`, `fingerprint-ok?`, `identity-form`, `node-id`, `make`) | implementado; `bb oracle` 9/9 |
| R4 | `kernel/edge.cljc` (`types`, `statuses`, `required-evidence`, `validate`, `identity-form`, `edge-id`) | implementado |
| R5 | `kernel/tree.cljc` (`ulid?`, `create`, `descriptor-id`, `add-child`/`detach`/`move`/`replace-node`, `commit`, `merkle-root`, `objects`/`from-objects`) | implementado |
| R6/R7/R8 | `kernel/plan.cljc` (ops, 7 chequeos, `compose-plans`, capabilities); `kernel/revision.cljc` (`apply-plan`, `check-base`, `re-anchor`, `incidence-value`, `head-views`) | implementado |
| R9/R10/R11 | `kernel/anchor.cljc` (`anchor-types`, `resolves?`, `follow`, `state`, `states`, `report`, `diff`); `kernel/reconcile.cljc` (`orphans`, `proposals`, `accept-plan`, `dice`) | implementado (ver gap G-EXTERNAL) |
| R12 | `kernel/standoff.cljc` | implementado |
| R14 | `kernel/ports.cljc`; `host/default.cljc`, `host/hash.cljc`, `host/text.cljc`, `host/ulid.cljc` | implementado |
| CAS mmap/heads | `kernel/mmap.cljc`, `kernel/heads.cljc`, `kernel/store.cljc` (`heads-record`, `commit!`, `open`, `open-from-heads`, `replay-open`, `verify`, `verify-full`, `log-tail`) | implementado |
| Backend | `host/fs_store.cljc` (`FbBackend`, `commit-tx!` con lock, cache fallback), `host/store_cache.cljc` | implementado |
| Formato 1 legado | `kernel/legacy/revision.cljc`; `kernel/upgrade.cljc`; `cli/commands/stores.cljc` (`upgrade-store`) | implementado |

### 2.2 Formato 4 — **[E]** implementado, con deudas de contrato

- `:register-tree` (**[E]**): `kernel/plan.cljc` (ops), `kernel/revision.cljc` `register-tree-op`
  (valida ULID, `:merkle-root`, `:tree/root == :root`, kind, no sobreescribe árbol persistido).
- Registro por documento (**[E]**): `surface/docs.cljc` `registry`/`registry-ops`
  (descriptor `{:tree :kind :document :name :root :cached? :class :content-hash}`),
  `cache-write!` (`host/store_cache.cljc` `write-object!`/`write-entry!`,
  `cache-key = sha256(fingerprint, class, parser)`), `doc-tree`/`cached-tree?` (resolver:
  CAS si persistido, caché si derivado, recomputa del archivo si falta, compara `merkle-root`).
- Modo no-cache (**[E]**): `surface/docs.cljc` `binding-ops` + `surface/markdown/plan.cljc`
  `ast->plan`/`ast->update-plan` (documentos `:inline` o sin archivo conservan el árbol).

### 2.3 Deudas ya visibles en el código (no resueltas)

- **Plan del build en el CAS** (**[E]**, deuda `12 §1`/`14 §20`): `revision.cljc:789,796`
  guarda `tx {:id tx-id :plan resolved-plan :revision rev-id}` y
  `(assoc rev-id rev tx-id resolved-plan)` entre los `:new-objects`. `10 §11` lo mide (907 KB
  en el desk).
- **mmap por ids internos** (**[E]**): `kernel/mmap.cljc` `path` = id hex exacto o `digest` de
  la clave; claves = ids de nodo/arista/tree. `14 §20` pide Merkle **por ruta** sobre lo
  trackeado.
- **Tres aristas por documento** (**[E]**): `surface/docs.cljc` `binding-ops`/`registry` emiten
  `reference root→model`, `derived root→model` y `reference root→ext` (489 KB en `10 §11`).
- **`parser-version "1"` fijo** (**[E]**, deuda K6): `host/store_cache.cljc`; `cache-key`
  incluye `parser` pero no el contrato completo (gramática/perfil/normalización/selector/clase).
- **`:docs ingest` sin modelo persiste el árbol entero** (**[E]**, deuda K3):
  `cli/commands/docs.cljc` `ingest` → `md/markdown->plan` (sin `:register-tree`).
- **`include` exige `:model`** (**[E]**): `surface/include.cljc` `parse`
  (`:documents` rule `{:glob :model}`), `plan`; no admite documentos genéricos.
- **`surface/docs.cljc` mezcla base y grafo** (**[E]**): requires de `models.extract/render/store`
  y de `host.store-cache` + kernel; impide separar `kimun.graph.*` sin partirlo.
- **Integridad de caché derivada**: `store.cljc` `references` marca `[:tree-hash descriptor]` y
  `reachable` lo salta si `:cached?`; la raíz solo se verifica al leer (`doc-tree`), no en
  `stores verify` (**[E]**, coherente con `14 §19`).

---

## 3. Decisiones y gaps que impiden un spec final

### 3.1 Decisiones del dueño (**[D]**, no asumibles)

- **D0 — identidad**: `14 §21`, decisión 46. Opciones: (a) IDs taxonómicos puros (sin CAS como
  identidad); (b) CAS de contenido + capa de identidades (ocurrencias S, símbolos M contextuales,
  hechos G en contexto con IDs propios; propuesta P2 de codex). Bloquea K1, K2b, S2, G1.
- **Alcance de `14 §21`**: ¿todo el kernel o por capas? Revisa `01 §4` principio 3 y decisiones
  1, 3 y 4 (`14 §21` PENDIENTE DE CONFIRMAR ALCANCE).
- **D-G — ejes de G**: verdad = anclado/derivado vs valor operacional TRUE/FALSE/UNKNOWN
  (`00 §4.2`, `drafts/capa-g-dudas.md`). Bloquea G1 y lo que cuelga.
- **Frontera de proceso de G** (wittgenstein Python por protocolo vs in-process Clojure):
  `12 §3` vs spike R1; no consta formalizada en `drafts/preguntas-abiertas.md`.

### 3.2 Gaps de contrato que el code review destapa

- **G-EXTERNAL (ancla de archivo `orphan`)**: `kernel/anchor.cljc` `resolves?` exige posición
  para todo `:sign` no `:span`; la surface crea `:sign/:external` sin arista `:ownership`
  (`surface/docs.cljc` `external-node`, `binding-ops`, `registry`). Bajo `02 §6.2` el ancla de
  archivo queda `orphan` y entra a `reconcile/orphans`. **Gap de contrato** (regla vs
  superficie), no bug aislado: decidir si se coloca el nodo, se especializa la regla o cambia
  `02`, y su interacción con K2a/K2b.
- **Cierre por hash**: `store.cljc` `reachable`/`verify` recorren referencias por id
  (acíclico por hashes). Con IDs por lugar (K1) hay que especificar el cierre, el índice de
  rutas y la **declaración de borrado** de un ID estructural (`14 §21`).
- **`:incidence`/mmap como mecanismo de reconciliación**: `revision.cljc` `incidence-value`
  (vector ≤16 / `{:set root}`) y `check-base`/`conflicts-for` (diff de árboles por
  `merkle-root`). `14 §20` los sustituye por Merkle por ruta; hay que especificar el reemplazo
  (conflictos, `head-views`, `commit!`).
- **Contrato de parse/selector (K6)**: hoy `cache-key` = `(fingerprint, class, parser-version)`;
  falta el digest del contrato (gramática, perfil, normalización, selector, clase) y los estados
  `source-changed`/`contract-changed`/`parser-unavailable`/`rebuild-mismatch`
  (`surface/diagnostics.cljc` hoy clasifica `:edited`/`:reformatted`/`:contract-moved`/…).
- **Clase genérica/perfil (K3)**: `14 §18.1/§18.5` pide perfil de indexación **por store**;
  `store.edn` no tiene campo de perfil y `10 §11` nombra `generic/<ext>` sin definirlo. Incluye
  quién declara el perfil (`store.edn` vs `include`) y el include formato 2.
- **Nombres cualificados (K8)**: `surface/include.cljc` `file-stem` + colisión por stem;
  un Merkle por ruta necesita rutas estables antes.

---

## 4. Interfaces y formatos que habría que especificar

> Deliverables de spec; ninguno se resuelve aquí. Entregable = documento + contrato versionado
> + fixtures.

1. **Identidad (tras D0).** Gramática de IDs (estructural S / semántico M,G), relación
   ocurrencia↔valor, enlaces por lugar, semántica de mutación vs borrado declarado, casos de
   prueba: texto idéntico en dos posiciones, mismo `(R A B)` en dos fuentes, `:replace`
   compartido, referencia colgante, reanclaje. Revisa `01 §4` p.3, decisiones 1/3/4, `bb oracle`.
2. **Formato de store siguiente (K1/K2a/K2b).** Nuevo `:format-version` con: registro por
   documento (anchor, clase, hash raíz, hash de contenido), Merkle **por ruta** sobre lo
   trackeado, plan del build fuera del CAS (caché o eliminado), sin mmap-por-id ni aristas
   redundantes. Incluye esquema de `store.edn`/`heads.edn`/`log.edn` y la verificación.
3. **Procedimiento de migración/rebuild.** Elegir regeneración (`include build --rebuild` por
   decisión 18) vs upgrade de formato; qué `stores upgrade` soporta; mapping de ids y evidencia.
4. **Contrato de parse/selector (K6).** Digest compuesto y estados de diagnóstico; cuándo se
   invalida la caché y por qué; interacción con `KIMUN_PARSER` y el pod.
5. **Frontera base/grafo (P1).** API que la base exporta y qué autoridad conserva el grafo;
   regla de anillo `kimun.graph.*` en `scripts/check_rings.clj` (o `03 §1`); partición de
   `surface/docs.cljc` (resolver archivo/caché/anchor vs documentos tipados).
6. **Include formato 2.** Dónde vive el perfil por store; declaración de documentos genéricos;
   nombres por ruta + alias corto; lectura de `:include/version 1`.
7. **Modelos de anclaje/generación (M1, spec 16).** Selector EDN + substrato declarado; forma de
   generación; herencia `derive`/`isa?` como dato; clases inmutables y reclasificación;
   `:schema-version` de `:data` (envelopes son contrato de `serve`/UIs).
8. **`14` objetivo**: reescritura por tema (DOC1) integrando §16–§21 y separando contrato
   objetivo / implementado / histórico.

---

## 5. Invariantes y gates de aceptación

### 5.1 Invariantes que ningún trabajo puede romper (**[C]**)

- `02 §10` 1–18, en especial: 1 (nada se modifica), 4 (Merkle solo de `ownership`), 7 (sucesión
  registrada, nunca inferida), 10 (derivado sin autoridad), 13 (ids de árbol nominales; nodo,
  arista y tree-object content-addressed **—bajo revisión por D0 en K1**), 15 (plan
  todo-o-nada), 16 (timestamp fuera de la arista), 17 (`H(bytes) == nombre` en el CAS), 18
  (estado de anclaje derivado; propuesta fuera del pool).
- `12 §1`: `bb lint`, `bb test` verdes; paridad v1 sin brechas
  (`scripts/parity/coverage.py --strict --allow-open-prefix selfdoc/`); `include check` limpio;
  todo `bb`/script pesado bajo `memcap`. `bb oracle` **solo puede cambiar dentro de K1**.
- `03 §1`: dirección de anillos kernel→host→surface; sin dependencia base→grafo.

### 5.2 Gates de aceptación (por `03 §5` y `AGENTS.md`)

Para cada hito/tarea:
1. **Fixture dorado** congelado (una vez, revisado a mano) — kernel: `nodes.edn`, `trees.edn`,
   `tx-<n>.edn`; `test/fixtures/*`.
2. **Propiedades test.check** sobre generadores compartidos (`test/kimun/kernel/generators.cljc`):
   con IDs por lugar, "aplicar es determinista y `verify` sobre el store recargado reproduce los
   mismos hashes" debe reescribirse (hoy depende de `id = hash`).
3. **Negativos**: cada `reject`/`fail` con ≥1 test que lo dispara.
4. **Promesa→test** actualizado en `docs/v2/tests/promises.md`; un test que compara la función
   consigo misma no cuenta.
5. **`bb lint` y `bb test`** (lint corre antes) y **`bb oracle`** (ids canónicos) en verde.
6. **Paridad v1** regenerada sin brechas nuevas; desviaciones deliberadas documentadas
   (features sí, bugs no, Q14).
7. **Evidencia**: salida en `runs/subagents/<run>/validation.log` + commit con el trailer
   `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>` (`AGENTS.md`).

Gates específicos sugeridos (según deuda):
- **K1**: ids por lugar con ejemplos+fixtures; mutación vs borrado declarado; `bb oracle`
  actualizado a propósito.
- **K2a/K2b**: store de un repo N-docs menor que su texto; `rm -rf cache/` reconstruye la misma
  raíz; `include check` como diff de Merkle.
- **K6**: test con parser cambiado y con pod ausente que **no** produce `:stale?` falso.
- **P1**: `bb lint` con la regla de anillo nueva y suite verde.
- **Atomicidad (F25/C1)**: fallo de I/O inyectado no deja revisión con fingerprint inexistente.

---

## 6. `14` objetivo vs código actual

| `14` objetivo | contrato/código actual | delta |
|---|---|---|
| §18.1 todo documento es instancia de una clase; genérico por perfil; gobernado por modelo | `include` exige `:model`; `docs ingest` sin clase (`md/ast->plan`); `:class` solo en descriptor format 4 | falta perfil por store + clase genérica (K3/M1) |
| §18.2 herencia `derive`/`isa?` como dato del store | `:base` = MRO plana exportada (`surface/models/descriptor.cljc`); no existe el mecanismo | M1 |
| §18.3 clase cambiada = otra clase; el doc sigue en la original | redefinir modelo es `:replace`⇒`supersedes` y la `reference` doc→modelo se re-ancla | invierte decisión 2 aplicada a modelos; subsume decisión 40 |
| §18.6 registro por documento + árbol caché | implementado (format 4) | ok; plan del build sigue en CAS |
| §18.7 anclaje y generación separados | un descriptor hace extract y render | M1 (spec 16) |
| §18.8 azúcar observado en el nodo | no hay dato de "nodo anclado" salvo las 3 aristas del doc | requiere G |
| §18.9 source vs generados | todo se trata como source con archivo | falta "instancia durable" para generados |
| §19 tres capas (caché / store estable / grafo) | caché implementada (format 4); store "estable" guarda contenido indirecto (plan, descriptores, aristas); grafo en el mismo repo/anillo 3 | K2a/K2b + P1 |
| §20 Merkle por ruta sobre lo trackeado | mmap por ids internos; índice de incidencia por node-id; heads por tree-id | K2a/K2b |
| §21 hash ≠ identidad (pendiente) | `id = H(contenido)` en todo el kernel; enlaces por hash | K1 (D0) |

---

## 7. Alertas para integrar

1. **[alta] No cerrar K1/K2b/S2/G1 ni tocar ids/contratos antes de D0.** `02` sigue vigente con
   su aviso; no asumir ninguna opción (a/b) en specs intermedios.
2. **[alta] D-G también está abierta.** `AGENTS.md` nombra solo D0; `00 §4.2` y
   `drafts/preguntas-abiertas.md` listan D0 y D-G. Todo briefing debe nombrar ambos.
3. **[alta] K6 antes de cambiar el default de `KIMUN_PARSER`.** `host/store_cache.cljc`
   `parser-version "1"` produce falsos `:stale?` (`docs.cljc` `doc-tree`), leídos como edición
   externa por `surface/diagnostics.cljc`.
4. **[alta] K8 antes o con K2a.** `surface/include.cljc` identifica por stem y colisiona
   (`a/README.md` vs `b/README.md`); un Merkle por ruta no puede indexar sin rutas estables.
5. **[alta] Atomicidad store↔archivo (F25/C1).** `fields.cljc` `mutation` y `docs.cljc`
   `create`/`update-typed` comitean y luego `spit`; un fallo deja revisión con fingerprint
   inexistente, contra `00 §6.1`/`14 §2`. Decisión de contrato, no solo de implementación.
6. **[alta] `06 §2` miente sobre `stores check`.** Dice "abre por replay"; el código abre por
   heads sin replay (`store.cljc` `open`, `open-from-heads`; `10 §6`). DOC1.
7. **[media] `14 §2` vs `01 §4.1`** (autoridad por clase vs pool único) y **`14 §5`/§7 en
   revisión** por D-G: no implementar `proposed`/TRUE/FALSE como final.
8. **[media] F2 (ancla externa `orphan`) es insumo de K2a/K2b, no parche local** (un arreglo hoy
   en `anchor.cljc`/`docs.cljc` puede ser descartable si el registro cambia).
9. **[media] Integridad de la caché derivada**: `stores verify` no comprueba `merkle-root` de
   árboles `:cached?` (lo hace el resolver al leer). Especificar si `verify` debe recomputarla.
10. **[media] `surface/docs.cljc` es punto de conflicto** de P1/K2a/K3: partición previa
    (resolver base vs documentos tipados) para no editar el mismo punto en paralelo.
11. **[media] Evidencia**: `05 §2` cita 890/9.584 sin log local (`claude-madurez.md §4.2`); antes
    de afirmar estado, archivar `runs/subagents/<run>/validation.log`.
12. **[baja] DOC/Board**: FAQ y README citan `desk/models/*.edn` (borrado 2026-10-09);
    `desk/tasks/Board.md` desfasado frente a `12 §1`. Limpieza de DOC1.

### Integración con los demás informes
- `v2-review/discusion.md` §2/§3 ya lista: K6→S1 default, K8→K2a, split docs→P1, F2 como insumo,
  F25 tarea propia, y D0/D-G/perfil/sucesión/migración/atomicidad como decisiones del dueño.
  Este spec las recoge como gaps (G-EXTERNAL, K6, K3, K8) e interfaces (§4).
- Divergencia abierta entre `agy-order.md` (K2a depende de K8; M1 spec tras P1) y
  `claude-product.md` (M1 spec puede ir temprano): no la resuelvo; requiere decisión del dueño
  sobre el grafo.
- Límites heredados: no hay auditoría línea a línea de `surface/{graph,links,index/http}` ni
  reproducción CLI de F1/F2/F3; no existe store formato 4 con contenido desde que el desk se
  vació (`v2-review/discusion.md §5`).

---

## 8. Fuentes

Contrato: `docs/v2/README.md`, `00-nucleo.md`, `01-orden-filosofico.md` (§4–§5),
`02-sustrato-computacional.md` (§1–§10), `03-estandares-de-codigo.md`, `04-superficie-markdown.md`,
`05-estado.md`, `07-modelos-como-nodos.md`, `10-escala.md`, `12-ecosistema-y-pendientes.md` (§1–§3),
`13-include.md`, `14-juego-del-lenguaje.md`, `drafts/*`, `docs/v2/tests/promises.md`.
Código: `kernel/{canon,node,edge,tree,plan,revision,heads,mmap,store,anchor,reconcile,standoff,ports,upgrade,legacy/revision}.cljc`;
`host/{default,fs_store,store_cache,lazy}.cljc`; `surface/docs.cljc`;
`surface/markdown/{ast,plan,cst_ast}.cljc`; `surface/models/{store,descriptor,blocks}.cljc`;
`surface/include.cljc`; `surface/diagnostics.cljc`; `cli/commands/{docs,fields,stores,include}.cljc`.
Informes: `v2-review/{pi-core,impacto-y-secuencia,agy-order,claude-product,discusion}.md`;
`concilio/{pi-bugs,claude-madurez,agy-pendientes,discusion}.md`;
`runs/research/2026-10-13/diagnostico.md`.
