## REFORMULACION
- **Propósito:** que todo proyecto se guarde en su base Datomic por defecto, sin pedirlo, y que ningún comando espere a que termine la escritura.
- **Resultado:** un escritor único con cola en hilo propio; el comando responde desde el mapa en memoria; cerrar o detener el servicio espera lo pendiente con un plazo; al reabrir se recupera una publicación cortada; la base vive en `.kimun/database` o en la caché del usuario; `default-engine` pasa a `:database`; un error al publicar va a warnings y a doctor.
- **Repo:** kimun (session, workspace, bases/service, doctor, sus tests, docs/v2 06 y el diseño).
- **Límites:** no tocar d-q ni d-pull, no borrar el evaluador, EngineStore ni el motor en memoria.

## AMBIGUEDADES
1. "si no en el directorio de caché del usuario, por raíz de proyecto, como la caché de lectura": no da la ruta concreta ni dice dónde está la caché de lectura. Habría que inventar la ubicación.
2. "espera lo pendiente, con un plazo": no fija el valor ni si es configurable. Habría que inventar el número.
3. "la próxima apertura rehace la base desde los archivos": no dice qué archivos son la fuente de verdad. Habría que inventarla.
4. "una base tomada por otro proceso siguen en memoria": no define cómo se detecta. Habría que inventar el mecanismo de bloqueo.
5. "Medir con el paquete" y "docs/v2 06": ni el paquete ni el documento están identificados. Habría que adivinarlos.

## DRY-RUN
Sin ejecutar nada, así lo haría un ejecutor futuro:
- **Lecturas:** esta tarea; `docs/v2/drafts/diseno-database-datomic.md`; engine.cljc, session.cljc, project-session, workspace, bases/service, doctor y sus tests; el documento docs/v2 06.
- **Cambios previstos:** cola y escritor único; read-watermark y list-activities solo ven publicaciones completas; espera en cierre y parada; resolución de ruta de base; `default-engine` a `:database` conservando `--memory`, `--engine memory` y `:no-reading`; warnings y doctor; tests para los cinco casos de "Done When"; medición contra main (mediana de tres) y memoria del servicio.
- **Dependencias:** ninguna declarada en `depends_on`; el diseño Datomic es referencia.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb test`, `bb lint`, `clojure -M:poly check`; cifras de medición en el diseño; evidencias de cierre `tests` y `commit`.

## FUTURO
- Un humano debe fijar el valor del plazo de espera al cerrar.
- Un humano o el nodo de diseño debe confirmar la ruta de caché y la fuente de reconstrucción.
- El formato del aviso en warnings lo decide el diseño.
