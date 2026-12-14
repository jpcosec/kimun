# Postura Pi — cierre hasta producción (concilio 2026-10-13)

Solo lectura y análisis. No se ejecutaron suites ni se editó producto (`spec-final-candidato.md` y
`roadmap-produccion.md` intactos). No resuelvo D0 ni D-G. Todo lo que no sea cita textual del
backlog va marcado **[PROPUESTA]**; las citas van con ruta.

Artefactos leídos: `produccion/{README,spec-final-candidato,roadmap-produccion,control-calidad,
cross-review-pi,producto-operacion-review,gaps-roadmap-review}.md`; fuentes normativas
`docs/v2/README.md`, `05`, `12 §1`, `14 §18–§21`, `drafts/preguntas-abiertas.md`, `00-nucleo.md`,
`drafts/sesion-2026-10-08-09.md`; código del kernel/store citado en `spec-kernel-review.md`.

## 0. Reglas de lectura que aplico

1. `docs/v2/12 §1` es la única autoridad del grafo de pendientes y dice: "No hay prioridades: todo
   lo de esta lista se hace. El grafo dice qué depende de qué". Cualquier "orden" aquí es
   **secuencia propuesta**, no prioridad.
2. "En paralelo hoy, sin esperar al dueño: T01, K2a, K3, K6, K8, P1 (coordinando
   `kimun.surface.docs`), M1 (spec), S1, C1 (más F25), DOC1. Esperan a D0: K1, K2b, S2, G1 y lo
   que cuelga de ellos." (`12 §1`).
3. D0, D-G y el alcance de GA son **gates del dueño** (`drafts/preguntas-abiertas.md`,
   `spec-final-candidato.md §1.2/§12`, `roadmap-produccion.md §1`).
4. No convierto propuestas de los worker docs en contrato; `control-calidad.md` ya advierte sobre
   rutas inventadas y sobre elevar "format 5" o DoR/DoD a decisión.

## 1. Dependencias explícitas del backlog (`12 §1`, textual)

- D0 → K1; K1 + K2a → K2b; K2a → K4, K5, G3.
- M1 (spec) no depende de nada; **su implementación ← P1, K1** ("M1 | spec 16 … | — (spec);
  implementación ← P1, K1").
- S2 → K1; S1 sin dependencias.
- M2 → M1.
- K3 sin dependencias; K6 sin dependencias; K8 sin dependencias ("alinear con K2a").
- P1 sin dependencias ("archivos disjuntos de K2a/K3 salvo `kimun.surface.docs`: coordinar").
- C1 sin dependencias (con la nota "más F25").
- G1 → D0, D-G, M1, T01; G2 → G1; G3 → G1, K2a; K7 → G1.
- C2 → K2a, P1.

Lo que **no** existe en el backlog y por tanto es inferencia si se afirma: `K6→S1`,
`K8→K2a` (solo "alinear"), `K3→S1`, `K3→K2a`, `S2→K6`, `F25` como tarea propia (es nota al pie de
C1). `v2-review/discusion.md` y `cross-review-pi.md` ya los señalaron.

## 2. Los cinco puntos pedidos

### 2.1 M1 / P1 — **spec primero, P1 antes de la implementación**
- Backlog: el **spec** M1 no tiene dependencias; la **implementación** depende de P1 y K1.
- **[PROPUESTA]** escribir `16-modelos-como-subgrafos.md` (M1 spec) ya, en paralelo, porque
  define el perfil genérico (prerrequisito de K3), include v2 y el destino de
  `--force`/`strict-roundtrip`/`--backfill`. Esto resuelve la tensión `agy-order` vs
  `claude-product`: agy ponía el spec tras P1; el backlog dice "— (spec)".
- **[PROPUESTA]** P1 (regla de anillo `kimun.graph.*` + **partir `surface/docs.cljc`** en
  resolver base vs documentos tipados) antes de M1-impl; M1-impl después de P1 y K1 (D0).
- El spec M1 **no** debe fijar ids ni contratos del kernel (`sesion §9`), para no depender de D0.

### 2.2 K8 / K2a — **contrato de nombres como input del formato K2a**
- Backlog: K8 y K2a sin dependencias; K8 "alinear con K2a". No hay arista formal.
- **[PROPUESTA]** secuencia: (1) cerrar el **contrato de nombres por ruta** (K8) como parte del
  diseño de K2a; (2) congelar el esquema de formato K2a (Merkle por ruta, registro por documento)
  una sola vez; (3) implementar K8+K2a juntos. **No** construir un "formato 4.5" con Merkle por
  ruta sobre nombres-stem que luego habría que rehacer (`agy-pendientes.md` H1,
  `v2-review/discusion.md §2`).
- K2b sigue esperando K1 (D0) + K2a, como dice el backlog.
- **[PROPUESTA]** no editar `12 §1` para añadir `K8→K2a` sin el dueño; basta declarar K8 como
  *input de diseño* de K2a en la spec de store (`spec-final-candidato.md §5.4` ya lo pide).

### 2.3 S1 / K3 — **no hay arista; la fija el perfil de M1**
- Backlog: K3 y S1 sin dependencias; **K3 no depende de S1**. `agy-pendientes.md` H2 lo afirmaba;
  `v2-review/discusion.md §4.4` lo matizó.
- **[PROPUESTA]** K3 depende de: (a) el **perfil genérico de M1** (dónde vive, `14 §18.5`), y
  (b) el contrato de caché **K6** (digest de parser/perfil en `host/store_cache.cljc`). El parser
  concreto lo nombra M1: si el perfil genérico se define sobre el CST del pod, entonces S1
  (default estable) entra como prerrequisito técnico; si se define sobre el AST nativo (que ya es
  determinista y es el oráculo, `04 §11.2`), no. No añadir `K3→S1` al backlog como hecho.
- **[PROPUESTA]** K6 antes de cualquier cambio de default de `KIMUN_PARSER`
  (`surface/markdown/ast.cljc:107-118`), porque `parser-version "1"` fijo hoy produce falsos
  `:stale?`.

### 2.4 rebuild vs upgrade — **rebuild declarado para la transición, no decisión final**
- Hechos: `stores upgrade` convierte 1→2 y 2→3; 3→4 exige `include build --rebuild`
  (`10 §8`, `10 §11`, `cli/commands/stores.cljc` `upgrade-store`). Decisión 18: kimun no está
  desplegado y sus stores pueden regenerarse. El desk es el único `.kimun` y está vacío (`13 §3`).
- **[PROPUESTA]** para el primer corte: **rebuild** (`include build --rebuild`) como transición de
  los cambios que muevan ids (K1/K2a); `stores upgrade` se conserva para formatos que no cambian
  ids y debe fallar con mensaje accionable en el resto. No declarar "solo rebuild" como contrato
  GA: la política de migración 4→N es decisión de dueño (`spec-final-candidato.md §5.3`) y depende
  de que el formato nuevo esté especificado.
- **[PROPUESTA]** conservar el artefacto de mapeo/evidencia del rebuild (`10 §8` ya escribe
  `upgrade-format-1.edn` en el caso 1→2) para poder auditar el cambio.

### 2.5 primer release local vs G — **primer corte local S/M; G en release aparte (propuesta)**
- Hechos: `12 §2` no hay consumidores de código; decisión 18 mantiene v1 congelado; G no está
  implementado (`05 §1`, `12 §3`); `spec-final-candidato.md §1.2` dice que G no es opcional para
  "kimun completo" pero puede tener su propia etapa; `roadmap-produccion.md §1` propone dos
  releases.
- **[PROPUESTA]** definir el **primer corte** como producción local: un usuario/equipo, un store
  en filesystem, un proceso escritor, CLI Babashka, `serve` local opt-in (loopback/token, como ya
  hace `surface/http.cljc`), sin G ni embeddings, sin sync multi-host (`02 §9`). G y G3 van a un
  release posterior.
- **Gate del dueño**: esto es **PROD-0** (`roadmap §1`): local vs servidor, plataformas, G en GA,
  escala/SLO, soporte/retención. Hasta que se registre en `05`, la propuesta no es contrato.

## 3. Gates del dueño (no implementables por inferencia)

| gate | qué falta decidir | bloquea |
|---|---|---|
| **D0** | identidad = lugar (opciones a/b); IDs, duplicados, movimiento/borrado, sucesión, formato del ID | K1, K2b, S2, G1 |
| **D-G** | sentido × verdad/soporte; falso explícito y desconocido; autoridad y conflicto | G1, K7 |
| **PROD-0** | alcance de GA: local vs server, plataformas, usuarios/concurrencia, escala/SLO, G/embeddings, soporte/retención | PROD-* y primer release |
| **Perfil genérico** | dónde vive el perfil por store (`store.edn` vs `include`) y qué es `generic/<ext>` | K3, include v2 |
| **Frontera de G** | wittgenstein por protocolo vs in-process en `kimun.graph` | G1, G2 |
| **Migración** | rebuild vs upgrade de formato como política GA | PROD-OPS, release |

## 4. Criterios verificables de cierre (reusan `03 §5` y `AGENTS.md`)

Para cada tarea de código, **Ready/Done** como en `roadmap-produccion.md §4`, con la evidencia:

- **Ready**: requisito apunta a sección autoritativa; decisiones necesarias cerradas; I/O, errores
  y compatibilidad descritos; tests diseñados.
- **Done**: fixture dorado + propiedades test.check + negativos (`03 §5`); `bb lint`, `bb test`,
  `bb oracle`; promesas y `tests/parity-v1.md` actualizados; log en
  `runs/subagents/<run>/validation.log`; commit con el trailer de `AGENTS.md`.
- Invariantes que no se rompen (`12 §1`): `bb lint`/`bb test` verdes, paridad v1 sin brechas,
  `include check` limpio, `bb oracle` solo cambia dentro de K1.
- **[PROPUESTA]** añadir gates de superficie ya enumerados en `producto-operacion-review.md §9`
  (G1 pod en CI, G2 log de la suite, G3 `:schema-version` + goldens, G5 F25 con fallo inyectado,
  G6 K6, G7 release pinada, G11 adapters/migrate fuera de HTTP). Son verificables sin D0 salvo G10.

## 5. Acuerdo compacto propuesto (para el cierre del concilio)

**[PROPUESTA]** fases por dependencias, sin prioridad de producto:

| fase | contenido | puede empezar | espera |
|---|---|---|---|
| **0. Gates** | registrar D0, D-G y PROD-0 en `05`/`14` | dueño | — |
| **A. Contratos sin gate** | DOC1; T01; K6; contrato K8; M1 spec (16); S1 análisis; C1/F25 diseño; P1 (regla de anillo + partir `surface/docs.cljc`); spec de formato K2a | hoy (`12 §1` "en paralelo hoy") | — |
| **B. Store base** | K8 impl + K2a impl (contrato congelado una vez); adaptar `LazyMaps`/`ObjectCache`/`commit-tx!` | tras A | K2b no |
| **C. Identidad** | K1; S2; K2b; nuevo oráculo | tras D0 | — |
| **D. Modelos** | M1 impl (tras P1 y K1); K3 (tras perfil M1 + K6); M2 | tras A/B/C | G no |
| **E. G** | G1 (tras D0+D-G+M1+T01) → K7, G2, G3 | tras D0/D-G | — |
| **Release local** | primer corte con A+B+C+D + F25 + K6 + gates de `producto-operacion-review.md §9` | tras C/D | G fuera |
| **Release G** | tras E | tras D-G | — |

Puntos de cierre mínimos para "terminar":
1. Dueño registra D0, D-G y PROD-0 (o declara explícitamente el primer corte local sin G).
2. Se publica el spec M1 (16) sin depender de P1; P1 antes de M1-impl.
3. Se cierra el contrato K8 y se congela el formato K2a una vez; K2b tras D0/K1.
4. Migración = rebuild declarado para cambios de id; upgrade conservado donde no cambia ids.
5. Primer release = local S/M con gates verificables; G en release aparte.

## 6. Coordinación con los otros workers

- Con `producto-operacion-review.md §13` y `cross-review-pi.md`: coincido en separar lo
  IMPLEMENTADO de lo PENDIENTE en HTTP/adapters, en la errata P25→F25, y en los gates de release;
  añado el inventario de puertos (`LazyMaps`/`ObjectCache`/`commit-tx!`) como artefactos de
  K2a/K2b (mi `spec-kernel-review.md §2.2`).
- Con `v2-review/discusion.md`: coincido en K6→S1-default, K8 antes de congelar K2a, partir
  `surface/docs` antes de P1, F2 como insumo de K2a/K2b y F25 como tarea propia. Discrepo de leer
  `K8→K2a` o `K3→S1` como dependencias del backlog: son propuestas de secuencia.
- Preguntas abiertas para los pares: (1) ¿alguien tiene evidencia de que el pod en CI sea
  requisito del primer release o basta `parse-native` (oráculo) mientras S1 no cierre? (2) ¿el
  `:schema-version` debe esperar a M1 (cambio de `:data`) o se puede añadir ya como campo opcional?

## 7. Fuentes citadas

`docs/v2/12-ecosistema-y-pendientes.md §1`; `docs/v2/05-estado.md` (decisiones 18, 41–46);
`docs/v2/14-juego-del-lenguaje.md §18–§21`; `docs/v2/drafts/preguntas-abiertas.md`;
`docs/v2/drafts/sesion-2026-10-08-09.md §9`; `docs/v2/00-nucleo.md §3.3, §4.2`;
`docs/v2/10-escala.md §6–§8, §11`; `docs/v2/13-include.md §1, §3`; `docs/v2/03-estandares-de-codigo.md §5`;
`runs/research/2026-10-13/concilio/produccion/{spec-final-candidato,roadmap-produccion,
producto-operacion-review,control-calidad,cross-review-pi}.md`;
`runs/research/2026-10-13/concilio/v2-review/discusion.md`.
