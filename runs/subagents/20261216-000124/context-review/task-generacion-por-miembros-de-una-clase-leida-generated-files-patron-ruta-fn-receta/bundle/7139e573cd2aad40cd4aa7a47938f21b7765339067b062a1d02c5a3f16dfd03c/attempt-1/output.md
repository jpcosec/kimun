## REFORMULACION

Encargo: implementar en `components/declare` y `components/ops` la expansión de `(generated (files patrón) ruta-fn receta)` después de las readings, para que un miembro nuevo de la clase leída aparezca automáticamente en `declare generate` y en `--check` sin editar la declaración. Resultado: un `.md` generado por miembro; `--check` detecta miembros nuevos como huérfanos/saltantes y un miembro borrado no deja archivo generado silencioso. Repo: `/home/jp/proyectos/kimun`. Límites: `components/declare` (macro `generated` y estado), `components/ops` `declare generate` y `--check` (expansión y manifiesto de huérfanos por patrón), más hallazgos secundarios solo si encajan en el mismo corte. Validación: `bb lint` y `bb test kimun.declare kimun.cli.declare kimun.cli.generate`.

## AMBIGUEDADES

1. «(generated (files patrón) ruta-fn receta)»: no se define la forma exacta de `ruta-fn` ni de `receta` (firma, argumentos, cómo produce el destino). Obliga a inventar el contrato de la macro.
2. «un miembro borrado no deja archivo generado silencioso»: no se especifica si debe borrarse el archivo, reportarse como obsoleto o fallar. Obliga a inventar la política de limpieza.
3. «Hallazgos secundarios de la misma nota, si encajan en el mismo corte»: no se delimita qué significa “encajan” ni si son obligatorios. Obliga a decidir alcance.
4. «la expansión del patrón se resuelve después de las readings»: no se indica el punto exacto de evaluación ni cómo interactúa con el estado previo. Obliga a inventar el orden interno.
5. El input declara un cold-bundle con rituales, pills, átomos y archivos nombrados, pero solo aporta el TaskDoc; faltan la nota `desk/inbox/20261215-170114-...` y las fuentes del repo. Obliga a suponer su contenido.

## DRY-RUN

Lecturas hipotéticas: TaskDoc, nota del inbox, macro `generated` y estado en `components/declare`, `declare generate`/`--check`, tests existentes. Cambios previstos: ampliar la macro/estado para guardar patrón y receta; expandir el patrón tras readings; generar un `.md` por miembro; en `--check`, comparar miembros esperados contra archivos/manifiesto para reportar huérfanos/saltantes y borrados; pruebas de aceptación. Dependencias: resolución de `files` y orden respecto a readings; estado previo para detectar borrados; utilidades de escritura/borrado. Validaciones futuras: `bb lint`; `bb test kimun.declare kimun.cli.declare kimun.cli.generate`; escenario con patrón `desk/atoms/**/*.md` y declaración única. No se ejecuta nada.

## FUTURO

Otro nodo o humano debe aportar la nota referenciada, las fuentes/pills/rituales ausentes y decidir el alcance de los hallazgos secundarios y la política de archivos obsoletos.
