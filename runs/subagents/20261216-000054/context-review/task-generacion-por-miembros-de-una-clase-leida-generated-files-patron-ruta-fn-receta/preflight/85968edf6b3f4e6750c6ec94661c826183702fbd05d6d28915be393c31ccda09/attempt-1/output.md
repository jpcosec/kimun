## REFORMULACION

Encargo: en el repo `kimun`, extender `components/declare` y los comandos `declare generate` / `--check` para que una declaración `(generated (files patrón) ruta-fn receta)` expanda el patrón después de resolver las *readings*, de modo que cada miembro de la clase leída genere un archivo y los miembros nuevos o borrados se detecten sin editar la declaración. Límites: solo macro `generated` y estado asociado en `components/declare`, y expansión/manifiesto de huérfanos en `components/ops`; los hallazgos secundarios de la nota (`str`, `parse-long`, proposiciones completas, timeout, roundtrip YAML) solo si caben en el mismo corte. Validación: `bb lint` y `bb test kimun.declare kimun.cli.declare kimun.cli.generate`. Condición de cierre: con una `reading` y una única declaración sobre `desk/atoms/**/*.md`, `generate` escribe un `.md` por miembro; `--check` marca un miembro nuevo como huérfano/saltante; un miembro borrado no deja un generado silencioso.

## AMBIGUEDADES

1. «(generated (files patrón) ruta-fn receta)»: no define tipos/firma de `patrón`, `ruta-fn`, `receta` ni cómo se obtiene `ruta-fn` por miembro. Obligaría a inventar el contrato de la macro.
2. «la expansión del patrón se resuelve después de las readings»: no precisa el orden exacto ni qué datos de cada *reading* alimentan la expansión. Obligaría a inventar el pipeline.
3. «--check detecta un miembro nuevo como huérfano/saltante»: «huérfano» y «saltante» no se distinguen. Obligaría a inventar el código de salida y el manifiesto.
4. «un miembro borrado no deja archivo generado silencioso»: no dice si se elimina el archivo obsoleto, se reporta o ambas. Obligaría a inventar la política de borrado.
5. «Hallazgos secundarios… si encajan en el mismo corte»: no fija criterio de inclusión. Obligaría a inventar el alcance.
6. «components/declare (macro generated + estado)»: «estado» no se especifica. Obligaría a inventar el modelo de estado.

## DRY-RUN

Hipotético, sin ejecutar: leería la macro `generated` y su estado en `components/declare`, y los comandos en `components/ops`; localizaría los stubs `list-files`/`read-file` (declare.cljc:846-847). Cambios previstos: resolución diferida del patrón tras las *readings*, generación de un archivo por miembro vía `ruta-fn`, manifiesto de artefactos generados y detección de altas/bajas en `--check`. Dependencias: lectura de archivos, estado de generación, CLI. Validaciones futuras: `bb lint`, `bb test kimun.declare kimun.cli.declare kimun.cli.generate` y un caso con `desk/atoms/**/*.md` (alta, baja y `--check`).

## FUTURO

Un nodo ejecutor implementará y correrá las validaciones; un humano decidirá el alcance de los hallazgos secundarios y aprobará el cierre.
