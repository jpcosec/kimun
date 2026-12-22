**REFORMULACION**
- **Propósito:** permitir listas RDF en declaraciones SHACL (`sh:or`, `sh:and`, `sh:xone`, `sh:alternativePath`) con vectores que mezclan mapas y términos, y hacer que `kimun declare add --context` acepte `--require` para crear un archivo cuyas formas resuelvan sus prefijos.
- **Resultado:** una regla nueva en `gate.cljc` (conjunto de predicados de lista, usado por `declare.cljc` y `session.cljc`) que emite un vector como lista RDF con nodos blancos; y `--require NS` (repetible) que escribe `(ns C (:require …))`, con `vocab.X` como `[vocab.X :as X]`. Tests con pySHACL y con declare/sesión.
- **Repo:** `/home/jp/proyectos/kimun`.
- **Límites:** no tocar `turtle.cljc`, la herramienta MCP `kimun_declare_add`, ni la lectura de términos que empiezan con dígito. No es un agregado: no tiene hijos declarados (`depends_on`, `pills`, `atoms` vacíos).

**AMBIGUEDADES**
1. "Se evalúa agregar varias formas por llamada" (Goal) frente a "agregar varias formas por llamada, que ya se puede con (do …)" fuera de alcance (Scope). Ambos textos no coinciden sobre si entra.
2. Los términos con dígito aparecen en Goal ("Se evalúa… el término que empieza con dígito") y en Scope ("fuera de alcance"). No se sabe si hay que resolverlos.
3. "un vector solo de mapas sigue siendo varios valores" (regla b) no dice qué pasa con un mapa suelto bajo `sh/or`. Obligaría a inventar si es lista de uno o error.
4. "cada mapa se vuelve un nodo blanco con el mismo hash que hoy (salt, predicado, índice, contenido)": el input no indica dónde está esa función de hash, así que hay que inventar su ubicación.
5. "un NS que no existe da el declare/unknown-context de siempre": no define cómo se comprueba que un NS existe.
6. "--require con un archivo que ya existe es error de uso": no dice qué ocurre con `--context` sin `--require` sobre un archivo existente.
7. "los rituales del Board, las pills ligadas, los átomos ligados" se anuncian en el encargo, pero no llegaron en el input; no hay contenido que revisar de ellos.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `gate.cljc`, `declare.cljc`, `session.cljc` (`emit-shape-kv!`), `ops/declare.cljc` (`add-form!`), `cli/specs.cljc`, `cli/commands/declare.cljc`, `rdf/shapes.cljc` (`direct-shape-quads`), `docs/v2/06-superficies-y-cli.md`.
- **Cambios previstos:** conjunto de predicados de lista en `gate.cljc`; emisión de lista en ambos `emit-shape-kv!`; flag `--require` en specs y comando; escritura de `(ns …)`; fila de `declare add` en la doc.
- **Dependencias:** pyshacl para los tests de forma; el hash existente de nodos blancos.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declare kimun.session kimun.rdf.shapes-test`; `bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test`.

**FUTURO**
- Un humano decide si los términos con dígito y las llamadas múltiples entran o no en esta tarea (punto 1 y 2).
- Un humano decide el comportamiento de un mapa suelto bajo `sh/or` (punto 3).
- El nodo siguiente (ejecutor) decide dónde vive el hash y cómo se valida la existencia de un NS, si el input no lo aporta.
