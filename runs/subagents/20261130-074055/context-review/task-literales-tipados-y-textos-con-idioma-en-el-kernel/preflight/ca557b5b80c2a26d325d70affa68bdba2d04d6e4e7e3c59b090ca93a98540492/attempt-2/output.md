## REFORMULACION

El nodo es una tarea ejecutable `task.code`, no un agregado. Su propósito es incorporar al kernel literales tipados XSD y textos con idioma sin alterar los ids existentes. El resultado esperado es que una proposición acepte, como B o como A donde ya se admite literal, mapas `{:literal ... :datatype "xsd:..."}` o `{:literal ... :lang "..."}`, reconocidos como `:literal`, validados léxicamente, leídos mediante tags `#xsd/...`, `#lang/...` y `#inst`, almacenados en `kernel.graph.db` y Datalevin, consultables por Datalog y mostrados con tipo por las operaciones actuales. Repo: worktree nuevo `/home/jp/proyectos/kimun-literales`, rama `feat/literales`, desde `main`. Límites: quedan fuera términos anónimos, colecciones, IRI por contexto, vocabularios, QUDT, conversiones y comparación por valor; solo igualdad de forma léxica y tipo.

## AMBIGUEDADES

1. «una forma lexica invalida es el error graph/bad-literal con el tipo y la forma»: no se define el formato exacto del error ni su payload; obligaría a inventar mensaje, claves y representación.
2. «se compara (certainty)»: no se indica el comando o mecanismo concreto; obligaría a inventar cómo obtener y comparar esa referencia.
3. «con su id congelado»: no se especifica cómo calcular o fijar el id esperado en `test/fixtures/nodes.edn`; obligaría a inventar el procedimiento.
4. «REPORT.md lo escribe el coordinador»: no aclara si el ejecutor debe dejar material para ese informe o solo evidencia; obligaría a inventar la frontera de responsabilidad.

## DRY-RUN

Lecturas previstas: TaskDoc, documentos citados, `kimun.kernel.graph.types`, `kimun.kernel.query.datalog`, `kimun-schema`, lector `lib.declare`, `lib.session`, SDK, fixtures, `scripts/canon_oracle.py` y pruebas. Cambios previstos: nuevo `kimun.kernel.graph.literal`; ampliación de `node-kind`; tags y `#inst`; atributos Datalevin; consultas Datalog; salidas SDK; documentación; fixtures con ids congelados. Dependencias: regex XSD 1.1, subconjunto EDN de canon y esquema Datalevin. Validaciones futuras: las cinco listadas en Validation, sin ejecutarlas ahora.

## FUTURO

El coordinador redacta `REPORT.md`; un humano decide si acepta un cambio en `canon_oracle.py` y aprueba la integración. Otros nodos abordarán vocabularios, comparación por valor y decisiones pendientes.
