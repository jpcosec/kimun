## REFORMULACION
- **Propósito:** que poly reconozca los componentes y bases de kimun, y que cada brick declare en su `deps.edn` las librerías que usa, para trabajar con Polylith en la JVM.
- **Resultado:** `poly info` lista 36 componentes y 3 bases; `poly check` sale con 0; ningún brick usa una librería sin declarar. Hay que crear los 6 `deps.edn` que faltan (capabilities, detector, doctor, runtime, specir-core, workspace-io).
- **Repo:** kimun, rama `feat/poly-bricks` sobre `main`.
- **Límites:** no mover código entre bricks; `bb.edn` no cambia; las versiones se declaran solo en `versions.edn`.

## AMBIGUEDADES
1. "los rituales del Board, las pills ligadas, los átomos ligados": el input trae `pills: []` y `atoms: []`, y no incluye ningún ritual. Habría que inventar el contexto de ejecución.
2. "los archivos que el TaskDoc nombra": el frontmatter dice `files: []`. Solo hay rutas en Scope, sin contenido de ningún `src` ni `test`. Habría que inventar qué librerías usa cada brick.
3. "librerías que Babashka trae incluidas": no hay lista ni regla para decidir qué declarar y qué no.
4. "versions.edn (:maven, con polylith/clj-poly)": no se indica la versión de `polylith/clj-poly` ni de ninguna otra librería. Habría que elegirla.
5. "scripts/versions.clj escribe y revisa todos los deps.edn": no se dice si el script existe o hay que crearlo.
6. "depends_on: task-kimun-corre-en-la-jvm-con-su-suite-en-verde": esa tarea no está en el input, así que no se puede comprobar si se cumple.

## DRY-RUN (sin ejecutar)
- **Lecturas previstas:** el TaskDoc; `components/*`, `bases/*` y `projects/*` (`deps.edn`, `src`, `test`); `deps.edn` raíz; `versions.edn`; `scripts/versions.clj`; `scripts/test_jvm.sh`; `bb.edn` (solo lectura).
- **Cambios previstos:** crear los 6 `deps.edn` faltantes; completar `:deps` y `:test` en los existentes; añadir `:local/root` en `projects/*/deps.edn` y en el alias `:dev` raíz; registrar versiones en `versions.edn`; crear o ajustar `scripts/versions.clj` para escribir y validar los `deps.edn`.
- **Dependencias:** la suite JVM de la tarea `depends_on` en verde (pendiente de confirmar); poly 0.3.33.
- **Validaciones futuras:** `poly info` (36 componentes, 3 bases); `poly check` (salida 0); `bb lint` (comando sin especificar); `scripts/test_jvm.sh` completo; commit sin Co-Authored-By.

## FUTURO
- Construir el bundle con rituales, pills, átomos y archivos reales. Lo produce el nodo de bundle.
- Derivar por brick qué librerías usa `src` y `test`. Lo hace el ejecutor.
- Elegir las versiones de `polylith/clj-poly` y del resto. Lo decide una persona.
- Confirmar si la tarea de `depends_on` está cumplida. Lo decide una persona o el Board.
