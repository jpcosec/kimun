**REFORMULACION**
- **Propósito:** decidir cómo `database` reemplaza a `session.engine`, `query.datalog` y la sincronización con Datalevin, dentro de un repo Polylith.
- **Resultado:** un borrador en `docs/v2/drafts/diseno-database-datomic.md` y una prueba medida con `com.datomic/local` en un directorio temporal.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no tocar código del producto. Sin ejecución en esta revisión.

**AMBIGUEDADES**
1. "Un diseño corto": no hay extensión ni formato definidos. Obligaría a inventar un tamaño.
2. "Una prueba medida que digan cómo…": no se definen métricas ni criterios de éxito. Obligaría a inventarlos.
3. "con las proposiciones reales del repo": no dice cuáles son ni dónde están. Obligaría a inventar el conjunto de datos.
4. "y qué pasa con bb": no se aclara qué debe decidir el borrador sobre bb. Obligaría a suponer la postura.
5. "scripts/test_jvm.sh" y "bb test": no hay contenido ni confirmación de que existan. Obligaría a suponer su comportamiento.
6. "Qué se borra": no se delimita el alcance del borrado. Obligaría a decidir qué componentes entran.
7. "con los rituales del Board, las pills ligadas, los átomos ligados": el input no contiene rituales, y `pills`, `atoms`, `references` y `history` están vacíos. Ninguna de esas fuentes está disponible.
8. "con el comando y la salida de cada medida": no queda claro qué medidas son. Obligaría a inferirlas.
9. `closeout_evidence: tests, commit`: el commit no encaja con "Fuera: tocar código del producto" ni con un borrador. Obligaría a decidir qué se commitea.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `components/session`, `components/query`, `components/graph`, `components/datalevin` y sus consumidores.
- **Cambios previstos:** crear `docs/v2/drafts/diseno-database-datomic.md` con interface, esquema, borrados, tratamiento de bb, orden de cortes, riesgos y medidas. Crear la prueba en un directorio temporal.
- **Dependencias:** JVM, `com.datomic/local`, Clojure CLI, bb, `scripts/test_jvm.sh`.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`.

**FUTURO**
- Decidir si se corrigen los bricks y se parte el componente, o si solo se diseña.
- Decidir si el commit forma parte del cierre.
- Decidir qué entra en el borrado y en el orden de cortes.
