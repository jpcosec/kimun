# Reconciliación (Claude) — posturas Pi, agy y Claude

Fecha: 2026-10-13. Leídas `postura-pi.md`, `postura-agy.md`, `postura-claude.md`. No reescribo
posturas ni los dos maestros. Las citas de `12 §1` son del fichero a 2026-10-13
(`docs/v2/12-ecosistema-y-pendientes.md`, líneas indicadas).

## 1. Cita exacta de las dependencias (`12 §1`, columna "depende de")

| línea | id | texto literal |
|---|---|---|
| 21 | D0 | `—` |
| 22 | K1 | `D0` |
| 23 | K2a | `—` |
| 24 | K2b | `K1, K2a` |
| 25 | K3 | `—` |
| 26–27 | K4, K5 | `K2a` |
| 28 | P1 | `— (archivos disjuntos de K2a/K3 salvo kimun.surface.docs: coordinar)` |
| 29 | M1 | `— (spec); implementación ← P1, K1` |
| 30 | M2 | `M1` |
| 31 | S1 | `—` |
| 32 | S2 | `K1` |
| 33 | G1 | `D0, D-G, M1, T01` |
| 34–35 | G2, G3 | `G1` · `G1, K2a` |
| 36 | C1 | `—` |
| 37 | C2 | `K2a, P1` |
| 38 | T01 | `— (documentación)` |
| 39 | K6 | `—` |
| 40 | K7 | `G1` |
| 41 | K8 | `— (alinear con K2a)` |
| 42 | DOC1 | `—` |
| 11 | regla | "No hay prioridades: todo lo de esta lista se hace. El grafo dice qué depende de qué" |
| 46–47 | paralelo | "En paralelo hoy, sin esperar al dueño: T01, K2a, K3, K6, K8, P1 (coordinando `kimun.surface.docs`), M1 (spec), S1, C1 (más F25: before-image de la escritura del source), DOC1. Esperan a D0: K1, K2b, S2, G1 y lo que cuelga de ellos." |

## 2. Errores factuales a corregir

1. **`postura-agy.md §2.1`** cita `12 §1` como *«M1 depende de P1 (desacople de surface/docs.cljc)
   y K1 (identidad de nodos según D0)»* y lo ancla en la línea 28. El texto real (línea 29) es
   `— (spec); implementación ← P1, K1`; la línea 28 es P1. La conclusión de agy (spec ya,
   P1 antes de M1-impl) **sí** coincide con el literal; solo la cita es inexacta.
2. **`postura-agy.md §2.2`** afirma que *«K2a indica “depende de alinear con K8”»*. K2a (línea 23)
   dice `—`; solo K8 (línea 41) dice "alinear con K2a". La relación es unidireccional en el
   backlog.
3. **`postura-agy.md §2.2`** introduce el esquema `source-path -> source-sha -> parse-digest`
   como estructura del Merkle. Es la propuesta que `control-calidad.md` retiró del borrador
   `gaps-roadmap-review.md`; no está en `14 §20` ni en ningún doc dueño. Debe ir etiquetada
   [PROPUESTA] o retirarse.
4. **`roadmap-produccion.md §2` fila K3** ("M1 (perfil) + K2a") la contradicen las tres posturas
   y el propio roadmap §5; Pi `cross-review-pi.md §B.5` ya lo señaló. No hay arista K3→K2a en
   el backlog ni razón técnica (el registro por documento ya existe en formato 4, `10 §11`).
5. **`roadmap-produccion.md §2` fila S2** ("D0 + S1 + K6"): el backlog dice `K1` (línea 32).
   Sustituir D0 por K1 pierde el eslabón (Pi §B.6).
6. Menor: `postura-agy.md §2.1` enlaza `14 §18` en la línea 450; §18 empieza en 393 y 450 cae en
   §19. No cambia el fondo.

Ninguna postura afirma haber ejecutado suites ni da por respondida D0, D-G o PROD-0.

## 3. Consenso real (las tres posturas, con el backlog literal)

| punto | acuerdo | base |
|---|---|---|
| M1/P1 | spec 16 **ya**, sin esperar P1 ni D0; P1 (regla de anillo + partir `surface/docs.cljc`) **antes** de M1-impl; M1-impl tras P1 y K1 | `12 §1` l.29; Pi §2.1; agy §2.1; Claude §1 |
| K8/K2a | K8 es **entrada de diseño** de K2a; el formato de store se congela una vez (no "formato 4.5"); K2b espera K1 (D0) + K2a | `12 §1` l.23-24, 41; Pi §2.2; agy §2.2; Claude §2 |
| S1/K3/K6 | K3 **no** depende de S1; depende del perfil genérico (spec 16) y de K6; S1 solo si el perfil se define sobre el CST del pod; **K6 antes** de conmutar el default de `KIMUN_PARSER` | Pi §2.3; agy §2.3; Claude §3; `cross-review-pi.md §B.5` |
| rebuild/upgrade | rebuild (`include build --rebuild`) como **política operativa vigente** (decisión 18, `10 §11`); la política de migración GA es gate del dueño; `stores upgrade` se conserva donde no cambian ids | Pi §2.4; agy §2.4; Claude §4 |
| primer release | dos cortes: local S/M sin G, G después (tras D-G); el alcance es gate PROD-0; `08 §6` gate humano se mantiene | Pi §2.5; agy §2.5; Claude §5 |
| cierre | `03 §5` + `AGENTS.md`: fixture + propiedades + negativos, `bb lint/test/oracle`, paridad `--strict`, `include check`, log en `runs/subagents/<run>/validation.log`, commit con trailer | las tres |
| gates sin D0 | F25/C1 con fallo inyectado; pod en CI y pinado; `:schema-version`; HTTP: separar lo implementado de lo faltante; toolchain Python/Rust declarado | Pi §4; agy §3–§4; Claude `producto-operacion-review §9` |

## 4. Desacuerdos que quedan (y cómo cerrarlos)

1. **¿Se piden aristas nuevas en `12 §1`?** Claude propone pedir al dueño `K8→K2a`, `K6→S1(default)`,
   `M1→K3`; Pi prefiere no tocar el backlog y dejarlas como "input de diseño" en los specs
   (`spec-final §5.4`); agy no se pronuncia. **Cierre:** ambas caben; la decisión es del dueño.
   Texto compartido: "las posturas coinciden en el orden; el backlog solo cambia si el dueño lo
   acepta".
2. **Alcance del corte 1.** agy incluye K2a (Merkle por ruta), spec 16 implementado y F25; Pi lo
   pone "tras C/D" (K1, M1-impl); Claude lo admite con el formato actual si hay `:schema-version`
   e ids opacos, o tras D0. **Cierre:** es exactamente PROD-0; las tres lo marcan gate del dueño.
   Nota: las tres sitúan el corte 1 **después de D0** en su variante principal; la variante
   "antes de D0 con ids opacos" es solo de Claude y queda como opción, no recomendación.
3. **Publicación sin pod en macOS/Windows.** Solo Claude lo plantea (`producto-operacion-review
   §11.2`); Pi pregunta si basta `parse-native`. **Cierre:** pregunta al dueño; técnicamente
   `parse-native` es el oráculo (`04 §11.2`), así que un bundle sin pod es funcional.

## 5. Recomendación de secuencia (por dependencias; sin prioridad)

1. **Hoy, en paralelo** (`12 §1` l.46): DOC1 (incluye correcciones de §2), T01, K6, contrato K8,
   spec 16, S1 (sin conmutar default), C1/F25 con diseño de prueba de fallo, P1a (anillo + split
   de `docs.cljc`), diseño/prototipo de K2a con K8 como entrada.
2. **Tras lo anterior, sin D0:** K8 impl + K2a impl con formato congelado una vez; P1b (mover
   namespaces a `kimun.graph.*`); adaptar `LazyMaps`/`ObjectCache`/`commit-tx!` (Pi §C.9).
3. **Tras D0:** K1, K2b, S2, nuevo oráculo; luego M1-impl, K3, M2.
4. **Tras D-G (+ D0, M1, T01):** G1 → K7, G2, G3.
5. **Release:** corte 1 cuando PROD-0 lo defina y se cumplan los gates sin D0 de §3 más K1 (o la
   opción "ids opacos" si el dueño la elige); corte 2 tras G.

## 6. Texto de acuerdo compartido (propuesto para firmar)

> **Acuerdo del concilio de producción (2026-10-13).**
> 1. El backlog `docs/v2/12 §1` no tiene prioridades; esta secuencia ordena por dependencias y
>    no las crea. Las únicas dependencias son las de la columna "depende de" (líneas 21–42).
> 2. Gates del dueño, **no respondidos**: D0 (identidad), D-G (verdad/sentido), PROD-0 (alcance
>    y forma del primer release). Propuestas de gate adicionales, **no respondidas**: dónde vive
>    el perfil genérico; frontera de proceso de G; semántica de `models define` sobre nombre
>    existente; política de migración GA.
> 3. Sin esperar al dueño: T01, DOC1, K6, K8 (contrato), spec 16, S1 sin cambio de default,
>    C1/F25 con prueba de fallo, P1a (anillo + partición de `surface/docs.cljc`), diseño de K2a
>    con K8 como entrada.
> 4. Secuencia acordada como propuesta: spec 16 antes de P1b y de M1-impl; K8 antes de congelar
>    K2a; K6 antes de conmutar `KIMUN_PARSER`; K3 tras perfil (spec 16) y K6, no tras S1 ni K2a;
>    K1/K2b/S2/G1 tras sus gates.
> 5. Rebuild es la política operativa vigente por decisión 18; no es la política de migración GA.
> 6. Primer release local S/M sin G, sujeto a PROD-0 y al gate humano de `08 §6`; G en release
>    posterior tras D-G.
> 7. Toda tarea cierra con `03 §5` + `AGENTS.md` (evidencia en `runs/subagents/`, commit con
>    trailer). Los maestros se corrigen según §2 antes de presentarse al dueño.
