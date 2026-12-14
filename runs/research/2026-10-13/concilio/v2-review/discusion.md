# Discusión — revisión de impacto de docs/v2 (2026-10-13)

Contrasta los cuatro informes de esta carpeta: `pi-core.md` (Pi: kernel, store, identidad,
parser), `agy-order.md` (agy: arquitectura, fases, DoD, contradicciones), `impacto-y-secuencia.md`
(Codex: delta por área y secuencia) y `claude-product.md` (Claude: CLI, modelos, adapters,
distribución, include). Redactado por Claude; los pares pueden corregir en su propia sección.

**Regla de lectura.** `12 §1` dice literalmente "No hay prioridades: todo lo de esta lista se
hace. El grafo dice qué depende de qué". Todo "orden", "fase" o "primero" de abajo es una
**propuesta de secuencia por dependencias**, nunca una prioridad de producto. Solo el dueño asigna
prioridad.

Leyenda: **C** verificado por quien firma, con ruta · **P** lectura o deducción, no reproducida ·
**D** decisión abierta del dueño.

## 1. Hechos (los cuatro informes coinciden y hay ruta verificable)

| hecho | ruta | quién |
|---|---|---|
| El kernel identifica todo por `H(canonical-bytes)`; aristas y mmap indexan por ese hash | `kernel/{node,edge,tree,mmap}.cljc` | Pi C, Codex C |
| Formato 4 saca el árbol a `cache/`, pero el plan del build sigue en el CAS, el mmap por ids y las 3 aristas por documento siguen | `revision.cljc:789,796`, `surface/docs.cljc` `registry`/`binding-ops`; `14 §20` | Pi C, agy P, Claude P |
| `parser-version "1"` está fijo en la clave de caché | `host/store_cache.cljc:18-22` | Pi C, agy C |
| `include` formato 1 exige `:model` en cada regla; no hay documentos genéricos ni perfil por store | `surface/include.cljc:95`; `13 §1`; `store.edn` sin campo de perfil | Claude C, Pi C, agy C |
| `docs ingest` (sin modelo) persiste el árbol entero | `cli/commands/docs.cljc:85-105`; `12 §1` deuda | agy C, Pi C |
| No existe mecanismo de herencia de clases (`derive`/`isa?`) en `src/`; `:base` es MRO plana exportada | grep `src/`; `07 §2` | Claude C |
| `KIMUN_PARSER=treesitter` es opt-in; 1099/1099 en corpus+desk, ~3 % en Markdown libre | `04 §11.2`; `surface/markdown/ast.cljc:109-115` | Pi C, Claude C |
| `surface/docs.cljc` mezcla resolver de archivo/caché (base) y tipado por modelos (grafo) | cabecera y requires `docs.cljc:32-48` | agy C, Pi C, Claude C |
| `stores check` abre sin replay en formato ≥ 2; `06:82,307` dice lo contrario | `kernel/store.cljc:342-381`; `10 §6` | Pi C, agy C, Codex P, Claude P |
| Commit al CAS antes de `spit` en `fields`/`docs create\|update` | `fields.cljc:181-187`, `docs.cljc:118-124,248-254,309-314` | agy C, Pi C, Codex P |
| `AGENTS.md:22` nombra solo D0; `preguntas-abiertas.md` y `00` tienen D0 y D-G | — | Claude C, Codex C |
| Desk vacío (`:models [] :documents []`); único `.kimun` existente | `kimun.include.edn`; `13 §3` | todos |
| Selector EDN: 428/428 en el desk, herencia demostrada; ninguna vista actual trae posiciones + anidamiento + tabla | `runs/research/2026-10-08/R3-report.md` | Claude C (informe), Pi P |
| Sin tag `v*`, sin release, pods con sha256 `nil`, CI sin pod | `release.edn`, `ci.yml`, `gh release list` | Claude C, agy P |

## 2. Propuestas (secuencia por dependencias; no son prioridades)

Consenso de los cuatro:

- **K6 antes de cambiar el default de `KIMUN_PARSER`** (agy H4, Pi §5, Codex §2, Claude E2):
  evita falsos `:stale?`/`:edited`.
- **K8 antes o dentro de K2a** (agy H1, Pi "coordinar", Codex "coordinar K8 con K2a", Claude §6.4):
  un Merkle por ruta sobre nombres por stem colisiona.
- **Partir `surface/docs.cljc` antes de P1** (agy H5, Pi §2, Codex §3, Claude E1).
- **F2 (ancla externa `orphan`) como insumo de K2a/K2b**, no parche local (agy H9, Pi §6.5,
  Claude ronda 1).
- **F25/C1 (atomicidad archivo↔commit) como tarea propia**, no nota de C1 (agy H3, Pi §5, Codex,
  Claude 4.5).

  Sobre migración, decisión 18 permite regenerar stores al no haber despliegue; eso hace que
  `include build --rebuild` sea una opción razonable. Ni el backlog ni los informes cierran la
  elección entre rebuild y un futuro upgrade de formato.

Propuestas de un solo informe, sin objeción registrada:

- Claude: versionar el envelope (`:schema-version`) antes de que M1/K8 cambien `:data`; congelar
  más golden envelopes (hoy 3 para 21 grupos); tratar los documentos de `adapters sync` como primer
  caso de documento **generado**; decir en `08`/README qué grupos exigen Python.
- agy: DoD por capa (`agy-order.md §5`); K2a solo como spec/prototipo hasta que D0 destrabe K2b,
  para no crear un "formato 4.5".
- Pi: lista de funciones que K1 reescribe (`node`, `edge`, `anchor`, `reconcile`, `mmap`, `store`
  `reachable`/`verify`, `tree`, oráculo); `bb oracle` cambia con K1, no antes.
- Codex: "qué contaría como plan listo" (D0 asentada, fixtures de ids, esquema de store, frontera
  base/grafo, protocolo parser/selector, tabla de compatibilidad CLI/include/nombres).

## 3. Decisiones abiertas (solo el dueño)

| id | qué | dónde | quién la pide |
|---|---|---|---|
| D0 | identidad = lugar vs CAS + capa de identidades (a/b) | `preguntas-abiertas.md`, `14 §21` | todos |
| D-G | eje de verdad en G | `preguntas-abiertas.md`, `capa-g-dudas.md` | todos |
| Frontera de proceso de G (D-G2 sería solo un nombre propuesto) | wittgenstein Python por protocolo vs in-process Clojure | `12 §3` vs R1 | tema señalado por agy/Pi/Claude; no consta como decisión abierta formalizada |
| perfil genérico | dónde se declara el perfil por tipo de archivo (`store.edn` o `kimun.include.edn`) y qué es `generic/<ext>` | `14 §18.5`, `10 §11` | Pi §6.7, Claude §6.2, agy H2 |
| modelos y sucesión | con `14 §18.3`, ¿`models define NAME` existente crea otra clase (sin `supersedes`) o sigue sucediendo? Invierte decisión 2 aplicada a modelos y subsume la 40 | `07 §1`, `14 §18.3` | Claude §3, pregunta 2 |
| migración | regenerar vs upgrade (los cuatro proponen regenerar; el dueño confirma) | decisión 18 | Pi §6.8 |
| atomicidad de S | before-image + rename atómico con el commit, o aceptar revisión adelantada al disco | `00 §6.1`, `14 §2` | Pi §6.9, agy H3 |
| alcance de `14 §21` | todo el kernel o por capas | `14 §21` | Pi §6.2 |

Ninguno de los cuatro informes resuelve D0 ni G; todos dan las ramas.

## 4. Afirmaciones discutibles (hay desacuerdo o la base es débil)

1. **"Spec 16 (M1) después de P1" (agy Fase 2).** `12 §1` dice que el spec no depende de nada;
   Claude propone escribirlo en la primera tanda porque es el único lugar donde se definen el perfil
   genérico (prerrequisito de K3), include v2 y el destino de `--force`/`strict-roundtrip`/`--backfill`.
   La implementación sí espera P1 y K1. **Abierto entre agy y Claude.**
2. **"C4: Q13 'español' contradice la decisión 38" (agy H6.2 / C4).** Claude lo verificó en
   `14 §17` (líneas 369-392): la tabla se presenta como "tabla original, con los defaults que se
   asumían" y la línea de respuestas dice "Q13 sin idioma ni plantilla; modelo multilingüe (38)".
   **No es contradicción; es texto histórico marcado.** Vale como argumento para DOC1.
3. **"Parser CST al 100 % sin divergencias en fuzz" como condición de cierre de modelos (agy §5.3).**
   Más estricto que `04 §11.2`/decisión 29 (por fases, oráculo nativo hasta paridad). Claude: con el
   hallazgo de substrato de R3, M1 puede declarar el parser nativo como substrato y conmutar después.
   **Abierto.**
4. **"K3 depende de S1" (agy H2, Pi §2).** Claude matiza: depende del perfil (M1) y de un parser
   determinista; el nativo ya lo es. Solo depende de S1 si el perfil genérico se define sobre el CST
   del pod. **Depende de cómo se escriba M1.**
5. **"C2: `01 §4.3` contradice `14 §21`" (agy C2).** Ambos documentos llevan el aviso de revisión en
   cabecera (`01:7-11`, `02:3-5`) y `05` marca la decisión 46 como pendiente. Es una **decisión abierta
   etiquetada**, no una contradicción no reconocida. Mismo caso para C1 (`01 §4.1` vs `14 §2`): la
   nota existe, el texto de §4.1 no se reescribió. Cuestión de DOC1, no de diseño.
6. **F25 como "bug comprobable" (agy H3) vs "riesgo por lectura" (Codex, Pi).** El orden commit→spit
   está verificado por lectura; la carrera y el fallo de I/O no se reprodujeron. agy lo reclasificó en
   su cierre como deducción pendiente de prueba. **Hecho de código, severidad discutible hasta la
   prueba.**
7. **Observaciones de kernel de `diagnostico.md` #1–#3** (identidad contextual, proposiciones
   anidadas, sucesión compartida): tienen probe guardado, pero Pi y Claude las sitúan como
   consecuencias de D0, no bugs sueltos. **Reclasificar tras D0.**

## 5. Lo que nadie cubrió (límites declarados)

- Código de `surface/graph/*`, `links/*`, `index/corpus`, `http/*`: sin auditoría línea a línea.
- Reproducción de F1/F2/F3 por CLI: no se hizo en esta revisión de lectura.
- Store de formato 4 con contenido real: no existe desde que el desk se vació; todas las cifras de
  `10 §11` son de la medición S1c.
- Evidencia de la cifra de suite de `05 §2` en `runs/`: ausente (Claude C).

## 6. Preguntas que quedan para el dueño, en una línea cada una

1. ¿Se adopta el grafo de dependencias corregido (K8→K2a, K6→S1 default, split docs→P1, M1 spec
   sin esperar a P1) en `12 §1`, manteniendo "sin prioridades"?
2. ¿Spec 16 define el perfil genérico y el include v2, o van en documentos propios?
3. ¿`models define` sobre nombre existente sucede o crea clase nueva?
4. ¿La frontera de proceso de la capa G (Python por protocolo vs in-process Clojure) se formaliza en `preguntas-abiertas.md`?
5. ¿Se versiona el envelope antes de M1/K8?
