REFORMULACION
- Propósito: revisión en frío de la pill `pill-policy-motor-de-subagentes`, leída sin otro contexto, para comprobar si un ejecutor entiende qué harness y modelo usar al despachar subagentes, ejecutores o revisores desde el repo.
- Resultado: reformulación del encargo, lista de ambigüedades con cita textual, y DRY-RUN hipotético. No se ejecuta nada.
- Repo: `kimun` (ruta de trabajo `/home/jp/proyectos/kimun`), ámbito `desk`.
- Límites: solo el documento compuesto y sus vecinos a un salto (`desk/tasks/Board.md`). Sin herramientas ni historial.

AMBIGUEDADES
1. "Haiku para lo simple, Sonnet para lo más complejo": cita "Sonnet (claude --model sonnet) para lo más complejo". No define qué umbral separa "simple" de "complejo"; obligaría a inventar un criterio.
2. "Encargos acotados: solo la Validation de la tarea": cita "Cada encargo se limita a la Validation de la tarea". La pill no dice dónde está esa sección ni qué tarea concreta; el vecino `task-auditoria-de-codigos-de-salida...` no se incluye en el input, así que obligaría a suponer su contenido.
3. "No usar Opus para subagentes salvo que se pida": cita textual. No dice quién pide ni cómo se registra la petición; obligaría a inventar el procedimiento.
4. Modelo de ejecución: cita "Haiku (claude --model haiku)" frente a "Haiku 5.5" en el entorno. No es claro si el identificador `haiku` se resuelve a esa versión; obligaría a suponerlo.
5. Revisiones: cita "deskops review <kind> <task> --engine runtime-claude-haiku". No especifica los valores válidos de `<kind>` ni si `runtime-claude-haiku` existe en `desk/runtimes/`, que la pill menciona pero no incluye.

DRY-RUN (hipotético, sin ejecutar)
- Lecturas previas: la pill y la tarea referenciada en su `Validation`; `desk/runtimes/` para confirmar perfiles.
- Cambios previstos: ninguno en código; un ejecutor futuro elegiría `claude --model haiku` para encargos simples y `claude --model sonnet` para complejos, y lanzaría revisiones con `deskops review`.
- Dependencias: CLI `claude`, `deskops`, herdr para despacho de workers, y el perfil `runtime-claude-haiku`.
- Validaciones futuras: comprobar que ningún comando invoca muse, pi ni opencode; que los perfiles archivados no aparecen; y que el encargo no excede la Validation de la tarea.

FUTURO
- Decidir el umbral operativo entre Haiku y Sonnet (decisión humana del dueño).
- Confirmar si `runtime-claude-haiku` existe y sus `<kind>` válidos (otro nodo o humano con acceso a `desk/runtimes/`).
- Localizar la tarea que define la Validation a la que se limitan los encargos (otro nodo que lea la tarea vinculada).
- Actualizar `desk/tasks/Board.md`, que aún no lista esta pill como enrutada a tareas concretas (decisión humana).
