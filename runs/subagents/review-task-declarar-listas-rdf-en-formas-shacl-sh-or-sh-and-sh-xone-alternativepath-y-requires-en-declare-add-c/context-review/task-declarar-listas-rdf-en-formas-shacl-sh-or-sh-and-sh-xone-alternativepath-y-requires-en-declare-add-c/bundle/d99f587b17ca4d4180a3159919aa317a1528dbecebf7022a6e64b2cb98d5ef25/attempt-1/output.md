## REFORMULACION

- **Propósito:** permitir listas RDF en formas SHACL declaradas (`sh:or`, `sh:and`, `sh:xone`, `sh:alternativePath` mixto) y que `declare add --context` acepte `--require NS` para que el archivo creado resuelva prefijos.
- **Resultado:** `emit-shape-kv!` expandido desde un único lugar (`kimun.graph.shape-form`), con la regla de vectores como lista RDF según el predicado; `declare add` con `--require` repetible que genera `(ns C (:require …))`; tests con pySHACL y de CLI en verde; `bb lint` limpio.
- **Repo:** `/home/jp/proyectos/kimun`.
- **Límites:** fuera de alcance `turtle.cljc`, la herramienta MCP `kimun_declare_add`, varias formas por llamada y términos que empiezan con dígito.

## AMBIGUEDADES

1. Cita: "un vector sin mapas sigue como hoy". No se define el comportamiento actual para un vector solo de términos con predicados distintos de los listados; habría que inventarlo.
2. Cita: "(a) si el predicado es sh/or, sh/and, sh/xone, sh/path o sh/alternativePath, un vector es una lista RDF". No se aclara qué significa `sh/path` con un vector de términos, ni si es válido.
3. Cita: "con el mismo hash que hoy (salt, predicado, índice, contenido)". El formato exacto de salt, índice y contenido no figura; habría que inventarlo para que el hash sea idéntico.
4. Cita: "Sin --context, un archivo que no existe da el cli/usage de siempre". No se dice qué pasa con `--require` sin `--context`.
5. Cita: "Una opción repetible del CLI … (:repeated-opts en args.cljc)". `args.cljc` no está en Scope; no se sabe si hay que modificarlo o solo usarlo.
6. Cita: "bases/cli/test/kimun/cli/declare_fixes_test.cljc" frente a Validation, que no lista ese namespace. No está claro si debe ejecutarse.
7. Cita: "con pySHACL". No se indica si la dependencia ya existe en el proyecto ni cómo se instala.
8. Cita: "references: … desk/inbox/20261217-…" y "…20261218-…". Esas fuentes no vienen en el input; su contenido no se puede verificar.

## DRY-RUN

- **Lecturas previstas:** TaskDoc completo; los archivos de Scope (`gate.cljc`, `declare.cljc`, `session.cljc`, `shape_form.cljc`, `ops/declare.cljc`, `cli/specs.cljc`, `cli/commands/declare.cljc`, `args.cljc`, `rdf/shapes.cljc`, `docs/v2/06-superficies-y-cli.md`) y los tres tests.
- **Cambios previstos:** crear `shape_form.cljc` con la expansión y el conjunto de predicados; hacer que `declare.cljc` y `session.cljc` la usen; añadir `--require` en `specs`, `commands/declare` y `add-form!`; actualizar la fila de la doc; añadir tests.
- **Dependencias:** `shape_form` antes que los consumidores; `:repeated-opts` disponible en `args.cljc`; pySHACL disponible para los tests de shapes.
- **Validaciones futuras (no ejecutadas):** `bb lint`; `bb test kimun.declare kimun.session kimun.rdf.shapes-test`; `bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test`.

## FUTURO

- Decidir si `declare_fixes_test` entra en la validación (ambigüedad 6).
- Decidir la instalación o disponibilidad de pySHACL (ambigüedad 7).
- Decidir si el contenido de los dos inbox se incorpora al encargo (ambigüedad 8).
- Decidir la política de commit y el cierre de la tarea (closeout), que el input no detalla.
