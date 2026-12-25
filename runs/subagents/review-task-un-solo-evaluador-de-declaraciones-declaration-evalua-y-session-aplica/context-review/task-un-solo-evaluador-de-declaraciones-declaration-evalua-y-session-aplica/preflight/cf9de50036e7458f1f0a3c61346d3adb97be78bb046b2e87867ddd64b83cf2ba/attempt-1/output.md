## REFORMULACION

- **Propósito:** eliminar la copia de los macros del lenguaje de declaraciones que tiene la sesión interactiva, de modo que `kimun.declaration` sea el único evaluador, también en `eval!`.
- **Resultado:** `declaration/interactive` crea un contexto sci con los macros de declaration, sin archivo. Cada forma que declara entrega su op a `:after-load`, que en session es `say!`: la aplica en la base de la sesión, guarda la función que trae y devuelve lo que la base conserva. Se borran `session-impl-fns`, `vocab-macros-src` y `make-sci-session`.
- **Repo:** kimun, rama `refactor/eval-con-declaration`.
- **Límites:** fuera la carga de archivos (ya en 286070d1), Datomic y los lectores de la base de otros componentes. Validaciones: `bb lint`, `bb arch`, `scripts/check_poly.sh`, `scripts/test_jvm.sh`, `bb test`, `bb test-python`, `bb oracle`.

## AMBIGUEDADES

1. "los handlers perdieron en 286070d1 dos formas de declarar": no se nombran las dos formas. Sin ellas, no se sabe qué debe cubrir el test de paridad.
2. "eval rechaza lo mismo que un archivo (ruta de generated fuera del proyecto, :reason en blanco)": no se define qué significa "fuera del proyecto". Habría que inventar el criterio de validación.
3. "guarda la función que trae y devuelve lo que la base conserva": no se especifica la forma de la op ni qué devuelve `say!`.
4. "Un handler o un hook usa el mismo camino": no se identifica qué hook existe. Habría que inventar cuál.
5. "Se borran session-impl-fns, vocab-macros-src y make-sci-session": no se indica quién sustituye a `make-sci-session` en sus llamadores.
6. "session no define macros ni expand-* del lenguaje": no hay lista de los `expand-*`. Habría que inventar cuáles comprobar.
7. "bb oracle": figura como validación sin descripción de qué compara ni cuándo pasa.
8. "el borrador del análisis": no se indica qué sección cambiar. La referencia `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md` no viene con contenido.

## DRY-RUN

Ejecutor hipotético, sin ejecutar nada:

- **Lecturas previstas:** `components/declaration`, `components/session` (`eval!`, `open`, consultas), sus tests y el borrador del análisis.
- **Cambios previstos:** crear el contexto sci en `declaration/interactive`; conectar `:after-load` a `say!`; borrar las tres definiciones de session; ajustar `view_test.cljc` y `applied_test.cljc`.
- **Dependencias:** las dos tareas de `depends_on` deberían estar cerradas antes de empezar. Esto se infiere del campo, no está dicho en el texto.
- **Validaciones futuras:** las siete listadas en REFORMULACION.

## FUTURO

- Un nodo ejecutor produce el diff, los tests y el commit.
- Un humano debe decidir el contrato de la op y de `say!` (punto 3) y la lista de formas que cubre el test de paridad (punto 1), porque son decisiones de diseño, no datos del input.
