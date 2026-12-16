## REFORMULACION

Propósito: añadir a `kimun` una consulta SDK `operational-value` que, dado un hecho y un contexto, calcule con la validación SHACL existente y pySHACL un `sh:ValidationReport` derivado: `:true` si conforma y alguna forma cubre el hecho, `:false` si hay `sh:Violation` sobre el hecho, `:unknown` si ninguna forma lo cubre. El resultado es `:how :calculated` y nunca se escribe como afirmación.

Resultado: op nueva en `components/ops/src/kimun/ops/sdk` más registro en catálogo, tests con formas fixture y actualización de `docs/v2/drafts/preguntas-abiertas.md` fila D-G-operacional.

Repo/superficies: `components/rdf` (validación existente), SDK de ops y tests de `kimun.rdf`/`kimun.ops`. Límites: solo consulta; no agrega proposiciones al db. El input no delimita más explícitamente qué queda fuera.

## AMBIGUEDADES

1. «operational-value fact {:context c}»: no define esquema del hecho ni representación del contexto. Obligaría a inventar la forma de ambos.
2. «alguna forma cubre el hecho»: no fija criterio de cobertura (¿target class, rdf:type, focus node?). Obligaría a inventar la regla de aplicabilidad.
3. «un sh:ValidationResult con sh:Violation sobre el hecho»: no precisa si basta cualquier violación o solo las cuyo focus/shape refiera al hecho. Obligaría a inventar el mapeo desde pySHACL.
4. «:how :calculated y nunca se escribe como afirmación»: no especifica estructura del resultado ni cómo se materializa `:how`. Obligaría a inventar el contrato de salida.
5. «op nueva + catálogo»: sin interfaz, firma ni formato de registro. Obligaría a inventar API y catálogo.
6. «docs/v2/drafts/preguntas-abiertas.md fila D-G-operacional»: contenido no incluido. Obligaría a inventar la fila o asumir lectura.
7. «vocab.sh ya enviado» y «fila 6 ratificada»: referencias externas ausentes; obligaría a inventar vocabulario/decisiones.
8. «bb lint» / «bb test kimun.rdf kimun.ops»: no indica si los targets existen o deben crearse; obligaría a inventar configuración.

## DRY-RUN

Lecturas hipotéticas: TaskDoc, validación SHACL en `components/rdf`, SDK y catálogo de ops, tests existentes, `vocab.sh` y fila D-G-operacional. Cambios previstos: nueva op `operational-value` con entrada hecho/contexto y salida valor+`:how`; consulta a pySHACL sobre las formas del contexto; registro en catálogo; tests fixture para `:true`, `:false`, `:unknown`; edición de la fila. Dependencias: pySHACL, validador SHACL existente, catálogo, definición de formas/contexto. Validaciones futuras: `bb lint`, `bb test kimun.rdf kimun.ops`, y comprobar que la op no añade proposiciones al db.

## FUTURO

Decide un humano o aporta otro nodo: esquema de hecho/contexto, criterio de cobertura, contrato de `:how`, contenido de la fila D-G y vocabulario SHACL. El ejecutor futuro solo correrá lint/tests y verificará la no escritura.
