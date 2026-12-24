## REFORMULACION

- **Propósito:** que el render Markdown de kimun produzca texto que, al leerse de nuevo, conserve el contenido cuando el primer bloque de un ítem son guiones o una línea separadora.
- **Resultado:** en `render-item`, si marcador y primera línea se clasifican como separadora, el texto se escapa y la separadora se escribe como `***`. Los casos fijos simples y anidados pasan la ida y vuelta, y también la semilla 1798085140795.
- **Repo:** kimun, rama `fix/item-separador`, componente `components/markdown` (render y `roundtrip_test`).
- **Límites:** dentro, el render y su test de ida y vuelta; fuera, el parser y el resto del formato canónico. Cierre con tests y commit.

## AMBIGUEDADES

1. "un ítem cuyo texto es -- se escribe - --": el caso exacto vive en una nota de inbox que no se entregó. Obligaría a inventar la entrada y su frecuencia.
2. "la suite falla a veces": no se indica qué suite ni qué condición la hace fallar. Obligaría a inventar la causa de la intermitencia.
3. "si marcador y primera línea juntos se clasifican como separadora": no se nombra el clasificador ni su criterio. Obligaría a inventar la regla.
4. "el texto se escapa": no se define el mecanismo de escape. Obligaría a elegir uno.
5. "Casos fijos en roundtrip_test" y "Los casos fijos, simples y anidados": no se listan, ni se define qué es "anidado".
6. "la semilla 1798085140795": no se indica qué generador la usa ni qué prueba la consume.
7. "ON=bb scripts/test_jvm.sh kimun.markdown": no se explica qué hace la variable `ON`.
8. "Fuera: el parser" frente a "pasan la ida y vuelta": la ida y vuelta implica leer. No se aclara si el parser puede cambiar cuando el fallo venga de él. Obligaría a decidir el alcance.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** la tarea; la nota de inbox (no entregada); `components/markdown`, `render-item`, el clasificador de separadora, `roundtrip_test`; `scripts/test_jvm.sh`.
- **Cambios previstos:** en `render-item`, cuando marcador y primera línea forman separadora, escapar el texto y emitir `***`. Añadir casos fijos simples y anidados en `roundtrip_test`.
- **Dependencias:** clasificador de separadora existente; mecanismo de escape por definir; generador con semilla 1798085140795; parser sin cambios salvo decisión.
- **Validaciones futuras:** `clojure -M:poly check`; `bb lint`; `scripts/test_jvm.sh kimun.markdown`; `ON=bb scripts/test_jvm.sh kimun.markdown`; reproducción de la semilla; commit.

## FUTURO

- Un humano decide si el parser entra en alcance cuando la ida y vuelta lo exige.
- El autor de la nota o un humano fija el caso exacto de reproducción y la condición de intermitencia.
- Un humano elige la forma de escape si no queda definida.
- Un nodo ejecutor implementa el cambio y los casos fijos. Eso no se decide en esta revisión.
