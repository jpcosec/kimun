## REFORMULACION

Encargo: implementar en un worktree nuevo la proyección de documentos como clase + `sh:NodeShape` + reglas, de modo que leer un documento produzca proposiciones `:observed` y escribirlo use `kimun.kernel.projection.write` con un compilador determinista Clojure→Markdown comprobado de vuelta. Repo: `/home/jp/proyectos/kimun-projection`, rama `feat/doc-projection`. Resultado: `def-projection` registrada, campos derivados de la forma, lectura por `isa (files ...)`, `projection-report`, `write-projection!`, y el primer caso `desk/Task`/`desk/Review` con `TaskDoc`/`ReviewDoc` sobre `desk/tasks/task-*.md` y `desk/reviews/**/*.md`. Límites: no escribir en `desk/`, no retirar `kimun.legacy`, no tocar CLI ni deskops, no ingerir pills/atoms/routines. Validaciones: `bb test`, `bb oracle`, `include check`, `declare anchors`, suites web/semantic, `(projection-report)`.

## AMBIGUEDADES

1. «desde main con la tarea de razonamiento y formas ya integrada»: no dice si `main` ya la contiene; obligaría a inventar el commit/base.
2. «Ejecutar los namespaces nuevos junto con unos veinte más»: no enumera cuáles; obligaría a inventar la lista.
3. «los 14 xsd de kimun.kernel.graph.literal»: no los lista; obligaría a inferirlos del repo.
4. «nombres estándar donde calzan»: no fija el criterio de “calzar”; obligaría a decidir cada mapeo.
5. «cero violaciones SHACL o las que haya, listadas y explicadas»: no fija umbral de aceptación; obligaría a inventar cuándo una violación bloquea.
6. «la sintaxis de marcadores ⸢…⸥»: no la especifica; obligaría a reconstruirla desde código no incluido.
7. «registrada … como los demás descriptores (con :how/:by)»: no da la API de registro; obligaría a inventar el contrato.
8. «`(write-projection! path {…}) | con {:expected-hash h :base texto}`»: la barra no aclara si son variantes o parámetros simultáneos.

## DRY-RUN

Lecturas hipotéticas: AGENTS.md, `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md` §5.8, `decisiones-pendientes.md`, modelos de deskops, namespaces `extract/render/marker`, `graph.db`, `projection.write`. Cambios: `kimun/desk.clj`; nuevos `models.projection` y pruebas en `test/fixtures/projection/`; registro de descriptores; `write-projection!`. Dependencias: tarea de razonamiento/Shapes integrada, pod treesitter, entorno semántico. Validaciones futuras: las seis de Validation; nunca se ejecutan aquí.

## FUTURO

Otro nodo produce `REPORT.md`; un humano decide si las pérdidas listadas son aceptables y autoriza integrar la rama; la tarea siguiente retira `kimun.legacy` y ajusta CLI.
