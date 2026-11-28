REFORMULACION
Propósito: implementar edición que conserva cambios ajenos mediante fusión a tres vías por líneas. Resultado: `save-blocks!`, `write-file!` y `declare-add!` aceptan `:base`; con hash viejo fusionan si no hay solape, o fallan con `authoring/conflict` y choques; bridge y web lo reflejan. Repo: `/home/jp/proyectos/kimun`. Límites: solo TaskDoc e instrucción; no ejecutar ni leer otros archivos; fuera de alcance lo no listado. No es agregado: es tarea ejecutable. El cold bundle no aporta contenido adicional (pills, átomos y archivos están vacíos).

AMBIGUEDADES
1. “si está integrada” (task-cada-entrada-expone-una-operacion): obliga a inventar si existe la comprobación y cómo invocarla.
2. “salvo que sea idéntica”: no dice idéntica a qué; obliga a inventar la comparación entre `ours` y `theirs`.
3. “salvo que el archivo ya no se lea”: obliga a inventar excepción y formato de error.
4. “base = contenido cargado”: obliga a inventar si es el texto al abrir o el último guardado.
5. “deja Recargar”: obliga a inventar si Recargar queda solo ante conflicto o siempre.
6. “muestra cada choque (lo tuyo y lo de fuera)”: obliga a inventar el formato exacto de presentación.

DRY-RUN
Lecturas previstas: TaskDoc, instrucción, archivos nombrados y tests existentes. Cambios: nuevo `src/kimun/kernel/merge.cljc` y test; `authoring.cljc` y `sexpr_sdk.cljc` aceptan `:base` y llaman `merge3`; `declare-add!` relee y agrega; `server.py` pasa `base`; JSX avisa fusión y muestra conflictos. Dependencias: `bb`, pod treesitter, `memcap`, `flock`, `pytest`, `npm`/vitest/e2e. Validaciones futuras: los cuatro comandos y los criterios de Done When. Sin ejecutar.

FUTURO
Otro nodo implementador produce código y tests; el Board/ritual ejecuta validaciones; un humano decide las ambigüedades 1-6 y confirma contrato de error y UI. Si `task-cada-entrada-expone-una-operacion` no está integrada, otro nodo debe integrarla o declararla no aplicable.
