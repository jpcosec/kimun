## REFORMULACION

**Propósito:** que la política de aceptación de aportes de Kimun se exprese y exporte como ODRL, cumpliendo la decisión 35 (autoridad humana).

**Resultado esperado:**
- `:edit-policy` (hoy `:decision :accept|:propose|:discard`) admite además una referencia a una `odrl:Policy` declarada, con `odrl:Permission` (`odrl:assignee`, `odrl:action`).
- Al exportar a RDF, cada `:edit-policy` existente produce una `odrl:Policy` "equivalente".
- La decisión aplicada sigue lo que dicta la política referenciada.
- No cambia el comportamiento de `:accept`/`:propose`/`:discard` existentes.

**Repo/ruta:** `/home/jp/proyectos/kimun`. Superficie: `components/graph/src/kimun/graph/db.cljc` (`normalize-edit-policy`), el punto donde se aplica la decisión de edit-policy, `components/rdf/src/kimun/rdf/turtle.cljc`, tests.

**Límites:** no alterar semántica existente; usar el vocabulario ODRL de `resources/kimun/vocab/odrl.clj`; validaciones: `bb lint` y `bb test kimun.graph kimun.models kimun.rdf`.

## AMBIGUEDADES

1. "acepta además una referencia a una odrl:Policy declarada" / "Un test declara una odrl:Permission": no se indica quién y cómo se declara/registra (var, mapa, datom, ficha). Obliga a inventar el mecanismo de declaración y resolución de la referencia.
2. "el resultado de la decisión es el que la política dicta": falta el mapeo `odrl:action`/`assignee` → decisión (`:accept`/`:propose`/`:discard`). Obliga a inventar acciones ODRL concretas.
3. "sale como odrl:Policy equivalente": no se define "equivalente". Obliga a inventar el mapeo de cada keyword existente a `odrl:action` y forma del grafo.
4. "el punto donde se aplica la decisión de edit-policy": ubicación no nombrada. Obliga a descubrirla o inventarla.
5. "el vocabulario ya enviado (resources/kimun/vocab/odrl.clj)": no verificable sin herramientas; supone existencia y namespace IRI. Obliga a asumirlo.

## DRY-RUN (sin ejecutar)

- **Lecturas:** `odrl.clj` (vocabulario/IRIs), `db.cljc` (`normalize-edit-policy` y consumidor de la decisión), `turtle.cljc` (mapeo RDF), tests actuales de edit-policy.
- **Cambios previstos:** ampliar `normalize-edit-policy` para referenciar política; punto de aplicación resuelve permiso; rama en `turtle.cljc` que serializa `:edit-policy` como `odrl:Policy`; tests nuevos + ajuste de existentes.
- **Dependencias:** vocabulario ODRL, mecanismo de declaración de políticas, consumidores de `:edit-policy`.
- **Validaciones futuras:** `bb lint`, `bb test kimun.graph kimun.models kimun.rdf`, y tests existentes de edit-policy en verde.

## FUTURO

- Decisión humana sobre mapeo `odrl:action`/`assignee` → decisión y sobre significado de "equivalente".
- Nodo/artefacto que fije el mecanismo de declaración de `odrl:Policy`.
- Ejecutor que localice el punto de aplicación y ejecute las validaciones.
