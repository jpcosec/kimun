## REFORMULACION

- **Propósito:** que cada publicación sea atómica. Una publicación se escribe en una transacción que comprueba la cabeza esperada dentro (`:db/cas`), y las bajas usan `:db/retractEntity`. Así no quedan entidades a medias ni se pierden cambios bajo concurrencia.
- **Resultado:** `publish!` escribe un lote único por transacción. Solo la primera carga grande va por fases, y la cabeza se mueve en la última. Se eliminan `max-tx-items`, `phase`, el marcador `publishing/complete?` y `gone` en proposiciones. Quitar `resources/kimun/vocab/sh.clj` deja 0 entidades a medias, medido antes y después.
- **Repo:** kimun. Alcance: `components/database`, `components/graph-store`, sus tests y los consumidores directos de `publish!` si cambia su contrato.
- **Límites:** quedan fuera T3/B1, T4/A1, T8 y la limpieza de nodos sin nombre. Se usa `:db/cas`, no función de transacción.

## AMBIGUEDADES

1. «se rechaza la baja o se quita, lo que el núcleo ya garantice». No se fija qué pasa con una referencia colgante; habría que elegir el comportamiento.
2. «que no cabe en una transacción». No hay tope numérico; el umbral de las fases sería inventado.
3. «si JP elige función de transacción es otro cambio». La decisión está abierta, aunque el alcance dice `:db/cas`.
4. «schema-version sube si el esquema cambia». No se dice si el esquema cambia.
5. «(:head/key, :head/t, :head/batch)» y «lote único». No se define qué es `:head/t` ni cómo se genera el lote.
6. «un script en el directorio de la corrida». No está claro si es el `medir.clj` existente o uno nuevo.
7. «los consumidores directos de publish!». No se listan.
8. «gone para proposiciones». No se dice si se borra el atributo del esquema o solo su uso.
9. «current_node: ritual-execution», «pills: []», «atoms: []». No llegan rituales del Board ni átomos.
10. Las secciones §3, §4, §6 y §8.4 del diseño se citan, pero su contenido no está en el input.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** docs §3, §4 A3/A4, §6 y §8.4; `medir.clj`; `txfn/`; el código actual de `publish!`, `prop-ops`, `max-tx-items` y `phase`.
- **Cambios previstos:** primero tests nuevos (conflicto de cabeza, lote repetido, baja sin entidades a medias, referencia colgante, carga por fases con lector as-of, carga interrumpida). Luego entidad cabeza, `:pub/batch`, `cas`, `retractEntity` en `prop-ops` y borrado de los restos listados. `schema-version` si aplica.
- **Dependencias:** `graph-store` depende de `database`; los consumidores de `publish!`. Orden: tests, implementación, medición.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces del TaskDoc; `bb lint`; medición antes/después sobre `sh.clj` (número de transacciones y entidades a medias); búsqueda en `src` de `max-tx-items`, `phase` y `publishing`.

## FUTURO

- **Decide un humano:** `:db/cas` frente a función de transacción; el tope de transacción; el criterio ante referencias colgantes; si cambia el esquema y sube `schema-version`; el formato del lote.
- **Produce otro nodo:** el ejecutor escribe tests e implementación. El nodo `ritual-execution` produce los resultados de medición y el cierre.
