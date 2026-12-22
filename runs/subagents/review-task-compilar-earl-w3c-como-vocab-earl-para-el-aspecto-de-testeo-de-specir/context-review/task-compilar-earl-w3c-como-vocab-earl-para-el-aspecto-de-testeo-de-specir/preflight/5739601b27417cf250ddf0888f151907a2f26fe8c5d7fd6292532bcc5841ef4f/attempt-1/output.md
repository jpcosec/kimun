REFORMULACION
- Propósito: añadir a kimun un vocabulario EARL (W3C, http://www.w3.org/ns/earl#) compilado como vocab.earl, para que el aspecto de testeo de specIR tenga su vocabulario.
- Resultado: vocab.earl cargable con earl:TestCase, earl:Assertion, earl:TestResult, earl:outcome, earl:passed, earl:failed, earl:subject y earl:test; fila EARL en docs/v2/17-estandares.md (§2, Validar).
- Repo: kimun (/home/jp/proyectos/kimun).
- Límites: toca resources/kimun/vocab (earl.clj, sources/earl.ttl, sources.edn, packages/earl/pkg.edn), kimun/vocab.clj, rdf/test vocab_test.cljc, los conteos de resolver_test.cljc y pkg_test.cljc (+1), y docs/v2/17. No modifica el compilador ni usa EARL para resultados de tests de kimun.

AMBIGUEDADES
1. "se lee con rdflib con la base http://www.w3.org/ns/earl" — no dice si rdflib está disponible en el entorno ni qué versión; obligaría a inventar la herramienta de conversión.
2. "las relaciones declaradas son 9 (assertedBy, info, …, test)" frente a "el texto declara como términos TestCase, Assertion, TestResult, passed y failed" — no indica si el test debe fijar exactamente esos 9 o también las clases; obligaría a elegir el criterio de aserción.
3. "la cabecera dice owlOntology y owlversionInfo: se deja tal como se publica" — no aclara si el test o `vocab check` tolera ese prefijo sin # ni si cuenta como diferencia; obligaría a decidir si es una discrepancia válida.
4. "la fila va en docs/v2/17 §2 (Validar), tras las de SHACL … y guion en la columna de lo que reemplaza" — no define el texto de la fila ni qué significa "lo que reemplaza" para EARL; obligaría a redactarlo sin base.
5. "Igual que vocab.hydra" — la referencia depende de una tarea dependiente cuyo estado no se indica en el input; obligaría a suponer que sus artefactos ya existen.

FUTURO
- Un humano o nodo posterior debe decidir si la dependencia task-compilar-hydra-core… ya está cerrada.
- Decidir el criterio exacto de la fila de docs/v2/17 y el texto de "lo que reemplaza".

DRY-RUN
- Lecturas: sources.edn, packages/hydra/pkg.edn (formato de referencia), vocab_test.cljc, resolver_test.cljc, pkg_test.cljc, docs/v2/17-estandares.md §2, y la fuente https://www.w3.org/ns/earl.rdf.
- Cambios previstos: crear sources/earl.ttl (Turtle desde rdflib con base http://www.w3.org/ns/earl), añadir entrada en sources.edn con :note, generar earl.clj con `kimun vocab compile` (no editar a mano), crear packages/earl/pkg.edn, actualizar kimun/vocab.clj (compiled-from), ajustar vocab_test.cljc, subir en +1 los conteos de resolver_test.cljc y pkg_test.cljc, añadir fila en docs/v2/17 §2.
- Dependencias: tarea de vocab.hydra cerrada; rdflib disponible; acceso de red a la fuente.
- Validaciones futuras: `bb lint`; `bb test kimun.rdf.vocab-test`; `bb test kimun.cli.pkg-test kimun.cli.vocab-test kimun.pkg`; `bin/kimun vocab check` sin diferencias.
