## REFORMULACION

Encargo ejecutable (`task.code`): implementar el segundo corte del módulo Acción en un worktree nuevo `/home/jp/proyectos/kimun-accion2`, rama `feat/accion-2` desde `main`. Resultado: (1) disparo `:anchor-changed` alimentado por `kimun.kernel.support.support`, invocado solo desde `(certainty {:run-hooks true})` o la op nueva `(react)`, nunca desde consultas comunes; (2) efecto `:observe` que ancla valores con huella y `:how :observed`, alcance `:calculate`; (3) efecto `:propose` con `:how :proposed`, más ops `(proposals)`, `(accept-proposal id)`, `(dismiss-proposal id reason)`; (4) `:when` recibe `?subject`; (5) `check_rings` sin reglas nuevas; (6) docs `principios.md` y `03-estandares-de-codigo.md §1`. Límites: sin disparo por cambio de estado de nodo, comandos externos, Jev ni endpoints web. Repo: kimun (Clojure/CLJC). Evidencia en `runs/subagents/2026-11-30-task-modulo-accion-segundo-corte/`; `REPORT.md` lo escribe el coordinador.

## AMBIGUEDADES

1. "cuando se pide explícitamente con `(certainty {:run-hooks true})` o desde la op nueva `(react)`" — no aclara si `(react)` es alias, op distinta, o si ambas rutas deben coexistir; obligaría a inventar la superficie pública de `ops.sdk`.
2. "la huella del contenido" — sin algoritmo ni formato definido; obliga a inventar (¿sha256?, ¿campo `:hash`?).
3. "aceptar escribe la proposición como declarada en `kimun/*.clj` por el camino existente de `declare-add!`" — no precisa cómo se identifica la propuesta (`id`) ni qué campos mínimos la componen.
4. "check_rings sin cambios de reglas salvo lo que el código pida dentro de lo permitido" — no define "lo permitido"; obliga a inventar criterio.
5. "docs/v2/principios.md (criterio 4 y la decisión sobre Acción)" — no cita el texto exacto a escribir.
6. "bb oracle (0 mismatches)" — no describe qué oráculo ni su invocación; asumido del repo.

## DRY-RUN

Lecturas: `hooks.md` (Definición), `diseno-modelo-semantico-del-grafo.md §5.5/§5.9`, `principios.md`, `03-estandares-de-codigo.md`, `hooks.cljc`, `sdk.cljc`, `support.clj`, `kernel.graph.db`. Cambios previstos: `hooks.cljc` (nuevos efectos y disparo), `sdk.cljc` (ops `react`, `proposals`, `accept/dismiss-proposal`), tests `hooks_test.cljc` y `sdk_test.cljc`, docs. Dependencias: corte previo `d43265a4`, `support.support`, `declare-add!`, guardia antes-de-escribir. Validaciones futuras: `bb test`, `bb oracle`, `bin/kimun include check`, pytest/vitest/build/playwright. Sin ejecutar nada.

## FUTURO

Otro nodo o JP decide: persistencia de propuestas pendientes (fuera de alcance), redacción de `REPORT.md` (coordinador), y las decisiones de JP sobre lo que aún no depende de él.
