## REFORMULACION

- **Propósito:** que `kimun.declaration` sea el único evaluador del lenguaje de declaraciones, también en `eval!`, para que las escrituras de declaraciones pasen por un único punto antes de Datomic.
- **Resultado:** `declaration/interactive` crea un contexto sci con los macros de declaration y sin archivo. Cada forma que declara entrega su op a `:after-load`, que en session es `say!`. `say!` aplica la op en la base de la sesión, guarda la función que trae y devuelve lo que la base conserva. Una relación de eval no lleva contexto. Un handler o un hook usa el mismo camino. Se borran `session-impl-fns`, `vocab-macros-src` y `make-sci-session`.
- **Repo:** kimun, rama `refactor/eval-con-declaration`.
- **Límites:** dentro, `components/declaration`, `components/session` (`eval!`, `open`, las consultas), sus tests y el borrador de análisis. Fuera, la carga de archivos (ya en 286070d1), Datomic y los lectores de la base de otros componentes.

## AMBIGUEDADES

1. "eval rechaza lo mismo que un archivo (ruta de generated fuera del proyecto, :reason en blanco)". No se define el error ni el mensaje, ni qué significa ":reason en blanco".
2. "acepta proposiciones consultadas y nodos escritos como mapa". No se especifica el formato de entrada de estas dos formas.
3. "devuelve lo que la base conserva". No queda claro si devuelve la op, el estado de la base o la función.
4. "una sesión sin escrituras las rechaza". No está claro si "las" son expresiones, operaciones o consultas.
5. "Una relación de eval no lleva contexto y def-relation equivale a relation". No se define la diferencia entre `relation` y `def-relation`, ni qué es una "relación de eval".
6. "el borrador del análisis". No se dice qué cambios se esperan en él.
7. "las consultas" dentro de `components/session`. No se listan cuáles.
8. Se borran tres vars de session. No se dice si otros componentes las usan y deben migrarse.

## DRY-RUN

Ejecución hipotética, sin ejecutar nada:

- **Lecturas:** `components/declaration`, `components/session`, `view_test.cljc`, `applied_test.cljc` y `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`.
- **Cambios previstos:** crear el contexto sci en `declaration/interactive`, enrutar `eval!` por declaration, implementar `say!` en session y borrar las tres vars.
- **Dependencias:** las dos tareas de `depends_on` deben estar resueltas antes.
- **Validaciones:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, `bb test-python`, `bb oracle`.

## FUTURO

- Un ejecutor produce el código, los tests y el commit de cierre.
- Un humano decide cuándo fusionar la rama y si las dos tareas de `depends_on` están realmente cerradas.
