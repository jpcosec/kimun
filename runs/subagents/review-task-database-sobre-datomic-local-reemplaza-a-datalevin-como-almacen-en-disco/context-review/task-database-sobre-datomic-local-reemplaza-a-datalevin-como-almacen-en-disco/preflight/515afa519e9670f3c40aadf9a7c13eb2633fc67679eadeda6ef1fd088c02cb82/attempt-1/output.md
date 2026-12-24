REFORMULACION
- Propósito: reemplazar Datalevin por Datomic Local como almacén en disco del grafo de kimun, creando components/database (corte 2 del diseño aceptado en docs/v2/drafts/diseno-database-datomic.md).
- Resultado: components/database existe sobre com.datomic/local; un proyecto se guarda y reabre desde ahí; components/datalevin, su pod y el almacenamiento compacto desaparecen. Se verifica con un test que publica, cierra, reabre y obtiene el mismo db, y con rg sin restos de datalevin fuera del aviso de doctor.
- Repo: kimun (/home/jp/proyectos/kimun).
- Límites: dentro, database (open, close!, publish!, db, with-ops, q, pull), EngineStore persistente sobre database, project-session, doctor, package-contract, opciones --datalevin/--compact, versions.edn, bb.edn, release y CI. Fuera: evaluador de query.datalog y motor en memoria (corte 3), escrituras de sesión con publish! (corte 4), lectores de (:db @state) (corte 5), what-if, load-sources!, ensure-vocab!, eval! y session/repl.cljc.

AMBIGUEDADES
1. "Interface del diseño" — cita: "con open, close!, publish!, db, with-ops, q y pull según la sección Interface del diseño". Obligaría a inventar las firmas y semántica exactas si el documento referenciado no las define o no se consulta en este revisor, que no tiene acceso al archivo.
2. "el diseño aceptado" — cita: "El diseño aceptado (docs/v2/drafts/diseno-database-datomic.md)". El nombre dice "drafts"; no está claro si está aceptado o es borrador, y obligaría a suponer su estado.
3. "Las medidas del paso 7 están en el diseño" — cita: "Las medidas del paso 7 están en el diseño". Obligaría a asumir qué métricas, umbrales y formato de reporte existen, dado que no se aportan.
4. "Si reabrir desde disco no es más rápido que hoy" — cita: "Si reabrir desde disco no es más rápido que hoy, la memoria queda como opción por defecto". No define el criterio de "más rápido" ni la línea base, así que obligaría a inventar umbral.
5. "tests web" / "bb test" — cita: "bb test" en Validation sin definición de qué suites corren ni si incluye los nuevos tests de database; obligaría a suponer la cobertura.
6. "el EngineStore persistente … hecho sobre database" — cita: "el EngineStore persistente de components/session/src/kimun/session/engine.cljc". La forma de read-watermark, hydrate-db, apply-delta! y list-activities no se especifica aquí.
7. "engine_mappings.cljc si solo lo usa su test" — cita: textual. La condición de uso no se verifica en el input; obligaría a suponer el estado del código.
8. "una base por proyecto y rama" — cita: "una base por proyecto y rama, almacén en .kimun/database". No se explica cómo se nombra la rama ni qué ocurre al cambiar de rama.

FUTURO
- Un ejecutor o humano debe confirmar el estado del diseño (docs/v2/drafts/...) y resolver las ambigüedades antes de implementar.
- Decidir si el paso 7 (medidas) lo ejecuta el ejecutor o se hace manualmente.
- Un humano decide si la memoria pasa a ser el default si la reapertura no mejora.

DRY-RUN
- Lecturas hipotéticas: el diseño en docs/v2/drafts/diseno-database-datomic.md; components/session/src/kimun/session/engine.cljc; project-session; doctor; package-contract; versions.edn, bb.edn, release y CI; rg de datalevin para inventariar usos.
- Cambios previstos: crear components/database con esquema, conversión graph↔transacciones y EngineStore persistente; ajustar project-session y las opciones CLI; borrar components/datalevin, make-datalevin-engine, compact-dir! y el pod en versions.edn y CI; añadir un test de publicar/cerrar/reabrir.
- Dependencias: depende de task-bb-test-corre-solo-lo-que-corre-en-babashka.
- Validaciones futuras: clojure -M:poly check, bb lint, scripts/test_jvm.sh, bb test, bb test-python, y rg -i datalevin sin resultados fuera del aviso de doctor.
