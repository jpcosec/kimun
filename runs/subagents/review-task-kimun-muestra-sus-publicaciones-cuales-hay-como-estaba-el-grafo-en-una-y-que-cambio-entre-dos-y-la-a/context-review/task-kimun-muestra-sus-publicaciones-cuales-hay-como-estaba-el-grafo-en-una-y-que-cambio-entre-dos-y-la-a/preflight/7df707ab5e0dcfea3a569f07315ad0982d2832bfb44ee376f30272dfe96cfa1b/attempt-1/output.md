## REFORMULACION

- **Propósito:** que kimun pueda mostrar sus publicaciones: listarlas, leer el grafo tal como estaba en una y decir qué afirmaciones y fuentes aparecieron o desaparecieron entre dos. Con esto se contestan las preguntas 3, 4, 5 y parte de la 12 del agente nuevo.
- **Resultado:** listado (orden, lote, commit visto, cuándo), lectura as-of, diff entre dos publicaciones, comando de CLI con su forma en el SDK, entrada en la ayuda y en el catálogo, `docs/v2/06-superficies-y-cli.md` actualizado y tests nuevos.
- **Repo:** kimun (`components/database`, `components/graph-store`, CLI, SDK).
- **Límites:** sin `with`, what-if, validación de reglas en publicaciones pasadas, conservación de historia al rehacer la base, ni atributos de sentido o verdad. No migra d-q ni graph-query.

## AMBIGUEDADES

1. «listar… en orden»: no dice el criterio de orden. Habría que inventar si es por número, fecha o lote.
2. «Una publicación se nombra por número de orden, por lote o por prefijo del commit que vio»: no fija la longitud mínima del prefijo ni cómo resolver un valor que coincide con varias formas.
3. «un comando de CLI y su forma en el SDK» y «exportar lo que haga falta»: no dan el nombre del comando ni de las funciones.
4. «si armar.sh no publica una por revisión… arreglar la causa»: armar.sh no figura en «Dentro», así que no se sabe si su arreglo entra en el alcance.
5. «la parte de 12 que pregunta desde cuándo»: no identifica qué parte es. Y «la respuesta esperada» no se define en este documento.
6. «fuentes (archivo y parte)»: «parte» no se define (línea, sección, rango).
7. «anchorings» y «altas y bajas»: no se define el término, ni si un cambio de contenido sin cambio de id cuenta como baja más alta.
8. «el commit que vio (:pub/head)»: no dice si `:pub/head` guarda el commit de la fuente o el de la publicación.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** `runs/agente-nuevo/2026-12-28-linea-base.md`, `preguntas.md` (3, 4, 5, 6, 12), `resultado-base.md`, `diseno-grafo-publicado-crab.md` §4 B1-B3 y §8.5, `core.cljc` (head, publish!, :pub/batch, :pub/head), `components/graph-store`, `armar.sh`.
- **Cambios previstos:** armar el proyecto de ejemplo y comprobar tres publicaciones; tests en database (orden, as-of, diff igual a la diferencia de conjuntos); funciones de lectura as-of, history y diff; comando de CLI y su forma en el SDK; entradas en ayuda y catálogo; `docs/v2/06`; tests de CLI sobre un proyecto temporal.
- **Dependencias:** las transacciones T2 deben existir en la base publicada, y `armar.sh` debe publicar una por revisión.
- **Validaciones futuras:** `scripts/test_jvm.sh kimun.database kimun.graph-store kimun.command kimun.cli kimun.errors kimun.sdk`; `bb lint`; sobre el ejemplo, el comando responde 3, 4, 5 y la parte de 12; `kimun --help` nombra las publicaciones.

## FUTURO

- JP decide si la corrección de `armar.sh` entra en esta tarea.
- JP fija el nombre del comando y el texto de la ayuda (decisión B4).
- Alguien redacta las respuestas esperadas de las preguntas 3, 4, 5 y 12 en `preguntas.md`.
