## REFORMULACION

- **Propósito:** permitir listas RDF en formas SHACL declaradas (`sh:or`, `sh:and`, `sh:xone`, `sh:alternativePath` mixto) y que `kimun declare add --context` acepte requires.
- **Resultado:** un vector en predicados de lista se emite como lista RDF; `--require NS` (repetible) crea el archivo con `(ns C (:require …))`; tests con pySHACL y de CLI en verde.
- **Repo:** `kimun` (`/home/jp/proyectos/kimun`), tarea `task.code`, sin dependencias declaradas (`depends_on: []`).
- **Límites:** fuera de alcance `turtle.cljc`, la herramienta MCP `kimun_declare_add`, varias formas por llamada (ya posible con `(do …)`) y términos que empiezan con dígito.

## AMBIGUEDADES

1. **Explícito o inferido:** el Goal dice "acepta requires (--require vocab.rdf …) o los infiere de los prefijos de la forma", pero Implementation Path dice "Se elige lo explícito y no inferir de los prefijos". Sin decidir, no se sabe si hay que implementar inferencia.
2. **Ubicación de los predicados:** Scope dice que `emit-shape-kv!` "pasa a un solo lugar, … shape_form.cljc", mientras Implementation Path dice "El conjunto de predicados vive una sola vez, en gate.cljc". Hay que inventar dónde vive cada cosa.
3. **Vector sin mapas con predicado ajeno:** "un vector sin mapas sigue como hoy" no describe qué hace hoy con un vector solo de términos y predicado distinto de los de lista. Hay que suponer el comportamiento actual.
4. **`--require` sin `--context`:** "--require NS … crea el archivo con (ns C …)" no dice qué pasa si se usa `--require` sin `--context`. Hay que inventar el error.
5. **Hash "salt":** "el mismo hash que hoy (salt, predicado, índice, contenido)" usa `salt` sin definirlo. Hay que leer el código actual para saberlo.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `gate.cljc`, `declare.cljc`, `session.cljc` (`emit-shape-kv!`), `shape_form.cljc`, `ops/declare.cljc` (`add-form!`), `bases/cli/.../specs.cljc` y `commands/declare.cljc`, `rdf/shapes.cljc` (`direct-shape-quads`), y los tests listados.
- **Cambios previstos:** conjunto de predicados de lista en un solo lugar; `emit-shape-kv!` emite una proposición con el vector de nodos blancos y luego sus proposiciones; `add-form!` y la CLI agregan `--require` con las reglas de `vocab.X` → `[vocab.X :as X]` y otros → `[NS]`; actualizar la fila de `docs/v2/06-superficies-y-cli.md`.
- **Dependencias:** pySHACL disponible para los tests de `shapes_test`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declare kimun.session kimun.rdf.shapes-test`; `bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test`.

## FUTURO

- Decidir si `--require` es solo explícito o también infiere de prefijos (punto 1). Es decisión humana.
- Decidir dónde vive el conjunto de predicados (punto 2). Es decisión humana.
- Un ejecutor debe leer el hash actual (punto 5) y el comportamiento de vectores sin mapas (punto 3) antes de implementar. Eso lo produce el ejecutor, no es ambigüedad.
