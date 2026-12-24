## REFORMULACION

- **Propósito:** que kimun en la JVM, con Polylith, tenga cada brick con sus librerías declaradas, para que `poly` lo reconozca completo y las dependencias no dependan de lo que Babashka trae incluido.
- **Resultado:** `poly info` lista 36 componentes y 3 bases; `poly check` sale con código 0; ningún brick usa una librería que no declara.
- **Repo:** `/home/jp/proyectos/kimun`, rama `feat/poly-bricks` sobre `main`.
- **Límites:** solo se tocan `components/*/deps.edn`, `bases/*/deps.edn`, `deps.edn`, `projects/*/deps.edn`, `versions.edn` y `scripts/versions.clj`. No se mueve código entre bricks ni cambia `bb.edn`. Se crean seis `deps.edn` (capabilities, detector, doctor, runtime, specir-core, workspace-io). Depende de `task-kimun-corre-en-la-jvm-con-su-suite-en-verde`.

## AMBIGUEDADES

1. **"declara en :deps las librerías que requiere su src y en el alias :test las que solo requiere su test"**: no dice qué librerías son. Obligaría a inferirlas leyendo cada `require`/`import` de los 39 bricks.
2. **"los demás tienen :deps vacío aunque usen librerías que Babashka trae incluidas"**: no hay mapeo de esas librerías a coordenadas Maven. Obligaría a elegir artefactos y sus nombres.
3. **"Las versiones se declaran solo en versions.edn (:maven, con polylith/clj-poly)"**: no fija ninguna versión. Obligaría a elegir números de versión concretos.
4. **"se crean los seis que faltan (capabilities, detector, doctor, runtime, specir-core, workspace-io)"**: no dice si son componentes o bases, ni qué librerías llevan. Obligaría a decidir su contenido.
5. **"scripts/versions.clj escribe y revisa todos los deps.edn"**: no dice si el script existe ni cómo se comporta. Obligaría a diseñarlo desde cero.
6. **"Rama feat/poly-bricks, sobre main"**: no dice si la rama ya existe. Obligaría a crearla o reutilizarla sin saberlo.
7. **"suite completa en la JVM"**: no define qué tests entran. Obligaría a decidir el alcance de la validación.

## DRY-RUN

- **Lecturas previstas:** los 30 `deps.edn` existentes, los `src` y `test` de cada brick para deducir requires, `deps.edn` raíz, `versions.edn`, `scripts/versions.clj`, `scripts/test_jvm.sh`, y el estado de la tarea de la que depende.
- **Cambios previstos:** crear 6 `deps.edn`; completar `:deps` y `:test` en cada brick; añadir `:local/root` a `projects/*/deps.edn` y al alias `:dev` raíz; declarar coordenadas en `versions.edn`; hacer que `scripts/versions.clj` escriba y verifique los `deps.edn`.
- **Dependencias:** `poly` 0.3.33, `scripts/test_jvm.sh`, la tarea previa cerrada y la rama creada.
- **Validaciones futuras:** `poly info` (36 componentes, 3 bases); `poly check` con código 0; `bb lint`; suite completa en la JVM; prueba negativa que haga fallar `scripts/versions.clj` ante una coordenada no declarada.
- Nada de lo anterior se ejecuta en esta revisión.

## FUTURO

- Elegir las versiones concretas y el mapeo Babashka→Maven. Lo decide un humano o un nodo de decisión.
- Confirmar que la tarea previa está en verde antes de empezar.
- Decidir el alcance de la "suite completa" (qué tests cuentan).
- Decidir el contenido de los seis bricks nuevos.
- Hacer el merge a `main` y redactar el commit; esto lo decide JP.
