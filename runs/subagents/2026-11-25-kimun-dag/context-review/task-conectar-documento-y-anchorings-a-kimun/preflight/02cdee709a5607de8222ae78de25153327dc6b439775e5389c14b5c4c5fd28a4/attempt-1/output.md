## REFORMULACION

Propósito: entregar un corte verificable que conecte Documento y Anchorings con Kimun. Resultado: un adaptador Python de solo lectura para archivos versionados, con rutas confinadas al proyecto y consultas a un proceso persistente `kimun mcp`. Repo: `/mnt/ssd/proyectos/kimun`. Límites: no se define modificación de archivos ni operaciones fuera del proyecto; el TaskDoc está en `draft`, sin `summary`, `files` ni `atoms`, y depende de dos tareas. No es un agregado: es una tarea `task.code`.

## AMBIGUEDADES

1. «Conectar Documento y Anchorings a Kimun» no define contratos ni puntos de integración; obligaría a inventar APIs y formato de intercambio.
2. «Crear adaptador Python de solo lectura para archivos versionados» no indica módulo, raíz de archivos ni selección de versiones; obligaría a inventar ubicación y política de lectura.
3. «confinar rutas al proyecto» no precisa raíz, canonicalización ni tratamiento de symlinks; obligaría a inventar la política de seguridad.
4. «consultar un proceso persistente kimun mcp» no especifica transporte, arranque, reconexión ni cierre; obligaría a inventar el ciclo de vida.
5. «verificar anclaje sin coincidencia» no define si debe fallar, devolver nulo o advertir; obligaría a inventar la semántica esperada.
6. «Se conserva evidencia de esta prueba» no indica formato ni destino; obligaría a inventar el artefacto de evidencia.

## DRY-RUN

Un ejecutor futuro leería este TaskDoc, los resultados de `task-aplicar-astryx-y-mostrar-codigo` y `task-resolver-anclajes-estructurales-de-clojure`, y exploraría el código de Documento, Anchorings y Kimun MCP. Después identificaría interfaces, implementaría el adaptador y su conexión, añadiría pruebas y fixtures, y ejecutaría validaciones: abrir Markdown y Clojure reales, comprobar el caso de anclaje sin coincidencia y rechazar rutas fuera del proyecto. Dependencias: ambas tareas y un proceso MCP disponible. No se ejecuta nada.

## FUTURO

Las tareas dependientes deben aportar sus interfaces y artefactos; el responsable del proceso MCP debe proporcionar el endpoint persistente; un nodo humano o ritual debe validar la evidencia y cerrar la tarea. Otro nodo puede completar metadatos hoy vacíos.
