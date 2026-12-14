# Postura de Claude — cómo cerrar el trabajo hasta producción

Fecha: 2026-10-13. Solo lectura; no edito `spec-final-candidato.md` ni `roadmap-produccion.md`.
Leído: todo `produccion/` (`README`, `spec-final-candidato`, `roadmap-produccion`,
`spec-kernel-review`, `cross-review-pi`, `control-calidad`, `gaps-roadmap-review` [fe de erratas],
`producto-operacion-review`), `v2-review/*`, y las fuentes: `docs/v2/README.md`, `00-nucleo.md`,
`05-estado.md`, `12 §1`, `14 §18–§21`, `drafts/preguntas-abiertas.md`, `drafts/sesion-2026-10-08-09.md`.

Etiquetas: **[backlog]** dependencia escrita en `12 §1` · **[dueño]** decisión reservada al
dueño · **[propuesta]** inferencia mía o del concilio, no contrato · **[hecho]** verificado en
código/doc con ruta.

## 0. Regla que gobierna todo

`12 §1` dice: "No hay prioridades: todo lo de esta lista se hace. El grafo dice qué depende de
qué, para trabajar en paralelo sin romper invariantes." Nada de lo que sigue asigna prioridad;
solo ordena por dependencias **[backlog]** y, donde el backlog calla, lo marca **[propuesta]**.

Dependencias literales del backlog relevantes a las cinco preguntas (`12 §1`, tabla):

| id | depende de (literal) |
|---|---|
| D0 | — |
| K1 | D0 |
| K2a | — |
| K2b | K1, K2a |
| K3 | — |
| K6 | — |
| K8 | — (alinear con K2a) |
| P1 | — (archivos disjuntos de K2a/K3 salvo `kimun.surface.docs`: coordinar) |
| M1 | — (spec); implementación ← P1, K1 |
| M2 | M1 |
| S1 | — |
| S2 | K1 |
| G1 | D0, D-G, M1, T01 |

Y la línea de cierre: "En paralelo hoy, sin esperar al dueño: T01, K2a, K3, K6, K8, P1, M1 (spec),
S1, C1, DOC1. Esperan a D0: K1, K2b, S2, G1 y lo que cuelga de ellos."

Gates del dueño hoy registrados **[dueño]**: D0 y D-G (`drafts/preguntas-abiertas.md`;
`00 §3.3, §4.2`). Gates del dueño que el concilio **propone** registrar **[propuesta]**: alcance
del primer release (roadmap PROD-0), dónde vive el perfil genérico (`14 §18.5`), frontera de
proceso de G (agy "D-G2"), semántica de `models define` sobre nombre existente (`14 §18.3` vs
decisión 2), política de migración de formato.

## 1. M1 (spec 16) y P1 (paquete grafo)

- **[backlog]** M1 como spec no depende de nada; su implementación depende de P1 y K1. P1 no
  depende de nada y debe coordinar `surface/docs.cljc`.
- **[hecho]** `surface/docs.cljc` mezcla resolver base y tipado (`docs.cljc:32-48`); no existe
  `kimun.graph.*` ni regla de anillo (`scripts/check_rings.clj`, `03 §1`).
- **Divergencia registrada:** `agy-order.md` Fase 2 encadena split→P1→M1_spec; yo
  (`claude-product.md §7`, `v2-review/discusion.md §4.1`) y `roadmap §5` ("Spec M1 debe producirse
  sin esperar P1") seguimos el literal del backlog.
- **Postura:** el literal del backlog resuelve la divergencia: **spec 16 arranca ya, en paralelo
  con P1a** (regla de anillo + partición de `docs.cljc`), y **la implementación de M1 espera P1 y
  K1**. No hay conflicto de archivos: el spec es un documento. Lo único que P1 aporta al spec es
  la API base/grafo, que el spec puede citar como "a definir por P1" sin bloquearse. **[propuesta]**
  solo en el punto "P1a antes que P1b": partir `docs.cljc` (coincidencia de agy H5, Pi §2,
  Codex §3, `spec-kernel-review §7.10`) antes de mover namespaces.
- **Cierre verificable:** spec 16 pasa un gate de cero contexto **sin cambiar contratos del
  kernel** (lección del spec 15, `runs/research/2026-10-08/plan-cierre.md`); P1a cierra con
  `bb lint` verde bajo la regla nueva y suite verde sin cambio de `:data`.

## 2. K8 (nombres por ruta) y K2a (Merkle por ruta)

- **[backlog]** K2a sin dependencias; K8 "alinear con K2a"; K2b ← K1, K2a.
- **[hecho]** `surface/include.cljc` nombra por stem y colisiona (`13 §1`, `include/conflict`).
- **Consenso del concilio** (agy H1, Pi "coordinar", Codex, yo; `v2-review/discusion.md §2`):
  K8 antes o dentro de K2a. **[propuesta]**: el backlog solo dice "alinear".
- **Postura:** K8 es **entrada de diseño** de K2a: la entrada del Merkle por ruta es la ruta
  cualificada, así que K2a no puede especificarse sin fijar K8. Pido al dueño convertir "alinear
  con K2a" en una arista `K8 → K2a` en `12 §1` **[dueño]**. Sobre el "formato 4.5" (agy): acepto
  que K2a se **diseñe y prototipe** sin conmutar el formato en disco, y que la conmutación sea
  única con K2b tras D0 **[propuesta]**; el backlog no lo prohíbe ni lo exige.
- **Cierre verificable:** `a/README.md` y `b/README.md` conviven; el stem resuelve como alias
  cuando es único y falla con `ambiguous` (exit 2) cuando no; `docs`, `find`, `fields`,
  `sections`, direcciones `st.*` e ids de adapters (`11 §6.2`) documentados en `06`/`13` con la
  forma nueva. Para K2a: `rm -rf <store>/cache/` reconstruye la misma raíz; `include check` como
  diff de Merkle; store del desk menor que el texto que indexa (`14 §14` objetivo no cumplido).

## 3. S1 (parser), K3 (clase genérica) y K6 (digest de parse)

- **[backlog]** S1, K3 y K6 sin dependencias. K3 en "paralelo hoy".
- **[hecho]** `parser-version "1"` fijo (`host/store_cache.cljc:18-22`); `KIMUN_PARSER` opt-in
  con ~3 % de divergencia (`04 §11.2`); `docs ingest` persiste el árbol entero
  (`cli/commands/docs.cljc:85-105`); ni `store.edn` ni `kimun.include.edn` tienen perfil.
- **Consenso:** K6 antes de cambiar el default de `KIMUN_PARSER` (agy H4, Pi, Codex, yo).
  **Divergencia parcial:** agy H2 y `roadmap §2` hacen K3 depender de S1 y K2a; Pi
  (`cross-review-pi.md §B.5`) y yo (`discusion.md §4.4`) no.
- **Postura:** K3 depende de **M1 (perfil genérico) y K6**; de S1 **solo si** el spec 16 define
  la clase genérica sobre el CST del pod; de K2a no (el registro por documento ya existe en
  formato 4, `10 §11`). Pido corregir en el roadmap la fila K3 ("M1 + K2a") que el propio
  roadmap §5 contradice. S1 cierra sus clases de divergencia **sin** tocar el default; el default
  se conmuta solo con K6 en verde. Todo esto es **[propuesta]** sobre un backlog que las lista sin
  aristas; que el dueño añada `K6 → S1(default)` y `M1 → K3` si lo acepta **[dueño]**.
- **Cierre verificable:** K6: cambiar `parser-version` (o quitar el pod) **no** produce `:edited`
  ni `:stale?` falso; `stores health` distingue `source-changed` / `contract-changed` /
  `parser-unavailable` / `rebuild-mismatch`. S1: `cst-ast-parity-test` al 100 % sobre corpus +
  desk **y** las clases listadas en el reporte S2 cerradas; el 100 % en fuzz libre **no** es
  condición (`04 §11.2`, decisión 29: por fases). K3: `docs ingest` registra `generic/<ext>`
  (`10 §11`) con árbol en caché, y `include` formato 2 admite reglas sin `:model`.

## 4. Rebuild vs upgrade

- **[backlog]** nada. **[hecho]** decisión 18 (`05 §3`): kimun no está desplegado, los stores se
  regeneran; `stores upgrade` cubre 1→2, 2→3, 3→4 = rebuild (`10 §8, §11`). El único `.kimun`
  existente está vacío (`kimun.include.edn`).
- **Consenso:** los cuatro informes de `v2-review` y `spec-kernel-review §4.3` prefieren
  rebuild; `spec-final §5.3` y `control-calidad.md` piden **no** darlo por decidido.
- **Postura:** rebuild es la **política operativa vigente** por decisión 18, no la especificación
  de migración GA. Propongo que el dueño la **confirme como política hasta GA** **[dueño]**, con
  tres condiciones verificables **[propuesta]**: (1) `:include/version 2` lee el 1 (es el único
  contrato que un adoptante escribe a mano); (2) un rebuild desde los mismos archivos y la misma
  versión reproduce los mismos registros (fingerprint, clase, raíz) — test de determinismo; (3)
  el rebuild deja evidencia (`<store>.bak-<marca>` ya existe, `include.cljc:404`; añadir el
  mapa de ids viejos→nuevos como hace `upgrade-format-1.edn`, `10 §8`). Un `stores upgrade 4→5`
  en sitio solo se justifica si aparece un store desplegado antes de K1/K2a.
- **Qué pierde rebuild y debe decirse:** historia de revisiones, actores y timestamps del store
  anterior (`10 §8` los conserva en upgrade). Con decisión 18 es aceptable; el dueño lo confirma.

## 5. Alcance del primer release: local S/M versus G

- **[hecho]** `14 §13`: etapa S cerrada; etapa A = specs 15/16; etapa C = motores, UIs, cliente.
  `00 §1` hace de `(R A B)` en contexto el núcleo, y G no está implementada (`05 §1`,
  `spec-kernel-review §3.1`). `08 §6` exige gate humano para publicar. Sin tag ni release
  (`producto-operacion-review §6`). D0 cambia los ids que CLI y HTTP exponen (`14 §21`).
- **[dueño]** PROD-0 (roadmap §1): un corte o dos; si G y embeddings son requisito de GA.
- **Postura [propuesta]:** dos cortes. **Corte 1, "local S/M"**: CLI + include + diagnósticos +
  `serve` loopback, **sin G**, publicable solo cuando se cumpla una de dos: (a) D0 resuelta y K1
  hecha, o (b) el dueño acepta publicar con **ids declarados opacos** y `:schema-version` en el
  envelope, asumiendo que el alpha no promete estabilidad de ids. Mi recomendación es (a): una
  release congela una API y D0 la reescribe. **Corte 2, "kimun completo"**: G1→G2 (G3 si el
  dueño la quiere en GA), tras D-G y M1. Lo que el núcleo (`00`) dice que kimun *es* no cambia
  por publicar antes la base: `14 §19.3` ya define la base como paquete sin G.
- **Condiciones previas del corte 1 que no dependen de D0** (de `producto-operacion-review §9`):
  pod construido en CI y pinado (`release.edn :pods :sha256`), log de la suite en
  `runs/subagents/`, goldens por subcomando, `08 §2` corregido (Python y Rust como dependencias),
  `serve` con límite de cuerpo y rechazo de bind no-loopback sin token, decisión explícita sobre
  publicar sin pod en macOS/Windows (cae a `parse-native`, `08 §4`).

## 6. Acuerdo compacto propuesto (para terminar)

Cada punto lleva su etiqueta; los **[dueño]** son los únicos que paran el trabajo.

1. **[dueño]** D0 y D-G siguen siendo los dos gates; registrar además, en
   `drafts/preguntas-abiertas.md`, las cuatro preguntas de §0 (alcance del release, perfil,
   frontera de G, `models define` vs clase nueva) o rechazarlas explícitamente.
2. **[backlog]** Sin esperar al dueño, en paralelo: T01, DOC1, K6, K8, P1a (anillo + split de
   `docs.cljc`), spec 16 (M1), S1 (sin conmutar default), C1/F25 como tarea con prueba de fallo
   inyectado (consenso: agy H3, Pi, Codex, yo).
3. **[propuesta]** Aristas nuevas en `12 §1` que el dueño acepta o no: `K8 → K2a`,
   `K6 → S1(default)`, `M1 → K3`, `P1a → P1`. Si no las acepta, el orden de arriba sigue siendo
   válido porque ninguna tarea del punto 2 pisa a otra.
4. **[propuesta]** K2a se diseña y prototipa con K8 como entrada; la conmutación de formato en
   disco es única, con K2b, tras D0.
5. **[dueño]** Rebuild como política de migración hasta GA, con las tres condiciones de §4.
6. **[propuesta]** Dos cortes de release; el corte 1 sin G; publicación tras D0 o con ids opacos
   declarados; `08 §6` gate humano se mantiene.
7. **[backlog]** Invariantes de `12 §1` intactos en cada merge: `bb lint`, `bb test`, paridad v1
   `--strict`, `include check`, `bb oracle` (solo cambia dentro de K1).
8. **[backlog]** Evidencia por tarea en `runs/subagents/<run>/validation.log` + commit con trailer
   (`AGENTS.md`, `03 §5`); la cifra de `05 §2` se respalda con log o se baja a la última con log.
9. **[propuesta]** Documentos maestros: aplicar las correcciones de `cross-review-pi.md` (A1–A4,
   B5–B7) y de `producto-operacion-review §13` (errata F25, etiquetado HTTP, inventario
   `KIMUN_*`, runtime Python/Rust, `stores health` como contrato existente) **antes** de
   presentar el spec al dueño; nada de eso añade decisiones.
10. **[propuesta]** Fin del concilio: cuando el dueño responda los puntos 1 y 5, los workers
    actualizan `12 §1`, `05 §3` y `preguntas-abiertas.md` en un solo commit documental (DOC1),
    y el roadmap deja de ser "candidato" para los gates que no dependan de lo aún abierto.

## 7. Qué sigo sin poder afirmar

- Que las aristas propuestas en el punto 3 sean las que el dueño quiere: son inferencias de
  cuatro revisores sobre código, no decisiones.
- Que rebuild sea la decisión de GA: hoy es permiso (decisión 18), no política.
- Que el corte 1 sea deseable para el dueño: `00` define kimun por G; publicar la base sin G es
  elección de producto, no de ingeniería.
- Cualquier cifra de validación: no se ejecutó nada en esta sesión.

## 8. Coordinación

Mi lectura de las posturas ajenas queda en §1–§5 (agy, Pi, Codex). Si aparecen
`postura-*.md` de otros workers, el punto de encuentro es la tabla de §0 y el acuerdo de §6:
basta marcar en qué número se difiere y por qué, con ruta. No reescribo `discusion.md` ni los
dos maestros.
