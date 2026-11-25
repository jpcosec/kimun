## REFORMULACION

Propósito: producir un corte verificable del plan de Kimun mediante una capacidad MCP de “Code Mode” de solo lectura. Resultado: publicar un catálogo y evaluar Clojure SCI en un proceso terminable, con namespace fijo, sin interop y con funciones autorizadas de declaraciones y anclajes; límites de 5 segundos y 64 KiB de respuesta; rechazar escritura, red y ejecución de procesos. Repositorio: no identificado en el input; solo consta la ruta del TaskDoc. Límites: no es un agregado ni un paquete no ejecutable, sino una tarea `task.code`; no declara `depends_on`, `files` ni referencias.

## AMBIGUEDADES

1. “Entregar un corte verificable del plan de Kimun.” No define “corte” ni el plan; obligaría a inventar alcance y versión.
2. “Publicar catálogo y evaluación Clojure SCI en proceso terminable” no precisa qué catálogo, qué se publica ni qué hace “terminable”; obligaría a inventar artefacto y ciclo de vida.
3. “namespace fijo” no indica cuál; obligaría a inventar el nombre.
4. “funciones autorizadas de declaraciones y anclajes” no lista funciones ni firmas; obligaría a inventar API y permisos.
5. “Cinco segundos y 64 KiB de respuesta.” no aclara si son por llamada, totales o por evaluación; obligaría a inventar la política exacta.
6. “Agrupar anclajes mutados por archivo” no define “anclaje mutado” ni el criterio de agrupación; obligaría a inventar el algoritmo.
7. “cortar bucle infinito y probar que MCP sigue respondiendo” no define cómo cortar ni qué cuenta como respuesta; obligaría a inventar timeout y health check.
8. “rechazar escritura, red y ejecución de procesos” no enumera superficies ni errores esperados; obligaría a inventar controles y mensajes.

## DRY-RUN

Lecturas: el TaskDoc y, si existieran, plan de Kimun, repositorio y catálogo/API; no están declarados. Cambios previstos: módulo MCP de solo lectura, sandbox SCI, namespace fijo, allowlist de funciones, límites de tiempo/tamaño y pruebas. Dependencias: SCI, servidor MCP y harness de pruebas; `depends_on` y `files` están vacíos. Validaciones futuras: agrupación por archivo, corte de bucle infinito, respuesta de MCP, rechazo de escritura/red/procesos y límites 5 s/64 KiB. Sin ejecutar nada.

## FUTURO

Otro nodo o un humano debe aportar repositorio y plan, definir catálogo/API, política de autorización, namespace y firmas, entorno de prueba y aprobar la interpretación de límites.
