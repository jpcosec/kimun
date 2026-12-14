# agy — Revisión independiente del backlog y pendientes de kimun (2026-10-13)

**Autor:** Antigravity (agy)  
**Modalidad:** Solo lectura (sin tests/suites, sin comandos pesados, sin cambios de producto).  
**Fuentes principales revisadas:** `AGENTS.md`, `docs/v2/README.md`, `00-nucleo.md`, `01-orden-filosofico.md`, `02-sustrato-computacional.md`, `03-estandares-de-codigo.md`, `04-superficie-markdown.md`, `05-estado.md`, `06-superficies-y-cli.md`, `07-modelos-como-nodos.md`, `10-escala.md`, `11-adaptadores.md`, `12-ecosistema-y-pendientes.md`, `13-include.md`, `14-juego-del-lenguaje.md`, `drafts/sesion-2026-10-08-09.md`, `drafts/preguntas-abiertas.md`, `drafts/capa-g-dudas.md`, `drafts/fuentes-identidad.md`, `desk/tasks/Board.md`, `docs/reviews/wittgenstein-superset/` (README, respuesta-claude, reviews 01–04, proposals 01–05), código en `src/kimun/**` e informe previo `concilio/pi-bugs.md`.

---

## 1. Resumen ejecutivo

El backlog vigente (`docs/v2/12-ecosistema-y-pendientes.md §1`) se reorganizó tras la sesión de diseño del 2026-10-08/09 para reflejar los principios de `14-juego-del-lenguaje.md` (§18–§21), subordinando gran parte del trabajo a la decisión **D0** (identidad = lugar vs hash) y separando los formatos del store (formato 4 recién implementado en S1c).

Esta revisión independiente identifica **9 problemas estructurales** que no están adecuadamente reconocidos en el grafo de pendientes:
1. **Dependencias ocultas e inversión en el store estable (K2a, K2b, K8 y D0):** K2a se declara paralelizable sin dependencias, pero asume Merkle por ruta mientras K8 (nombres cualificados) y K2b/K1 (identidad y retiro de mmap/aristas) están separados o bloqueados por D0.
2. **K3 carece de prerrequisitos:** se plantea registrar documentos sin modelo con una "clase genérica del perfil", pero ni el perfil ni la clase genérica existen sin M1, y el parser tree-sitter de M diverge ~3 % (S1 abierto).
3. **Subestimación de F25 en el backlog (Atomicidad CLI):** F25 no es un mero detalle de `selfdoc` (C1), sino una violación de atomicidad e inversión de autoridad en toda la CLI (`fields set`, `docs update-typed`, `docs create`), donde se commitea al CAS antes de escribir al disco con `spit`.
4. **Fragilidad de K6 y riesgo de falso diagnóstico:** `store-cache.cljc` tiene `parser-version = "1"` hardcodeado; tocar S1 sin K6 provocará falsos reportes de `:stale?` (diagnóstico de archivo modificado cuando solo cambió el parser).
5. **Cuello de botella en `kimun.surface.docs` (P1 vs K2a/K3):** el namespace mezcla el resolver de caché base con la extracción y renderizado de modelos, impidiendo separar el grafo limpiamente sin partir este módulo primero.
6. **Contradicciones documentales abiertas:** divergencias explícitas entre `01 §4.1` (fuente de verdad única) y `14 §2` (autoridad compartida); entre `14 Q13/P15` (español fijo) y `05` decisión 38 (multilingüe); y entre `06 §1` y el código de `stores check` (replay vs heads).
7. **Ambigüedad de implementación en G1/G2:** no se define si la capa G se reescribe como Clojure nativo in-process o si opera como protocolo externo con el runtime Python de Matrix.
8. **Desconexión del Board legacy (`desk/tasks/Board.md`):** desfasado respecto al grafo de `12 §1`, induciendo a confusión a agentes que siguen el orden de `AGENTS.md`.
9. **Intersección del bug de ancla externa (`pi-bugs.md` F2) con el rediseño K2a/K2b:** corregir el ancla en el modelo viejo antes de K2a/K2b puede ser trabajo descartable.

---

## 2. Hallazgos detallados

### H1 · K2a, K2b, K8 y D0: Inversión de dependencias y riesgo de formato intermedio en el Store Estable
- **Ruta y líneas:**
  - [`docs/v2/12-ecosistema-y-pendientes.md:21-24`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L21-L24) (filas D0, K1, K2a, K2b)
  - [`docs/v2/12-ecosistema-y-pendientes.md:41`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L41) (fila K8: nombres cualificados por ruta)
  - [`docs/v2/12-ecosistema-y-pendientes.md:46-47`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L46-L47) («En paralelo hoy, sin esperar al dueño: … K2a … K8 … Esperan a D0: K1, K2b …»)
  - [`docs/v2/14-juego-del-lenguaje.md:479-487`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L479-L487) (§20 diagnóstico formato 4)
  - [`docs/v2/drafts/sesion-2026-10-08-09.md:116`](file:///home/jp/proyectos/kimun/docs/v2/drafts/sesion-2026-10-08-09.md#L116)
- **Estado:** Contradicción y dependencia oculta en el backlog.
- **Detalle:**
  `12 §1` declara que **K2a** («registro por ruta (Merkle por ruta sobre lo trackeado) y plan del build fuera del CAS») depende de nada (`—`) y puede trabajarse hoy en paralelo. Sin embargo:
  1. Para construir un Merkle *por ruta*, la identidad del documento en el árbol debe ser su ruta relativa completa. Pero hoy los documentos colisionan por stem (`a/README.md` y `b/README.md` fallan con `:include/conflict`, ver `src/kimun/surface/include.cljc:152-158`), problema asignado a **K8**. Si K2a se diseña antes de K8, o K8 después de K2a, se refactoriza dos veces el esquema de direccionamiento.
  2. **K2b** («sin índice mmap por ids internos ni las tres aristas redundantes por documento») se marca como dependiente de `K1, K2a`, y K1 depende de D0. Pero el Merkle por ruta de `14 §20` fue concebido para *reemplazar* al mmap y a las tres aristas eliminando el plan del CAS. Si K2a se ejecuta manteniendo el mmap y las 3 aristas (porque K2b espera a D0), K2a creará un "formato 4.5" híbrido y temporal que duplicará estructuras hasta que D0 se resuelva.
- **Qué debería verificarse:**
  Formalizar en `12 §1` que K2a depende de K8 (la semántica de ruta debe preceder al Merkle por ruta). Evaluar si K2a puede realmente construirse de forma limpia sin definir la identidad de ocurrencias de K1/D0.

---

### H2 · K3 no puede realizarse sin M1 (Spec 16) ni estabilización de S1 (Tree-sitter)
- **Ruta y líneas:**
  - [`docs/v2/12-ecosistema-y-pendientes.md:25`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L25) (`| K3 | documentos sin modelo registrados con la clase genérica del perfil … | — |`)
  - [`docs/v2/14-juego-del-lenguaje.md:397-402, 414-415`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L397-L402) (§18.1, §18.5)
  - [`docs/v2/05-estado.md:118`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L118) (Decisión 41)
  - [`src/kimun/cli/commands/docs.cljc:85-105`](file:///home/jp/proyectos/kimun/src/kimun/cli/commands/docs.cljc#L85-L105) (`docs ingest` persiste árbol completo)
  - [`docs/v2/04-superficie-markdown.md:160-175`](file:///home/jp/proyectos/kimun/docs/v2/04-superficie-markdown.md#L160-L175) (§11.2, ~3 % divergencia en Markdown libre)
- **Estado:** Dependencia oculta / Prerrequisitos faltantes.
- **Detalle:**
  K3 figura como tarea sin dependencias (`—`). Postula que los documentos sin modelo (`docs ingest`) dejen de persistir su árbol completo en el CAS y se registren con "la clase genérica del perfil" (decisión 41).
  Sin embargo:
  1. En `store.edn` y en `kimun.include.edn` **no existe ninguna declaración de "perfil de indexación por tipo de archivo"** (mandatado por `14 §18.5`).
  2. La extracción estructural genérica depende de tree-sitter, pero el parser tree-sitter de M (**S1**) sigue desactivado por defecto debido al ~3 % de divergencia en fuzz.
  3. El sistema de clases, herencia y modelos de anclaje pertenece a **M1** (spec 16).
  Implementar K3 sin M1 ni S1 obligaría a inventar una clase ad-hoc y un perfil ficticio que chocarían inmediatamente con spec 16.
- **Qué debería verificarse:**
  Declarar en `12 §1` que la implementación de K3 depende de M1 (definición del perfil y herencia) y de S1 (parser tree-sitter estable).

---

### H3 · F25 subestimado: Violación de atomicidad e inversión de autoridad en mutaciones CLI
- **Ruta y líneas:**
  - [`src/kimun/cli/commands/fields.cljc:181-187`](file:///home/jp/proyectos/kimun/src/kimun/cli/commands/fields.cljc#L181-L187) (`mutation`)
  - [`src/kimun/cli/commands/docs.cljc:118-124`](file:///home/jp/proyectos/kimun/src/kimun/cli/commands/docs.cljc#L118-L124) (`update-doc`)
  - [`docs/v2/12-ecosistema-y-pendientes.md:36, 46-47`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L36) (C1 listado solo como selfdoc; F25 añadido en texto al margen)
  - [`docs/reviews/wittgenstein-superset/reviews/02-findings.md:157-162`](file:///home/jp/proyectos/kimun/docs/reviews/wittgenstein-superset/reviews/02-findings.md#L157-L162) (F25 de codex)
  - [`docs/reviews/wittgenstein-superset/respuesta-claude.md:39`](file:///home/jp/proyectos/kimun/docs/reviews/wittgenstein-superset/respuesta-claude.md#L39) («se suma a C1»)
- **Estado:** Bug comprobable / Riesgo arquitectónico mayor mal categorizado en el backlog.
- **Detalle:**
  En `src/kimun/cli/commands/fields.cljc:183-187`:
  ```clojure
  r (if plan (store/commit! backend store plan) {:revision-id (:head store)})
  root (str (fs/parent (fs/absolutize store-path)))
  (out/ok command {:store ... :revision (:revision-id r)
                   :warnings (if (and plan (:path full)) (write-file! root (:path full) text) [])})
  ```
  1. `store/commit!` se ejecuta **antes** de `write-file!`. Si `spit` falla (permisos, espacio, fallo de I/O), la CLI devuelve un sobre con exit code 0 (`:ok`) y un warning, pero la revisión ya se confirmó en el CAS con el nuevo fingerprint que **no** existe en el disco.
  2. `spit` sobrescribe el archivo sin verificar before-image: si un editor externo o proceso concurrente modificó el archivo entre la lectura y la escritura, esa modificación se pierde sin aviso.
  3. Esto contradice directamente el principio central de autoridad (`00 §6.1`, `14 §2`): "el archivo es la autoridad de S". El store asume éxito antes de que la autoridad física registre el cambio.
  En `12 §1`, este hallazgo está anexado como una nota al pie de C1 («selfdoc: guarda de before-image al escribir y chequeo del grafo kgdb»). C1 es una prueba de paridad de v1 para selfdoc; F25 es un fallo arquitectónico de la CLI central del producto.
- **Qué debería verificarse:**
  Extraer F25 de C1 y crear una tarea independiente en el backlog: implementar en `cli` un protocolo de escritura segura (verificar before-image en disco -> escribir a temporal -> commit store -> rename atómico a archivo final, o rollback si falla).

---

### H4 · Fragilidad de K6 y riesgo de falso diagnóstico ante cambios de parser (S1)
- **Ruta y líneas:**
  - [`src/kimun/host/store_cache.cljc:18-22, 70-75`](file:///home/jp/proyectos/kimun/src/kimun/host/store_cache.cljc#L18-L22) (`parser-version = "1"`)
  - [`src/kimun/surface/docs.cljc:265-276`](file:///home/jp/proyectos/kimun/src/kimun/surface/docs.cljc#L265-L276) (`doc-tree` resolver y flag `:stale?`)
  - [`docs/v2/10-escala.md:366-373`](file:///home/jp/proyectos/kimun/docs/v2/10-escala.md#L366-L373) (§11)
  - [`docs/v2/12-ecosistema-y-pendientes.md:31, 39`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L31) (S1 vs K6)
- **Estado:** Bug comprobable / Dependencia oculta de S1 en K6.
- **Detalle:**
  En `store_cache.cljc`:
  ```clojure
  (def parser-version "1")
  (defn cache-key [fingerprint class parser]
    (sha256-hex (str fingerprint "\u0000" class "\u0000" parser)))
  ```
  En `docs.cljc:265-272`:
  ```clojure
  rebuild (fn [text]
            (let [a ... reg ...]
              (cache-write! store reg {:fingerprint ... :class ...})
              {:tree (:tree reg) :objects (:objects reg) :nodes (:nodes reg)
               :stale? (not= merkle (:merkle-root reg))}))
  ```
  1. Si se avanza en **S1** (activando tree-sitter o alterando la segmentación del CST), pero `parser-version` sigue siendo `"1"`, las entradas cacheadas existentes serán devueltas aunque correspondan a la versión previa del parser.
  2. Si se borra la caché, `doc-tree` reconstruirá con el nuevo parser. Si el árbol generado difiere ligeramente del grabado originalmente (`merkle-root != reg`), `doc-tree` devolverá `:stale? true`.
  3. En `kimun.surface.diagnostics`, `:stale? true` se interpreta como "el archivo externo fue modificado fuera de kimun; ejecute `docs update`". El usuario recibirá un falso diagnóstico de edición externa cuando el archivo no fue tocado y la diferencia proviene enteramente del cambio de versión del software.
- **Qué debería verificarse:**
  K6 (registrar digest completo del contrato de parse y distinguir `parser-unavailable`/`rebuild-mismatch` de `source-changed`) debe completarse **antes** de conmutar el parser por defecto en S1.

---

### H5 · Cuello de botella y riesgo de conflicto en P1 (`kimun.surface.docs`)
- **Ruta y líneas:**
  - [`docs/v2/12-ecosistema-y-pendientes.md:28`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L28) (P1: separar el grafo en `kimun.graph.*`)
  - [`src/kimun/surface/docs.cljc:1-546`](file:///home/jp/proyectos/kimun/src/kimun/surface/docs.cljc#L1-L546)
  - [`docs/v2/03-estandares-de-codigo.md:9-18`](file:///home/jp/proyectos/kimun/docs/v2/03-estandares-de-codigo.md#L9-L18) (Anillos de dependencia)
  - [`docs/v2/14-juego-del-lenguaje.md:461-464`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L461-L464) (§19.3: la base no depende de modelos)
- **Estado:** Riesgo de refactor / Falta de descomposición previa.
- **Detalle:**
  P1 tiene como meta separar el grafo (`kimun.graph.*`: modelos, aristas semánticas, grafo, capa G) de la base de kimun. La nota en `12 §1` dice: `«archivos disjuntos de K2a/K3 salvo kimun.surface.docs: coordinar»`.
  Al analizar `src/kimun/surface/docs.cljc`, se observa que concentra cuatro responsabilidades mezcladas:
  1. Acceso a archivos externos y anchors (`external-node`, `source-of`, `sync-report`).
  2. Resolución de árbol en caché/store (`cached-tree?`, `doc-tree`, `with-tree`).
  3. Descriptores de modelos y contratos (`payload-of`, `binding-ops`, `mstore/models`).
  4. Extracción y renderizado de documentos tipados (`track-plan`, `create-plan`, `update-plan`).
  Si la base no debe depender de modelos, las responsabilidades 1 y 2 deben pertenecer al sustrato documental base, mientras que 3 y 4 pertenecen al grafo (`kimun.graph.docs`). Dejar `docs.cljc` intacto como punto de coordinación manual provocará bloqueos constantes entre P1, K2a y K3.
- **Qué debería verificarse:**
  Definir previamente a P1 la partición de `kimun.surface.docs` en un módulo de resolución de archivos/árbol base y otro de documentos tipados por modelos.

---

### H6 · Contradicciones documentales abiertas (DOC1 pendiente)
- **Ruta y líneas:**
  - [`docs/v2/01-orden-filosofico.md:68-71`](file:///home/jp/proyectos/kimun/docs/v2/01-orden-filosofico.md#L68-L71) vs [`docs/v2/14-juego-del-lenguaje.md:71-85`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L71-L85) (§2)
  - [`docs/v2/14-juego-del-lenguaje.md:389`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L389) (Q13 / P15) vs [`docs/v2/05-estado.md:115`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L115) (Decisión 38)
  - [`docs/v2/06-superficies-y-cli.md:82`](file:///home/jp/proyectos/kimun/docs/v2/06-superficies-y-cli.md#L82) vs [`docs/v2/10-escala.md:141-150`](file:///home/jp/proyectos/kimun/docs/v2/10-escala.md#L141-L150) (§6)
- **Estado:** Contradicciones documentales vigentes.
- **Detalle:**
  1. *Autoridad del pool vs autoridad por clase*: `01 §4.1` declara taxativamente: «El pool de nodos es la fuente de verdad. Ningún formato externo … es autoridad». `14 §2` (y decisión 21 de `05`) establece la autoridad por clase: «S bytes -> el archivo; M estructura -> el pool como caché; G hechos -> el pool». Aunque `01` tiene una nota de adenda de 2026-10-09 en el preámbulo, la sección 4.1 sigue intacta.
  2. *Embeddings multilingües*: `14 Q13` (tabla resumen de adendas, línea 389) dice «español; plantilla en el vocabulario». Pero la decisión 38 en `05-estado.md:115` establece: «embeddings sin idioma fijo ni plantilla; modelo multilingüe; dog/perro/hund misma vecindad es un test».
  3. *Verificación de `stores check`*: `06 §1` afirma que `stores check` «abre por replay». En `10 §6` y en el código real de `src/kimun/kernel/store.cljc:342-381`, los stores formato >= 2 abren directamente desde `heads.edn` sin replay.
- **Qué debería verificarse:**
  DOC1 debe auditar y corregir estas tres inconsistencias explícitas para evitar que los nuevos agentes interpreten contratos divergentes.

---

### H7 · Ambigüedad en la implementación de G1 / G2 (¿Clojure nativo o protocolo a Wittgenstein?)
- **Ruta y líneas:**
  - [`docs/v2/12-ecosistema-y-pendientes.md:33-35, 104-138`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L33-L35) (§1 G1–G3, §3 wittgenstein)
  - [`docs/v2/05-estado.md:96`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L96) (Decisión 19: política de lenguajes)
  - [`runs/research/2026-10-08/R1-report.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-08/R1-report.md) (evaluador Datalog semi-naive in-process)
- **Estado:** Pendiente abierto / Definición de arquitectura no resuelta.
- **Detalle:**
  `12 §3` describe a `/home/jp/proyectos/wittgenstein` en Python como el motor de G (WiGame, matrices V_i y S_i, runtime de S-expressions) y fija como pendiente «el adaptador que lee S/M de kimun y escribe hechos G».
  Sin embargo, G1 («reescribir el spec sobre sentido × verdad») y G2 («consulta Datalog») se diseñaron tras el spike R1 apuntando a un evaluador Clojure in-process.
  No está definido si:
  (a) Wittgenstein se mantiene en Python y se invoca como proceso externo (protocolo de adaptadores de `11`, decisión 19).
  (b) Toda la lógica de deducción contextual de Matrix se reimplementa en Clojure dentro de `kimun.graph`.
  Esta falta de definición bloquea el alcance del spec de G1 y la interfaz de datos entre M y G.
- **Qué debería verificarse:**
  Decisión explícita del dueño sobre la frontera de proceso de la capa G antes de redactar G1.

---

### H8 · Desconexión del Board legacy (`desk/tasks/Board.md`)
- **Ruta y líneas:**
  - [`desk/tasks/Board.md:1-60`](file:///home/jp/proyectos/kimun/desk/tasks/Board.md#L1-L60)
  - [`AGENTS.md:50-53`](file:///home/jp/proyectos/kimun/AGENTS.md#L50-L53)
  - [`docs/v2/12-ecosistema-y-pendientes.md:63`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L63)
- **Estado:** Pendiente documentado / Riesgo operacional para agentes.
- **Detalle:**
  `AGENTS.md` instruye a los agentes leer `desk/tasks/Board.md` en el orden de lectura previo a iniciar tareas. Sin embargo, `Board.md` mantiene 7 tareas de la fase previa a v2 (`ulid-monotonicity`, `node-host-parity`, `contention-test-for-heads-commit`, etc.) y ninguna de las tareas vigentes del grafo de `12 §1` (K1–K8, P1, M1, G1).
  El propio `12 §1` advierte: `«desk/tasks/Board.md no es editable por CLI»`. Mantenerlo como paso 6 obligatorio en `AGENTS.md` induce a agentes a priorizar tareas inactivas o desfasadas.
- **Qué debería verificarse:**
  Actualizar `AGENTS.md` para aclarar que la autoridad de pendientes activos reside exclusivamente en `docs/v2/12-ecosistema-y-pendientes.md §1`, y archivar o marcar `Board.md` como histórico hasta la llegada de M2.

---

### H9 · Intersección del bug del ancla externa (`pi-bugs.md` F2) con K2a/K2b
- **Ruta y líneas:**
  - `runs/research/2026-10-13/concilio/pi-bugs.md:30-56` (F2: ancla externa siempre `orphan`)
  - [`src/kimun/kernel/anchor.cljc:83`](file:///home/jp/proyectos/kimun/src/kimun/kernel/anchor.cljc#L83)
  - [`src/kimun/surface/docs.cljc:448-449`](file:///home/jp/proyectos/kimun/src/kimun/surface/docs.cljc#L448-L449)
  - [`docs/v2/02-sustrato-computacional.md:98, 126`](file:///home/jp/proyectos/kimun/docs/v2/02-sustrato-computacional.md#L98) (§2.1, §3)
- **Estado:** Bug comprobable / Intersección de diseño con el backlog.
- **Detalle:**
  El informe de pi constata que `:sign/:external` nunca se añade al árbol de posiciones (carece de arista `:ownership`), por lo que `anchor/states` lo considera permanentemente `:orphan` según el contrato de `02 §6.2`.
  En el contexto del backlog:
  Si K2a y K2b van a reemplazar el registro actual por un Merkle por ruta sobre lo trackeado y eliminar las 3 aristas redundantes por documento (entre ellas `reference root->external`), parchear hoy `anchor.cljc` o `docs.cljc` para insertar `:external` en un árbol ficticio es trabajo de corta vida.
- **Qué debería verificarse:**
  Tratar F2 no como un parche local de la surface, sino como un insumo directo para la especificación del nuevo registro de K2a/K2b.

---

## 3. Matriz de estado y acciones recomendadas

| ID | Hallazgo | Clasificación | Impacto | Acción recomendada |
|---|---|---|---|---|
| **H1** | K2a vs K2b/K8/D0 (Store estable) | Contradicción / Dependencia oculta | Alto (riesgo de formato intermedio) | Hacer que K2a dependa formalmente de K8; esperar D0 antes de tocar mmaps/aristas en K2b |
| **H2** | K3 sin perfil de clase ni S1 | Dependencia oculta | Medio | Condicionar K3 a M1 (spec 16 modelos/clases) y S1 (parser estable) |
| **H3** | F25: Fallo de atomicidad en CLI | Bug comprobable / Riesgo arquitectónico | Alto (inversión de autoridad store/archivo) | Desacoplar de C1 y crear tarea prioritaria para atomic write con before-image |
| **H4** | K6 vs S1: Caché parser-version hardcodeada | Bug comprobable / Riesgo de falso diagnóstico | Alto | Resolver K6 (digest de contrato de parse) antes de conmutar default de S1 |
| **H5** | Cuello de botella en `kimun.surface.docs` | Riesgo de colisión en P1 | Medio | Dividir `docs.cljc` en resolver de archivos/caché base y gestión tipada de modelos |
| **H6** | Inconsistencias documentales (01, 14, 05, 06) | Contradicción documental abierta | Medio | Resolver en DOC1 en una sola pasada editorial |
| **H7** | Ambigüedad Clojure vs Python en G1/G2 | Pendiente no especificado | Alto (alcance de capa G) | Solicitar al dueño decisión sobre frontera nativa vs interproceso |
| **H8** | Desfase de `Board.md` frente a 12 §1 | Deuda operacional | Bajo | Actualizar `AGENTS.md` y archivar `Board.md` |
| **H9** | Ancla externa orphan (pi F2) y K2a | Bug comprobable / Intersección backlog | Medio | Integrar resolución de F2 en el diseño de K2a/K2b |
