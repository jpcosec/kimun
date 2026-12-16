## REFORMULACION

Encargo: extender la política de aceptación de aportes para que `:edit-policy` admita, además de `:accept|:propose|:discard`, una referencia a una `odrl:Policy` declarada mediante `odrl:Permission` con `odrl:assignee` y `odrl:action`, y para que la exportación RDF de cada `:edit-policy` existente produzca una `odrl:Policy` equivalente.

Resultado esperado: un test declara una `odrl:Permission`, otro `def-projection` la referencia en `:edit-policy`, la decisión aplicada coincide con la política, la exportación RDF de una `:edit-policy` keyword genera `odrl:Policy`, los tests actuales siguen verdes y `bb lint` pasa.

Repo y límites: `components/graph/src/kimun/graph/db.cljc` (`normalize-edit-policy` y punto de aplicación), `components/rdf/src/kimun/rdf/turtle.cljc` y tests. No alterar el comportamiento de `:accept`, `:propose` ni `:discard`. Validación prevista: `bb lint` y `bb test kimun.graph kimun.models kimun.rdf`.

## AMBIGUIDADES

1. “una referencia a una odrl:Policy declarada” no define el formato de la referencia (keyword, mapa, identificador IRI) ni dónde se declara. Obligaría a inventar la API de declaración y resolución.
2. “el punto donde se aplica la decisión de edit-policy” no nombra función ni archivo concretos. Obligaría a inventar el punto de integración.
3. “al exportar a RDF cada :edit-policy existente sale como odrl:Policy equivalente” no especifica cómo traducir `:accept`, `:propose` y `:discard` a `odrl:action` ni cómo representar `assignee` ausente. Obligaría a inventar el mapeo.
4. “Un test declara una odrl:Permission (assignee, action)” no indica el mecanismo ni el archivo de declaración. Obligaría a inventar el formato de test y declaración.
5. “el vocabulario ya enviado (resources/kimun/vocab/odrl.clj)” no muestra su API. Obligaría a inventar nombres de funciones o constantes.

## DRY-RUN

Un ejecutor futuro leería el TaskDoc, `odrl.clj`, `db.cljc`, `turtle.cljc` y los tests de edit-policy. Previsto: ampliar `normalize-edit-policy` para aceptar la referencia ODRL; resolverla en el punto de decisión sin cambiar los tres modos actuales; añadir en `turtle.cljc` la emisión de `odrl:Policy`/`odrl:Permission`; crear tests de declaración, decisión y exportación. Dependencias: vocabulario ODRL disponible y API de proyección. Validaciones futuras: `bb lint` y `bb test kimun.graph kimun.models kimun.rdf`, más inspección de que los tests previos no cambian.

## FUTURO

Otro nodo o un humano deberá confirmar el formato de referencia ODRL, el mapeo semántico de las tres decisiones a ODRL y el punto exacto de aplicación antes de implementar.
