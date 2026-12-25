## REFORMULACION

- **Propósito:** Impedir que lo transactado solo en la sesión de `session/transact!` se escriba en la base guardada con `--engine database`. La base se deriva de los archivos, así que no debe contener datos que no salgan de ellos.
- **Resultado:** `transact!` actualiza la sesión sin publicar. Una publicación causada por un archivo tampoco arrastra lo transactado en sesión. Un test reproduce hoy el fallo y después pasa.
- **Repo:** `/home/jp/proyectos/kimun`, con foco en `components/session` (`session.cljc`, `engine.cljc`) y sus tests.
- **Límites:** No tocar `apply-incremental!`, `journal`, el motor en memoria ni Datomic por defecto. Las validaciones son `scripts/test_jvm.sh`, `bb lint` y `clojure -M:poly check`.

## AMBIGUEDADES

1. **"transact! actualiza la sesión sin publicar"**: no dice cómo separar el estado de sesión de la publicación. Obligaría a inventar el mecanismo (¿flag, buffer, otro almacén?).
2. **"Revisar los demás caminos que llaman apply-delta! y decir en el commit cuáles publican y por qué"**: no enumera esos caminos ni fija el criterio de "publicar". Obligaría a decidir qué cuenta como publicación legítima.
3. **"Una publicación posterior causada por un archivo tampoco arrastra lo transactado en la sesión"**: no especifica si la publicación reconstruye la base desde los archivos o solo aplica el delta del archivo. Obligaría a elegir la semántica.
4. **"d-q sigue viendo lo transactado"**: `d-q` no se define en el input (¿función, API, consulta?). Obligaría a suponer su firma y su contexto de uso en el test.
5. **"Test que falla hoy: abrir con la base, transactar en la sesión, cerrar, reabrir y comparar"**: no indica el fixture ni la base de partida. Obligaría a inventar datos de prueba.

## DRY-RUN

*Hipotético, sin ejecutar nada.*

- **Lecturas:** `components/session/session.cljc` (`transact!`), `components/session/engine.cljc`, los callers de `apply-delta!` (búsqueda en el repo), `docs/v2/drafts/diseno-database-datomic.md` y los tests de sesión existentes.
- **Cambios previstos:** un test nuevo que falle hoy (pasos 1 y 3); ajuste de `transact!` para que no publique; revisión de los callers de `apply-delta!` con justificación en el mensaje del commit.
- **Dependencias:** `depends_on` vacío. Solo la referencia al diseño de Datomic.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint` y `clojure -M:poly check`. Además, el test de reapertura y la visibilidad de `d-q` dentro de la sesión.

## FUTURO

- Decidir la semántica de publicación ante cambios de archivos (reconstrucción completa frente a delta): decisión humana de diseño.
- Qué caminos de `apply-delta!` deben publicar: decisión humana, a documentar en el commit.
- Escribir el código, los tests y el commit: lo hace el ejecutor posterior.
