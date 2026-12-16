REFORMULACION

- **Propósito:** rediseñar el evaluador anclado apoyándose en las piezas vigentes, porque el diseño anterior quedó desactualizado.
- **Resultado:** un documento de diseño en borrador con qué evalúa, su contrato, su relación con `anchors`/`operational-value`/actividades/SCXML y qué subcomandos quedan o se retiran.
- **Repo:** no se nombra un repositorio por nombre en el input; el trabajo se plantea sobre las rutas relativas citadas del proyecto.
- **Límites:** solo diseño, sin código y sin implementar; el documento queda para aprobación del dueño antes de cualquier implementación.

AMBIGUEDADES

1. Cita: «docs/v2/14» — obligaría a inventar el nombre exacto y completo del archivo al que se refiere ese prefijo.
2. Cita: «el código de anchoring/declare anchors, ops operational-value, activity y scxml» — obligaría a inventar las rutas concretas de esos módulos, porque el input no las fija.
3. Cita: «## Implementation Path» seguido de una sección sin ruta definida — obligaría a inventar el recorrido de ejecución previsto.
4. Cita: «test -f docs/v2/drafts/diseno-evaluador-anclado.md» frente a «el dueño lo revisó» — obligaría a inventar cómo se acredita la revisión, porque la validación formal solo exige que el archivo exista.
5. Cita: «preguntas abiertas marcadas» — obligaría a inventar el formato de marcado, porque no se define una convención.

DRY-RUN

Un ejecutor futuro, hipotéticamente y sin ejecutar nada ahora, leería `docs/archive/v2/09-evaluador-anclado.md`, el documento citado como `docs/v2/14` y el código asociado a `anchoring`/`declare anchors`, `ops operational-value`, `activity` y `scxml`. Con eso contrastaría el diseño viejo con las piezas actuales, definiría el contrato del evaluador, mapearía relaciones y dependencias entre componentes y clasificaría los subcomandos mencionados (`next`, `check`, `rel`, `anchors`, `anchor add`, `derive`) como vigentes o retirados. El cambio previsto sería crear `docs/v2/drafts/diseno-evaluador-anclado.md`. La validación futura prevista es comprobar la existencia de ese archivo; no se prevé cambio de código en este nodo.

FUTURO

Corresponde a otro momento que el dueño revise y apruebe el borrador, que se resuelvan las preguntas abiertas que el documento deje marcadas y que, solo después de esa aprobación, otro nodo decida e implemente el evaluador.
