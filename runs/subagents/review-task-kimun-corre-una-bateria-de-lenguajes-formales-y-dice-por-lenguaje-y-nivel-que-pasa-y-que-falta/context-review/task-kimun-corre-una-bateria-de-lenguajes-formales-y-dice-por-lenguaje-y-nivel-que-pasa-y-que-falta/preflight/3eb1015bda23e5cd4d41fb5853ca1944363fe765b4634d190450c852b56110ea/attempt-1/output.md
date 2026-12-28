## REFORMULACION

- **Propósito:** dar a kimun un comando que pruebe, con su propio código y sus oráculos, qué puede expresar y ejecutar el grafo en varios lenguajes formales.
- **Resultado:** una tabla de diez formalismos por nivel (representa, conserva el significado, ejecuta igual) con estado (passed, failed, cantTell, inapplicable, untested) y razón. En este corte, RDF y SKOS en niveles 1 y 2, y SPARQL en nivel 3 sobre el subconjunto que Datalog admite. Los demás quedan untested con la razón y el nodo del plan que les falta. Delegar al oráculo no cuenta como ejecutar.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** sin SHACL/OWL en el motor, sin oráculos nuevos (SCXML, Prolog, ELIZA), sin casos de los otros siete formalismos, sin escribir en la base.

## AMBIGUEDADES

1. "la decisión de JP sobre dónde viven queda abierta" frente a "Los casos viven en este repo". No se sabe si los casos van en el repo y en qué directorio; decidirlo obliga a elegir una ubicación.
2. "el caso mínimo de §4.1", "§4.2", "§4.3": el contenido de esos casos está en el borrador, que no se incluye. Escribirlos obligaría a inventar las proposiciones, pares de SKOS y consultas SPARQL.
3. "el comando y su forma en el SDK": no se fija el nombre del comando ni la firma de la función SDK. Elegirlos obligaría a inventar la superficie pública.
4. "Mandar el caso al oráculo ... sale como delegado": "delegado" no está entre los cinco estados listados en Goal. No se sabe si es un sexto estado o un tipo de untested o cantTell.
5. "las que Datalog ya admite" / "las que no admite": el subconjunto de SPARQL que admite graph-query no está definido en el input. Clasificar cada consulta obligaría a decidir esa frontera.
6. "un caso que debe fallar y falla" por nivel: no se indica qué caso negativo usar en cada nivel.

## DRY-RUN

Hipotéticamente, un ejecutor futuro haría esto sin ejecutar nada ahora:

- **Lecturas:** el borrador (§2 a §5, §7), el archivo de la segunda corrida, y components/rdf, vocabulary (compiler y :lost), sparql, graph-query, export-rdf, export-rdf-check y adapters/semantic.
- **Cambios previstos:** tests primero, por caso y nivel, con control negativo; un directorio de casos; el comando y su función SDK; la tabla de salida; la ayuda de primer nivel (sacar «not yet») y docs/v2/06-superficies-y-cli.md.
- **Dependencias:** rdflib, owlrl y pyoxigraph ya presentes; la frontera de Datalog definida.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados; `bb lint`; SPARQL con las mismas filas en graph-query y pyoxigraph; diez filas en la tabla; ninguna fila passed sin ejecución contra el oráculo.

## FUTURO

- Decisión humana de JP: ubicación de los casos (ambigüedad 1).
- Producción de otro nodo: definición del subconjunto de SPARQL que admite Datalog, y el contenido de los casos mínimos si no está en el borrador.
- Decisión humana: si «delegado» es un estado propio (ambigüedad 4).
