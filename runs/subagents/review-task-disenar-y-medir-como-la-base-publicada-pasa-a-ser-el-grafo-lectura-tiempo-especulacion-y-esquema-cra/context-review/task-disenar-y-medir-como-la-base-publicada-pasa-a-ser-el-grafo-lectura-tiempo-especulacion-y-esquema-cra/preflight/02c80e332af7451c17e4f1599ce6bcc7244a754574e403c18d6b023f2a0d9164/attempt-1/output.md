## REFORMULACION

- **Propósito:** diseñar y medir cómo la base publicada (hoy Datomic Local, respaldo del grafo de mapas) pasa a ser el grafo: lectura, tiempo, especulación y esquema CRAB.
- **Resultado:** borrador `docs/v2/drafts/diseno-grafo-publicado-crab.md` con esquema, orden de cortes y coste para las fases A a D, más scripts de prueba en `runs/research/2026-12-28-crab-datomic` sobre una copia temporal.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no tocar código de producto. Quedan fuera la capa G (sentido y verdad) y la batería de lenguajes formales. Validación: `test -f` del borrador y `bb lint`.

## AMBIGUEDADES

1. "medidas sobre las proposiciones reales de este repo": no indica qué conjunto de proposiciones ni qué tamaño. Obligaría a inventar el dataset y las métricas de coste.
2. "Probar con com.datomic/local": no fija versión ni origen de la dependencia. Obligaría a elegir la versión y el modo de instalación.
3. "Por cada nodo A1–A5, B1–B6, C1–C2 y D1–D8": los nodos no se definen en el encargo, solo en el README referenciado. Si ese README no coincide, habría que inventar su contenido.
4. "comprobar en el código cada punto de ... que el diseño use": no dice qué diseño es (¿`diseno-database-datomic.md` o el nuevo borrador?). Obligaría a elegir la referencia de contraste.
5. "(cas o función de transacción)": deja abierto el mecanismo de cabeza esperada. Obligaría a decidirlo sin criterio dado.
6. "sobre una copia temporal": no indica ruta ni cuándo se elimina. Obligaría a inventar la ubicación.
7. "las tareas abiertas de sesión de solo lectura, valor ilegible y embeddings": no hay identificadores. Obligaría a suponer qué tareas son.
8. Done When exige "el comando y la salida de cada medida", pero Validation solo tiene `test -f` y `bb lint`, sin chequeo de esas salidas. Obliga a decidir si se amplía la validación.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** README del plan (fases A–D), `uso-actual-de-datomic.md`, `conversacion-chatgpt.md`, `diseno-database-datomic.md`, `kimun-spec-grafo-contextual.md`, y el código que implementa cada punto del uso actual.
- **Cambios previstos:** crear el borrador y los scripts de prueba en `runs/research/2026-12-28-crab-datomic`. Ningún cambio en código de producto.
- **Ejecución prevista:** instalar com.datomic/local en la copia temporal. Medir `d-q` y `pull` frente a `graph-query` (filas, tiempo, memoria). Comparar dos publicaciones con `history` o `since`. Probar `with` antes de publicar, probar la cabeza esperada con `cas` o función de transacción, y usar `noHistory` para lo calculado.
- **Dependencias:** acceso a la base en disco, el dataset de proposiciones reales y la versión fijada de la dependencia.
- **Validaciones futuras:** `test -f` del borrador, `bb lint`, igualdad de filas entre `d-q` y `graph-query`, y salida de cada medida incluida en el borrador.

## FUTURO

- Redactar el borrador y los scripts: lo hace un nodo ejecutor.
- Decisiones de JP: métricas y umbrales de coste, versión de com.datomic/local, mecanismo de cabeza esperada, aprobación del orden de cortes y cómo cruza con las tareas de solo lectura, valor ilegible y embeddings.
- Decidir si la validación se amplía para cubrir las salidas de medida.
