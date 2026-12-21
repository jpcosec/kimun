---
estado: vigente
posee: mapa de dependencias de pendientes abiertos y ecosistema
fuentes: [desk/, drafts/plan-producto.md]
al: 2026-12-21
---

# Ecosistema y pendientes

Pendientes abiertos de kimun, quién usa sldb v1 y qué es `wittgenstein` (motor de la capa G). El
estado y las decisiones vigentes están en `05-estado.md`; el trabajo ejecutable, en `desk/`
(`deskops list tasks`); el orden de trabajo, en `drafts/plan-producto.md`.

## 1. Pendientes en kimun

No hay prioridades: se elige trabajo cuyas dependencias estén cumplidas. **Invariantes que ningún
trabajo puede romper:** `bb lint` y `bb test` en verde, `bin/kimun include check` limpio, todo
`bb`/script pesado bajo `memcap` (`AGENTS.md`); `bb oracle` (ids canónicos) solo cambia dentro de
`K1`, y a propósito.

- **Rehacer git está diferido** (dueño, 2026-11-15, `drafts/sesion-2026-11-15.md §11`): kimun usa
  git para saber qué archivo cambió y solo monitorea por su cuenta dentro de los archivos, lo
  anclado. No se construye un árbol Merkle por ruta ni revisiones propias hasta que el dueño lo
  reabra.
- **La paridad con sldb v1 está suspendida** (dueño, 2026-11-15, `drafts/sesion-2026-11-15.md §8`):
  un corte que cambie el comportamiento a propósito ajusta lo que lo fija diciéndolo.

| id | trabajo | depende de | dónde está descrito |
|---|---|---|---|
| D0 | contrato S–M derivado por el concilio, sin pregunta pendiente al dueño: la unidad es el hecho detectado con identidad propia; el anclaje es su referencia vigente; la continuidad uno a uno conserva la unidad y lo demás crea unidades nuevas con linaje declarado (reglas = inferencias del concilio) | — | `14 §21`, decisión 46 |
| K1 | implementar el contrato D0 sobre las declaraciones: unidades con identidad propia, estados `anchored\|mutated\|ambiguous\|missing` con candidatos, cierre y linaje, mover entre documentos, copiar/dividir/fusionar | D0 | `14 §21` |
| M1 | modelos de anclaje y de generación con selector EDN sobre tree-sitter y herencia de clases (spec `16-modelos-como-subgrafos.md`) | K1 | `16-modelos-como-subgrafos.md`, `14 §18` |
| M2 | los documentos que generaba SLDB pasan a ser materializaciones desde modelos; los documentos fuente del desk son fuentes como en cualquier proyecto (dueño, 2026-11-15) | M1 | `drafts/sesion-2026-11-15.md §4`, `desk/`, `kimun.include.edn` |
| S2 | anclas como extremo de aristas y mapeo de code points a grafemas para el productor externo | K1 | `14 §13` |
| G1 | capa G: leer fuentes (paper, wittgenstein, Tractatus) y reescribir el spec sobre sentido × verdad; en el drawer (dueño, 2026-12-16: «no es trabajo inmediato») | K1, D-G, M1 | `desk/drawer/tasks/task-g1-…`, `drafts/capa-g-dudas.md` |
| G3 | embeddings opcionales en la búsqueda (modelo multilingüe), se ofrecen y se usan apenas estén activos | G1 | decisión 38; tarea del desk |
| K7 | licencia de inferencia y ruteo separada del alcance de búsqueda (enlaces y tags globales no autorizan cruces de contexto) | G1 | `14 §5` |
| RS1 | copiar la funcionalidad de la suite SLDB_1 (no importar su código como plugins); lo desbloquea definir qué es un plugin para kimun. El reemplazo de sldb está diferido (dueño, 2026-12-12) | M1, K1 | decisión 47, `runs/research/2026-11-15/reemplazo-sldb/preparacion.md` |

### Deuda de diseño

- **Composiciones del descriptor de modelos:** la clave de v1 es `:py/compositions`, aceptada junto
  a `:compositions`.
- **Fuera del perfil Markdown:** `_` como énfasis, tablas, footnotes e imágenes (`04 §11`).
- **Tree-sitter:** falta el parseo de código como superficie de modelos y la fase 3 (ids de nodo del
  CST como anclas); ver `04 §11.2`.

## 2. Consumidores y superficies

El contrato de superficie por consumidor (deskops, pron, graph_ui, specIR/spec2viz) es
`18-superficie-para-consumidores.md`. kimun no tiene consumidores en código: aparece solo en
documentos. Los stores de sldb v1 siguen en v1 (decisión 18), y las UIs por HTTP son lo más barato
de mover: `kimun serve` usa el mismo puerto (8787) y casi las mismas rutas que `sldb serve`.

## 3. wittgenstein: motor de G (no almacén)

La capa G (hechos, contextos, verdad y sentido) es un **paquete aparte de kimun sobre la base**
(decisión 43, `14 §19`); wittgenstein es su **productor y evaluador**, no su almacén (`14 §11`).

`/home/jp/proyectos/wittgenstein` (Python): texto → contextos y signos locales con offsets →
declaraciones `(R a b) @ctx` → un WiGame por (contexto, relación) con matriz de verdad V_i y de
sentido S_i (Sinn/Sinnlos/Unsinnig) → reglas `(if …)` y deducción (I*) → convergencia entre
contextos (identidad propuesta por implicación entre configuraciones, nunca por string) →
curaduría. Cada hecho lleva evidencia
`{prov:[{document_id, span, extractor, confidence}], tier, curation, derived_from, history}`.
Runtime de S-expressions. Diseño que manda: `matrix-shrdlu-spec/specs/convergence.md`.

Desajustes con kimun: evidencia dentro del hecho (kimun la quiere en aristas); ids aleatorios (salvo
`tools/kb/store.py` y el legado `hashed_tractatus`, que ya hashean contenido); offsets en code
points sobre el documento entero vs grafemas por hoja; `:proposition` sin formas anidadas;
verdad y sentido sin lugar en el triple; símbolos atados al idioma (`she@Q7186`) y relaciones
en inglés.

Estado del repo: raíz sin commits, falta `MIGRATION.md`, no existe el layout del README, las
dos líneas del motor (`W1`: `matrix-shrdlu-spec`, `f13c67d`, capacidades `C01–C20`; `W2`:
`Matrix/Matrix`, `f016c75`, capacidades `C21–C28`) no están reconciliadas (sí comparten historia vía
`origin/main`, contra lo que dice el README); persistencia mínima (un YAML por WiGame).

El contrato completo de inclusión entre ambas líneas está fijado en
[`docs/v2/tests/wittgenstein-manifest.md`](tests/wittgenstein-manifest.md) (respaldo legible por
máquina en `test/fixtures/wittgenstein/manifest.edn`, 28 capacidades: `25 required`, `3 deferred`,
`5` exclusiones transversales `X01–X05`):

- **Línea `W1` (`C01–C20`):** extracción con offsets, símbolo contextual (`s = (w, c)`), descomposición
  offline (`:proposed`), `WiGame` por `(contexto, relación)`, `Li`/`Vi`/`Si`, álgebra relacional,
  fórmulas anidadas, deducción, runtime (`retract`/`why`/`ambiguity`/`define`), evidencia multi-cita,
  rutas de contexto, `CHIC`, convergencia/proyección dirigida, mantenimiento (`C_k`/`D_i`), métricas
  SIA tras protocolo externo, `ask` con `Si`, arnés corpus (`memcap`) y snapshot lógico (`C20`).
  Solo el diálogo REPL completo en prosa (`C18`) queda diferido; su contrato API/sesión pasa a
  `T13` y la vista mínima del circuito y de las señales sigue siendo requerida en *Operación y vista* (§1).
- **Línea `W2` (`C21–C28`):** axiomas de orden estricto y total (`C21`), enrutamiento por término medio
  objeto→sujeto (`C22`), `shape_guard` lógico (`C23`), ensamblado hipertensor/partición (`C24`,
  diferido como opt-in bajo `memcap` sin obligar matriz global `p×p` por decisión 26), esquemas de
  reglas con variables y grounding finito (`C25`), reflexión controlada `rel:`/`ctx:` (`C26`), emisión
  determinista desde instancia (`C27`) e importadores OWL/UNL/legacy (`C28`, diferidos hasta
  seleccionar consumidor).
- **Exclusiones deliberadas (`X01–X05`):** kernels globales legacy, causalidad experimental
  (`appendix_causality`), layout YAML ad-hoc e IDs aleatorios como autoridad, equivalencia textual de
  prosa REPL y defectos conocidos de `W1`/`W2` (`F06`, `F13`, `F14`, `F15`, `F16`, `F17`).

Pendiente de kimun: el adaptador que lee S/M de kimun y escribe hechos G con evidencia en
aristas, y el diseño de esa frontera (decisión 19, `05-estado.md §3`).

## 4. Ecosistema sldb v1

- **v1 sigue en v1** (decisión 18): los consumidores no se migran por ahora. Detalle:
  `05-estado.md §3`.
- **Pendiente en el repo de sldb v1** (su propia inbox): el store `.sldb` no se versiona; hay que
  sacar shards e índice de git (`f9047b5`).
