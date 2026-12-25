## REFORMULACION

- **Propósito:** que reabrir un proyecto desde la base (`--engine database`) cueste como máximo 1 s más que reabrirlo en memoria con caché de lectura.
- **Resultado:** `database` lee datoms por lista de atributos como datos simples; `stored` arma el estado sin consultas pull; el jar del servicio incluye las clases compiladas de Datomic; el servicio cierra sus bases al detenerse, al vencer su inactividad y ante SIGTERM; el diseño recoge las medidas (mediana de tres).
- **Repo:** kimun. Afecta a `components/database`, `components/query/.../stored.cljc`, `engine.cljc` de session, `scripts/release.clj`, `bases/service` y `docs/v2/drafts/diseno-database-datomic.md`.
- **Límites:** no cambiar la opción por defecto, no publicar en segundo plano, d-q no lee de database.

## AMBIGUEDADES

1. "cuesta a lo más 1 s más que en memoria **con la caché de lectura**": no define qué caché ni cómo se activa. Obligaría a inventar la línea base.
2. "**con el paquete instalado**" y "Medir **con el paquete**": no dice qué artefacto ni cómo se instala. Obligaría a inventar el procedimiento de medición.
3. "**base en disco por defecto** publicando tras responder" frente a "Fuera: cambiar la opción por defecto, **publicar en segundo plano**": contradicción. Obligaría a elegir cuál prevalece.
4. "**d-q y d-pull sobre database**" frente a "que **d-q lea de database**" en Fuera: contradicción directa sobre d-q.
5. "con el **orden nuevo de cortes**": el orden y el contenido del diseño no están definidos. Obligaría a inventarlos.
6. "Si la diferencia con la memoria **pasa de 1 s**, se informa con el desglose": el Goal exige ≤1 s, pero no dice si la tarea se cierra en ese caso. Obligaría a decidir el estado final.
7. "da **el mismo db** que se publicó": no define el criterio de igualdad (datoms, t, valor completo). Obligaría a fijarlo.
8. "**un test** comprueba que detener el servicio cierra la base": sin nombre ni ubicación; no se sabe si ya existe o hay que crearlo.
9. "al **vencer su inactividad**": sin valor de timeout.
10. "depende de task-lo-que-se-transacta…": su estado no se indica. Obligaría a asumir si está cerrada.

## DRY-RUN

*Hipotético, sin ejecutar nada.*

- **Lecturas:** diseño de Datomic; `components/database`; `stored.cljc`; `engine.cljc`; `scripts/release.clj`; `bases/service`; tests de hidratación existentes.
- **Cambios previstos:** lectura de datoms por atributos en database; reescritura de stored sin pull; inclusión de clases Datomic en el jar; cierre de bases en el servicio; actualización del diseño con cifras.
- **Dependencias:** la tarea predecesora cerrada y el paquete construido por `release.clj`.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb test`, `bb lint`, `clojure -M:poly check`; test de igualdad entre el db hidratado y el publicado; test de cierre al detener el servicio; medición de mediana de tres en memoria con caché y desde base.
- **Evidencia de cierre:** tests y commit.

## FUTURO

- Un humano decide el resultado si la diferencia supera 1 s (cerrar con desglose o reabrir el criterio).
- Un humano confirma el estado de la tarea predecesora.
- Otro nodo produce las cifras medidas y la actualización del diseño, una vez resueltas las ambigüedades 3 y 4.
