REFORMULACION
Propósito: extender recetas de generación y la vista Composiciones con procedencia por bloque. Resultado: `kimun.surface.generate` acepta String o vector de bloques, valida ids/anclas, comparte `assemble-blocks` entre preview y generate, y preview expone `:blocks` con `:origin`; la web navega cada bloque a archivo/rango en Anchorings. Repo: `/mnt/ssd/proyectos/kimun`. Límites: solo los archivos listados, `declare generate` conserva bytes, pruebas Clojure/Vitest y evidencia en `runs/subagents/.../REPORT.md`. Es una tarea `task.code` ejecutable, no un agregado.

AMBIGUEDADES
1. “manteniendo `declare generate` identico byte a byte” frente a “aceptar que una receta devuelva … un vector no vacio de bloques”: no aclara si la igualdad aplica solo a recetas String o también a recetas por bloques; obligaría a inventar la semántica de compatibilidad.
2. “`:anchor` opcional-(at ...)”: no define forma, campos ni criterio de “`:anchor` invalido”; obligaría a inventar el esquema y validación.
3. “`:origin {:path :locator :status :lines}`” y “resolucion de `:origin` (con :status y :lines via declared-anchors)”: faltan tipos, valores y API de `declared-anchors`; obligaría a inventar contrato y resolución.
4. “conectar `CompositionsWorkbench.jsx` + bridge”: “bridge” no identifica archivo, API ni flujo de navegación; obligaría a inventarlo.
5. “un bloque sintetico sin `:anchor`” y “1 bloque sin origen”: no aclara si “sin origen” equivale a `:origin nil`; obligaría a decidir equivalencia.
6. “`runs/subagents/YYYY-MM-DD-composiciones-procedencia/REPORT.md`”: no fija fecha concreta; obligaría a elegirla.

DRY-RUN
Lecturas: los seis archivos listados, `declared-anchors`, bridge y pruebas existentes. Cambios previstos: validación de recetas por bloques, `assemble-blocks` puro compartido, `:blocks` en preview, proyección `blockProvenance.js` y conexión UI. Dependencias: tareas previas de recetas y Anchorings, API de anclajes, entorno con pod/flock/memcap y npm. Validaciones futuras: `bb lint`, `bb test`, `bb oracle`, `bin/kimun include check`; `npm test` y `npm run build`; casos de dos anclajes del mismo archivo, anclaje reutilizado, bloque sin ancla e igualdad preview/generate. No se ejecuta nada.

FUTURO
Otros nodos deben entregar la preview de recetas y la resolución documento-anchorings; un humano debe confirmar esquema de `:anchor`, contrato del bridge y semántica de `:origin`. El entorno/CI aporta pod y npm.
