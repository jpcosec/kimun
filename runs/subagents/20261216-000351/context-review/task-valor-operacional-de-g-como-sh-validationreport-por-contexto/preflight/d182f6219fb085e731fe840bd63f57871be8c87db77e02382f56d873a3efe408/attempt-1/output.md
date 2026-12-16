## REFORMULACION

Propósito: añadir al SDK de kimun una consulta de valor operacional que, para un hecho y un contexto, calcule el `sh:ValidationReport` SHACL de ese contexto usando la validación existente de `components/rdf` y pySHACL, y responda un índice derivado `:true`/`:false`/`:unknown` sin persistirlo.

Resultado: una op nueva en `components/ops/src/kimun/ops/sdk` registrada en el catálogo, invocable como `operational-value fact {:context c}`, que devuelve `:true` (conforme y alguna forma cubre el hecho), `:false` (hay `sh:Violation` sobre el hecho) o `:unknown` (ninguna forma lo cubre), siempre con `:how :calculated`. Tests con formas fixture para los tres casos, fila `D-G-operacional` actualizada y `bb lint` + `bb test kimun.rdf kimun.ops` en verde.

Repo: `/home/jp/proyectos/kimun`. Límites: solo `components/rdf`, `components/ops/src/kimun/ops/sdk`, tests con fixtures y `docs/v2/drafts/preguntas-abiertas.md` (fila D-G-operacional). No se escriben proposiciones en el db.

## AMBIGUEDADES

1. "alguna forma cubre el hecho": no define aplicabilidad (¿target del shape, clase del hecho?). Obliga a inventar el criterio de cobertura.
2. ":false (un sh:ValidationResult con sh:Violation sobre el hecho)": no aclara si basta una violación, qué hacer con warnings ni qué resultado devolver si hay varios. Obliga a inventar agregación.
3. "la op no agrega proposiciones al db": no indica mecanismo verificable de solo-lectura. Obliga a inventar cómo garantizarlo y testearlo.
4. "op nueva + catálogo": no nombra la op, el formato del catálogo ni el tipo/IRI de `:context c`. Obliga a inventar firmas.
5. "tests con formas fixture": sin ubicación, formato ni si reutiliza formas de `components/rdf`/`vocabul.sh`.
6. "fila D-G-operacional": no fija contenido ni estado esperado de la fila.
7. "el sh:ValidationReport del contexto": sin definir qué es un "contexto" (¿grafo nombrado?) y cómo se selecciona.

## DRY-RUN

Lecturas: TaskDoc, código de validación SHACL en `components/rdf`, `vocabul.sh`, SDK de ops y su catálogo, fila D-G de `preguntas-abiertas.md`. Cambios previstos: implementar la op de consulta, registrarla en catálogo, añadir tests con formas fixture (validante, violatoria, sin forma) y actualizar la fila. Dependencias: pySHACL, formas SHACL y API RDF existentes. Validaciones futuras: `bb lint`, `bb test kimun.rdf kimun.ops`, comprobar `:true`/`:false`/`:unknown`, `:how :calculated` y ausencia de escrituras al db. Nada ejecutado.

## FUTURO

Decide un humano: definición exacta de "cubre el hecho", firma y nombre de la op y del catálogo, tipo de `:context`, ubicación de fixtures y texto/estado de la fila D-G. Otro nodo podría entregar el diseño de la op o las formas SHACL necesarias.
