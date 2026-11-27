## REFORMULACION

Encargo ejecutable de código en el repo `kimun`: ampliar el tipado a documentos, secciones, rangos/frases, código Clojure y docstrings; compactar el AST; corregir el parseo de frontmatter con líneas en blanco; e indexar el propio código de Kimun. El resultado son cambios en los archivos listados (`cst.cljc`, `clojure_anchors.cljc`, `declared_anchors.cljc`, `reading.cljc`, `ast_compact.cljc`, `typing.cljc`, `kimun/architecture.clj`) y sus tests. Límites: solo ese scope; depende de `task-definir-anillos-estrictos...` y `task-implementar-kernel...`; cierre sujeto a lint 0..4 y tests dirigidos con `KIMUN_POD`.

## AMBIGUEDADES

1. “Extender frontmatter en cst.cljc”: no define sintaxis, claves ni compatibilidad. Obliga a inventar el esquema.
2. “exponer code-outline”: no especifica forma de salida ni granularidad. Obliga a inventar contrato.
3. “compact-ast comprime bloques homogeneos”: sin criterio de homogeneidad, umbral ni formato comprimido. Obliga a inventar algoritmo.
4. “infer-structure, cluster-structures”: sin semántica ni entradas/salidas. Obliga a inventar comportamiento.
5. “plugins.typing (validate sobre documentos, secciones, spans, codigo y docstrings)”: no define reglas, errores ni retorno. Obliga a inventar validación.
6. “tipa docstrings del nucleo”: no indica si es frontmatter, ancla o índice. Obliga a inventar representación.
7. “bb lint limpio con anillos 0..4”: los anillos no están definidos en el input. Obliga a inferirlos del repo o del draft referenciado.
8. “y declare read lee kimun/architecture.clj”: “declare read” no está definido. Obliga a inventar comando/API.

## DRY-RUN

Lecturas hipotéticas: TaskDoc, archivos fuente y tests listados, draft de arquitectura y salidas de las dos dependencias. Cambios previstos: corregir `frontmatter-end` con líneas en blanco; resolver `{:def}`, `{:ns}`, `{:docstring}`, `{:ns-docstring}` y `code-outline`; poblar `:code` al leer `.clj/.cljc`; crear `engine.ast_compact` con tres funciones; crear `plugins.typing/validate`; añadir `kimun/architecture.clj`; cubrir con tests. Dependencias: contratos de anillos y kernel. Validaciones futuras: lint, tests dirigidos con `KIMUN_POD` y ejecución de `architecture.clj` sobre `src/kimun/`.

## FUTURO

Un humano debe resolver las ambigüedades de contrato antes de implementar. Las tareas dependientes deben entregar anillos y API de kernel. El revisor valida el cierre y el entorno aporta `KIMUN_POD`.
