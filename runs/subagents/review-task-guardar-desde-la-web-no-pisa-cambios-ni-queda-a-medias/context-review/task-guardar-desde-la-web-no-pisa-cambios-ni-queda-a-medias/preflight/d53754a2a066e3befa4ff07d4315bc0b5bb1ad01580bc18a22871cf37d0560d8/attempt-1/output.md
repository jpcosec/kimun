## REFORMULACION

- **Propósito:** que guardar documentos desde la web no pise cambios concurrentes ni deje lotes a medias.
- **Resultado:** comprobar el hash esperado y escribir en una sola operación, entera o nada. `POST /save` en http solo la invoca. Se conservan formas de respuesta y códigos; `:serve/partial-failure` desaparece si ya no puede ocurrir.
- **Repo:** kimun (Polylith). Referencia: `docs/v2/19-polylith.md`.
- **Límites:** dentro, `POST /save` y la operación de guardado con su test. Fuera: session, declaration, project-session, package-scaffold, otros endpoints e interfaz web.

## AMBIGUEDADES

1. "o el componente que ya tenga la escritura guardada": no dice qué componente. Obligaría a elegir entre project-writer y otro.
2. "guarded-save-many!": no se indica su namespace ni si ya garantiza atomicidad. Si no la garantiza, habría que inventar o modificar su contrato.
3. "Un test que reproduzca cada falla" y "Los dos tests": no se nombran archivos ni casos exactos más allá de las dos descripciones.
4. "el hash que recibe el cliente en /graph y el que compara la escritura son el mismo": no se define el algoritmo ni la fuente del hash. Obligaría a inventarlo.
5. "dice cuál fue": no se especifica el formato del mensaje de error para el documento fallido.
6. "Hooks before-write, actividad y recarga": no se indica dónde viven ni cómo deben dispararse tras la nueva operación.
7. "Conservar la forma de las respuestas y los códigos": no se listan esas formas ni códigos.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `bases/http/views.cljc` (lógica actual de `POST /save`), el componente con `guarded-save-many!`, `docs/v2/19-polylith.md`, y los tests existentes de guardado.
- **Cambios previstos:** añadir los dos tests de reproducción; mover la comprobación y escritura a una operación única en el componente; dejar en `views.cljc` solo la llamada; ajustar respuestas para retirar `:serve/partial-failure` si procede.
- **Dependencias:** el componente de escritura debe exponer la operación con hash esperado por documento; el cliente de `/graph` debe producir el mismo hash.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`. Además, verificar que los dos tests fallan sin el arreglo y pasan con él.

## FUTURO

- Qué componente posee la operación de guardado.
- Si `guarded-save-many!` se reutiliza tal cual o se cambia su contrato.
- Algoritmo y fuente del hash compartido.
- Formato del error por documento y si se retira `:serve/partial-failure`.
- Si el cierre incluye commit (`closeout_evidence` lo pide).
