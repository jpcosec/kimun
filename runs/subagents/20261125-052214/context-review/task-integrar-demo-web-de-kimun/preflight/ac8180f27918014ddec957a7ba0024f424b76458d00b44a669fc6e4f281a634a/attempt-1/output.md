## REFORMULACION

Encargo ejecutable, no agregado ni paquete. Propósito: establecer una base web verificable de Kimun integrando localmente el commit `fb6dff6b` en `main`, sin publicar. Resultado: commit integrado por avance rápido, build correcto en `prototypes/kimun-web` con Node 22.12+, recorrido funcional documentado y `REPORT.md` con comandos y resultados. Repo implícito: `/mnt/ssd/proyectos/kimun`. Límites: solo el prototipo existente; `main` local; `git merge --ff-only`; no publicar; validar restauración de versión y anclajes.

## AMBIGUEDADES

1. “Integrar fb6dff6b en main”: hash abreviado sin repo/remoto/ref de origen. Obligaría a inventar SHA completo y referencia exacta.
2. “verificando que HEAD local es ancestro del commit”: no indica comando ni conducta si falla. Obligaría a inventar comprobación y fallback.
3. “En prototypes/kimun-web”: ruta relativa sin raíz explícita. Obligaría a inventar el directorio base.
4. “Seguir el Recorrido del README”: no identifica README ni recorrido. Obligaría a inventar archivo y pasos.
5. “el bloque Cómo restaurar una versión y el salto a su rango en Anchorings”: no define evidencia de éxito. Obligaría a inventar acciones y resultado esperado.
6. “runs/subagents/YYYY-MM-DD-integrar-demo/REPORT.md”: patrón de fecha y carpeta imprecisos. Obligaría a inventar fecha y estructura.
7. “Node 22.12+”: no especifica gestor de versiones. Obligaría a inventar cómo seleccionarlo.

## DRY-RUN

Lecturas: TaskDoc, README del prototipo, estado/log de Git y manifiestos npm. Cambios previstos: merge local `--ff-only`; `npm ci` (posible ajuste de `node_modules`/lock), `npm run build` (artefactos), `npm run dev` temporal y creación de `REPORT.md`. Dependencias: commit disponible, árbol limpio, ancestría válida, Node 22.12+ y red para npm. Validaciones futuras: ancestría, build, recorrido Versiones → Restauración → Guía de trabajo → anclaje de origen y registro reproducible. Sin ejecutar nada.

## FUTURO

Un ejecutor posterior realizará el merge, build y recorrido, y producirá el `REPORT.md`. Un humano o nodo validador decidirá si la evidencia basta para cerrar la tarea y cambiar su estado.
