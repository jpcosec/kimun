---
estado: vigente
posee: puerta de entrada para agentes (no es autoridad)
fuentes: [docs/README.md, docs/v2/README.md]
al: 2026-12-21
---

# AGENTS

Puerta de entrada para agentes. No es autoridad ni guarda estado o decisiones: dice qué leer y
dónde mirar. Si algo de aquí contradice a lo que enlaza, vale lo enlazado.

## Qué es kimun

Kimun ve, sintetiza y genera: el conocimiento son proposiciones `(R A B)` en contexto, escritas como
Clojure que corre y ancladas a fuentes que viven afuera (código, documentos); no les exige nada.
Está en **etapa experimental: los hechos mutan**, así que lo que valga se mira en su fuente única, no
en lo que diga un doc. Criterio de listo del dueño (2026-11-16): kimun es el nuevo núcleo de sldb e
ingiere un proyecto avanzado como deskops.

## Qué leer según lo que vayas a hacer

| Si vas a… | Lee |
|---|---|
| entender qué es y por qué | `docs/v2/00-nucleo.md`, `docs/v2/principios.md` |
| saber qué manda y el estado | `docs/v2/README.md` (autoridad), `docs/v2/05-estado.md` |
| tocar la arquitectura o un brick | `docs/v2/19-polylith.md`, `components/*/brick.edn`, `scripts/check_rings.clj` |
| trabajar una tarea | `deskops list tasks`, `desk/tasks/Board.md`, `docs/operacion-agentes.md` |
| cambiar documentación | `docs/README.md` (principios de fuente única), `bitacora.md` |
| ver qué se hizo y por qué | `bitacora.md`, `runs/` |

## Principios de documentación (versión corta; completa en `docs/README.md`)

1. **Una sola fuente de verdad por hecho**, la más cercana a la realidad que lo compruebe (código > test > manifiesto > declaración > doc > borrador). Dicho en dos lugares, se referencia, no se repite.
2. **Cifras, listas y estados no se escriben a mano**: se omiten o llevan el comando que los reproduce y la fecha.
3. **Todo doc declara su estado** (`vigente`, `borrador` o `generado`) y su fecha.
4. **Lo transitorio va a `bitacora.md`**; los docs guardan solo lo que dura.
5. **Prueba de mutación:** si cambia X, tocas un solo lugar.
6. **No hay histórico ni legacy**: lo que deja de valer se borra (queda en git, se referencia por commit).

## El cómo

`deskops` (tareas, board, closeout), `sldb` y `specIR`; el skill `deskops-workflow` carga las reglas.
Máquina, ejecutores y cierre: `docs/operacion-agentes.md`.

## Reglas duras

- Todo `bb` o `bin/kimun` va con candado y tope de memoria (receta en `docs/operacion-agentes.md`).
- Nunca `git stash` con worktrees abiertos; un worktree por trabajo y se cierra al integrar.
- Una tarea, un commit, con el trailer de coautoría del repositorio; `bb lint` y `bb test` verdes.
- No implementar nada que dependa de una decisión abierta (`docs/v2/drafts/preguntas-abiertas.md`).
