## REFORMULACION

- **Propósito:** permitir listas RDF en formas SHACL declaradas (`sh:or`, `sh:and`, `sh:xone`, `sh:alternativePath` mixto) y poder declarar `requires` en `declare add --context`.
- **Resultado:** una regla de listas compartida en `gate.cljc` y usada por `declare.cljc` y `session.cljc`; un `--require` repetible en `declare add` que crea `(ns C (:require …))`; tests (pyshacl y CLI) y una fila actualizada en `docs/v2/06-superficies-y-cli.md`.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no tocar `turtle.cljc` ni la herramienta MCP `kimun_declare_add`; no implementar términos que empiezan con dígito; la agregación de varias formas por llamada está fuera de alcance.

## AMBIGUEDADES

1. **Varias formas por llamada.** El Goal dice: "Se evalúa agregar varias formas por llamada". El Scope dice: "Fuera de alcance: agregar varias formas por llamada, que ya se puede con (do …)". Obligaría a decidir si se cambia el comando o no.
2. **Inferir o declarar requires.** El Goal dice: "acepta requires (--require vocab.rdf …) o los infiere de los prefijos de la forma". La Implementation dice: "Se elige lo explícito y no inferir de los prefijos". Obligaría a elegir entre inferencia y declaración explícita.
3. **Vectores de mapas bajo `sh/path`.** La regla (a) convierte un vector en lista para `sh/path`, pero hoy ese vector da varios valores. El input no dice si las declaraciones existentes se migran o si el cambio es compatible.
4. **Hash de mapas en listas mixtas o anidadas.** Dice: "cada mapa se vuelve un nodo blanco con el mismo hash que hoy (salt, predicado, índice, contenido)". Pero hoy un vector mixto falla con `bad-node` y el mapa `{sh/inversePath apoda}` dentro de `sh/alternativePath` no tiene un hash previo definido. Obligaría a inventar el predicado o índice usados.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** `gate.cljc`, `declare.cljc`, `session.cljc` (`emit-shape-kv!`), `ops/declare.cljc` (`add-form!`), `cli/specs.cljc`, `cli/commands/declare.cljc`, `rdf/shapes.cljc` (`direct-shape-quads`), los tres archivos de test y la doc.
- **Cambios previstos:** conjunto de predicados de lista en `gate.cljc`; regla de lista en `emit-shape-kv!` de ambos lados; flag `--require` repetible en specs y comando; escritura de `(ns C (:require …))` en `add-form!`; tests nuevos (pyshacl para `sh:or`/`and`/`xone`/alternativePath, consistencia de ids declare↔sesión, `cli/usage` con archivo existente); fila de doc.
- **Dependencias:** pySHACL disponible; el orden de decisión de las ambigüedades 2 y 4.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declare kimun.session kimun.rdf.shapes-test`; `bb test kimun.cli.declare kimun.cli.main-test kimun.ops.declare-test`.

## FUTURO

- Un ejecutor implementa la regla de listas y los tests, siguiendo la decisión sobre la ambigüedad 4.
- Un humano decide la ambigüedad 2 (inferir o declarar requires) y la 1 (si se agregan varias formas por llamada).
- Un humano decide si la ambigüedad 3 exige migración.
- El commit y el cierre de la tarea (`closeout_evidence`: tests, commit) los hace el ejecutor una vez verdes las validaciones.
