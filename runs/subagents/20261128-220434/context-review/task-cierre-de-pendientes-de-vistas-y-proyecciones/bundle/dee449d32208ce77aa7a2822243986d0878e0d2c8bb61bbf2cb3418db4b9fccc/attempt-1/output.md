## REFORMULACION

Propósito: cerrar los pendientes declarados en los reportes del 2026-11-28 sobre proyecciones, autor/origen, navegador de documentos y vistas. Resultado: que `kimun view export` verifique la vuelta e informe `:projection`; que `render-view` exponga `:looked` y `NotationView` muestre “Miré”; que `graph-db` delegue la referencia canónica en `declared-anchors/endpoint-ref`; que Datalog proyecte `:proposition/how` y `:proposition/by`; y que una e2e cubra autor en el hover. Repo: `/home/jp/proyectos/kimun`. Límites: tocar los archivos y tests enumerados en Scope; no cambiar formatos salvo agregar claves. Es una tarea ejecutable `task.code`, no un agregado.

## AMBIGUEDADES

1. “con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra”: el bundle solo contiene TaskDoc e instrucción. Obligaría a inventar contenido de rituales, pills, átomos y archivos nombrados.
2. “la CLI exporta sin comprobar la vuelta”: no se define “la vuelta”. Obligaría a inventar qué se compara o qué significa el fallo.
3. “usa el formateador existente de Mire (src/projections/projectionText.js)”: no se aclara si la ruta es relativa a `prototypes/kimun-web`. Obligaría a inventar la ubicación.
4. “aparece 'declarada (sin autor)' o el autor del fixture”: no se nombra el fixture ni el tramo anclado. Obligaría a inventar datos y selector e2e.

## DRY-RUN

Un ejecutor futuro leería primero el TaskDoc, los archivos de Scope y sus tests; luego localizaría `export-check`, `view-data`, `node->ref`, `endpoint-ref`, `db->datoms`, `NotationView` y `document.spec.js`. Cambios previstos: conectar export con chequeo y envelope; añadir `:looked`; delegar referencia canónica; agregar atributos schema/datoms; añadir aserción e2e. Dependencias: que `plugins` pueda requerir `surface`; formateador Mire disponible; fixture e2e estable. Validaciones futuras: `bb lint`, tests Clojure indicados, pytest del bridge, `npm test`, build y e2e, sin ejecutarlas aquí.

## FUTURO

Otro nodo debe aportar rituales, pills, átomos y contenidos de archivos ausentes; un humano decide si “la vuelta” y el fixture propuestos son aceptables. La aceptación final queda para el ritual correspondiente.
