## REFORMULACION

Encargo: adoptar el principio de `docs/v2/principios.md` según el cual un guardado no se rechaza entero si el cambio ajeno está en otro párrafo. Resultado: un `merge3` puro por líneas en anillo 0; que `save-blocks!`, `write-file!` y `declare-add!` acepten `:base` además de `:expected-hash` y fusionen conservando lo ajeno; que el solape lance `authoring/conflict` con `data`; y que la web avise la fusión y muestre cada choque. Repo: kimun, tocando `src/kimun/kernel/merge.cljc`, `src/kimun/plugins/authoring.cljc`, `sexpr_sdk.cljc`, el bridge y las vistas React. Límites: solo la lista "Dentro"; no hay lista de fuera de alcance.

## AMBIGUEDADES

1. "Con :expected-hash viejo y la version base que se vio": no define formato ni procedencia de `:expected-hash` ni cómo llega `:base` a cada escritura; obligaría a inventar firmas.
2. "pasando la comprobacion de la tarea task-cada-entrada-expone-una-operacion si esta integrada": no dice cómo detectar que está integrada ni qué validación ejecutar; obligaría a inventar acoplamiento condicional.
3. "la web muestra los choques" / "deja Recargar": no especifica formato, componente ni flujo; obligaría a inventar UX.
4. "un namespace nuevo de anillo 0": no cita las convenciones de anillo 0; obligaría a inventar reglas de dependencias.
5. "salvo que el archivo ya no se lea": no define respuesta en ese caso; obligaría a inventar el error.
6. Scope declara "what is out of scope" pero solo enumera "Dentro"; obligaría a inventar qué no tocar.

## DRY-RUN

Lecturas: `docs/v2/principios.md`, `authoring.cljc`, `sexpr_sdk.cljc`, `bridge/server.py`, `AuthorWorkspace.jsx`, `RelationDialog.jsx`, tests existentes. Cambios previstos: crear `merge.cljc` y su test; modificar las tres escrituras; pasar `base` desde el bridge; avisar fusión y renderizar choques en las vistas. Dependencias: `task-cada-entrada-expone-una-operacion` (condicional), `bb`, `memcap`, `pytest`, `npm`. Validaciones futuras: los cinco comandos de Validation y los criterios de Done When.

## FUTURO

Un humano decide la semántica exacta de solape y la UX de conflictos; otro nodo entrega o no la tarea dependiente; la infraestructura e2e debe estar disponible.
