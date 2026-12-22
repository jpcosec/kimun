**REFORMULACION**
- **Propósito:** permitir escribir listas RDF en declaraciones SHACL (`sh:or`, `sh:and`, `sh:xone`, `sh:alternativePath` mixto) y que `declare add --context` acepte `--require NS` para que los archivos nuevos resuelvan prefijos.
- **Resultado:** un vector en esos predicados se emite como lista RDF con nodos blancos (mismo hash que hoy). Un `--require` repetible crea el archivo con `(ns C (:require …))`. Los tests validan con pySHACL y las suites tocadas quedan en verde.
- **Repo:** `kimun` (monorepo Clojure/bb). Tocar `components/declare`, `components/session`, `components/graph` (nuevo `shape_form.cljc`), `components/ops`, `bases/cli`, `docs/v2/06-superficies-y-cli.md` y tres archivos de test.
- **Límites:** no tocar `turtle.cljc`, la herramienta MCP `kimun_declare_add` ni los términos que empiezan con dígito.

**AMBIGUEDADES**
1. "mismo hash que hoy (salt, predicado, índice, contenido)": en un vector mixto hoy falla, así que no hay un "hoy" para el índice. No se define si el índice es la posición en la lista o en el vector original.
2. "un NS vocab.X entra como [vocab.X :as X] y cualquier otro como [NS]": no se dice qué pasa si `--require` se da sin `--context`, con el archivo inexistente.
3. "pyshacl: ShapeLoadError" y "Test con una forma sh:or … que valida con pyshacl": no se indica cómo se invoca pyshacl desde los tests (harness Python, adaptador, dependencia). Hay que inventarlo.
4. "bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test": `declare_fixes_test.cljc` está en Scope y en Tests, pero no aparece en Validation. El namespace exacto del archivo tampoco está escrito.
5. "que pasa a un solo lugar, components/graph/…": no se indica si `declare` y `session` pueden depender de `graph` sin ciclo.
6. "Una opción repetible del CLI toma un valor cada vez que se la nombra (:repeated-opts en args.cljc)": se asume que `:repeated-opts` ya existe y se usa así; no se verifica en el input.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `gate.cljc`, `declare.cljc`, `session.cljc` (`emit-shape-kv!`), `rdf/shapes.cljc` (`direct-shape-quads`), `ops/declare.cljc`, `cli/specs.cljc`, `cli/commands/declare.cljc`, `args.cljc`.
- **Cambios previstos:** crear `shape_form.cljc` con la expansión y el conjunto de predicados; hacer que `declare.cljc` y `session.cljc` la usen; añadir `--require` repetible y `add-form!` con `ns` y `:require`; actualizar la fila de `docs/v2/06-superficies-y-cli.md`; añadir tests en tres archivos.
- **Dependencias:** pyshacl disponible para los tests; orden de implementación `graph` → `declare`/`session` → `ops` → `cli`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declare kimun.session kimun.rdf.shapes-test`; `bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test`; y el namespace de `declare_fixes_test` (sin confirmar).

**FUTURO**
- Un humano decide el alcance de `--require` sin `--context` (ambigüedad 2).
- Un humano o el ejecutor decide cómo se llama pyshacl en tests (ambigüedad 3).
- El ejecutor, con su revisión, decide el índice de hash (ambigüedad 1).
- Un humano confirma si añadir `declare_fixes_test` a la validación (ambigüedad 4).
- Commit y cierre con evidencia de tests, según `closeout_evidence`.
