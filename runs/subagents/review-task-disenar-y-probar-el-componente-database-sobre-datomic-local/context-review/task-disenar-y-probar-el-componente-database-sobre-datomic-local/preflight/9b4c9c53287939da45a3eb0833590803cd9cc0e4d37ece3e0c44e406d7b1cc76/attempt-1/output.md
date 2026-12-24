**REFORMULACION**
- **Propósito:** definir cómo el componente `database` reemplaza a `session.engine`, `query.datalog` y la sincronización con Datalevin, con una prueba que lo respalde.
- **Resultado:** `docs/v2/drafts/diseno-database-datomic.md` (interface, esquema, qué se borra, tratamiento de bb, orden de cortes, riesgos y medidas), con el comando y la salida de cada medida.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no tocar código del producto; la prueba va en un directorio temporal.

**AMBIGUEDADES**
1. "Un diseño corto": no hay extensión ni criterio de longitud. Obligaría a inventar el tamaño.
2. "una prueba medida": no define métricas ni umbrales. Obligaría a inventar los criterios de aceptación.
3. "con las proposiciones reales del repo": no dice dónde están ni cuáles son. Obligaría a inventar el conjunto de datos.
4. "Fuera: tocar código del producto" frente a "clojure -M:poly check", "bb lint" y "bb test": no aclara si esas validaciones deben pasar o solo ejecutarse. Obligaría a decidir si un fallo bloquea el cierre.
5. "qué se borra" y "orden de cortes": el input pide describirlos sin decir si la tarea decide el borrado. Obligaría a inventar la política de corte.
6. "qué pasa con bb": no indica si bb es destino, legado o se mantiene. Obligaría a inventar la postura.
7. "closeout_evidence: tests, commit": no dice qué se commitea (¿el borrador, la prueba o ambos?) ni a qué rama. Obligaría a inventar el alcance del commit.
8. "com.datomic/local" sin versión: obligaría a elegir una.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `components/{session,query,graph,datalevin}` y sus consumidores.
- **Prueba:** en un directorio temporal, en la JVM con com.datomic/local: cargar, consultar, `as-of`, reabrir; registrar la salida.
- **Cambios previstos:** un archivo nuevo en `docs/v2/drafts/`. La prueba queda fuera del repo.
- **Dependencias:** JVM, clojure CLI, bb, `scripts/test_jvm.sh`, artefacto Datomic Local, datos de las proposiciones.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`. El borrador incluye el comando y la salida de cada una.

**FUTURO**
- Decidir si `session`, `query`, `graph` y `datalevin` se borran, y en qué orden.
- Decidir el destino de bb.
- Decidir qué se commitea y si la prueba entra al repo.
- Aprobar el borrador para salir de `draft`.
- Decidir si un fallo de `poly check` o `bb test` bloquea el cierre.
