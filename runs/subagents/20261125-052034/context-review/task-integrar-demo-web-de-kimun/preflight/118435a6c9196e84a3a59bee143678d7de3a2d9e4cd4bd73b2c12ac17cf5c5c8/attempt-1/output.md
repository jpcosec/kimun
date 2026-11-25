REFORMULACION
Encargo: integrar el commit `fb6dff6b` en `main` para establecer la base verificable de la migración web. Resultado: commit en `main`, build correcto en `prototypes/kimun-web` y recorrido de demo documentado. Repo implícito: `/mnt/ssd/proyectos/kimun`. Límite: solo el prototipo existente. No es un agregado ni paquete no ejecutable; es una tarea ejecutable.

AMBIGUEDADES
1. «Integrar fb6dff6b en main»: no precisa si `main` es local o remoto ni si debe publicarse. Obligaría a inventar si hay `push` y a qué remoto.
2. «Verificar ascendencia, integrar por avance rápido»: no define qué relación exacta comprobar. Obligaría a asumir que `fb6dff6b` debe ser ancestro de `main` y que el avance rápido es posible.
3. «ejecutar la demo»: no indica comando, puerto, URL ni prerequisitos. Obligaría a inventar la invocación.
4. «Recorrer Versiones → Restauración → Guía de trabajo → anclaje de origen»: no detalla acciones ni resultado esperado. Obligaría a inventar criterios de éxito del recorrido.
5. «el recorrido queda documentado»: no indica formato, ruta ni responsable. Obligaría a inventar dónde y cómo documentar.

DRY-RUN
Lecturas: TaskDoc; estado y ramas git; existencia y ascendencia de `fb6dff6b`; `package.json`/lockfile de `prototypes/kimun-web`; documentación existente. Cambios previstos: avanzar `main` por fast-forward hasta `fb6dff6b`, sin modificar el prototipo salvo documentación. Dependencias: commit existente, árbol limpio, ancestro válido, Node/npm y demo ejecutable. Validaciones futuras: `merge-base --is-ancestor`, comprobar que `main` contiene el commit, `npm ci`, `npm run build`, recorrido manual y revisión del documento. Nada se ejecuta aquí.

FUTURO
Un humano debe resolver las ambigüedades: local/remoto y push, comando de demo y ubicación/formato de la documentación. Otro nodo valida después las evidencias de build, recorrido y commit.
