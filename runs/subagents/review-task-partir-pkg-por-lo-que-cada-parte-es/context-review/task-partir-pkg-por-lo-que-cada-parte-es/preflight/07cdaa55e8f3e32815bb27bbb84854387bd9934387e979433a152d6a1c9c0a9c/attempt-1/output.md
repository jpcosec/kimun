**REFORMULACION**
- **Propósito:** dejar `pkg` solo con leer, resolver y verificar paquetes. Lo demás pasa a componentes propios, sin cambiar comportamiento.
- **Resultado:** `manifest`, `resolver` y `governance` quedan en `pkg`. `contracts` pasa a `package-contract`; `scaffold` y `create` a `package-scaffold`; `bridge` y `what_if` a `ontology-bridge`; `capabilities` al componente `capabilities` existente. Tests y referencias se actualizan, sin alias de compatibilidad. Quedan fuera `runs`, `desk`, `docs/v2/drafts` y `bitacora.md`.
- **Repo:** kimun, rama `refactor/partir-pkg` sobre `main`.
- **Límites:** ningún componente que salga de `pkg` tiene más de dos interfaces. Validaciones: `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`.

**AMBIGUEDADES**
1. «Los anillos 1 a 4 de los paquetes de datos se quedan»: no define qué son los anillos. Habría que inventar qué módulos conservar.
2. «scaffold y create a package-scaffold»: no dice si ambos se fusionan en un solo componente. Habría que inventar la estructura.
3. «Una interface es un namespace kimun.<brick>.interface o kimun.<brick>.interface.<sub>»: no aclara si los subnamespaces `<sub>` cuentan para el límite de dos.
4. «Ningún componente que salga de pkg tiene más de dos interfaces»: ningún comando de Validation comprueba esto. Habría que inventar el criterio de conteo.
5. «se mueve la función que lo causa al brick dueño del tema y se anota»: no identifica qué brick es dueño de cada tema ni dónde se anota. Habría que inventar ambas cosas.
6. «Las plantillas de texto de scaffold nombran interfaces»: no dice cuáles son ni qué nombre nuevo llevan.
7. «Los tests se mueven con su código»: no da rutas de destino.
8. «docs vigentes»: «vigentes» solo se define por exclusión. Habría que decidir qué documentos lo son.
9. «capabilities al componente capabilities, que ya existe»: no dice si hay código de capabilities en `pkg` que migrar ni cómo se combina con el componente existente.

**DRY-RUN** (hipotético, nada ejecutado)
- **Lecturas:** listar `components/pkg` y `components/capabilities`; buscar `kimun.pkg` y los namespaces a mover en código, scripts, projects y docs vigentes; localizar los tests asociados.
- **Cambios previstos:** crear la rama; mover namespaces y archivos a los cuatro destinos; actualizar `ns` y `require`; reescribir las plantillas de scaffold; reemplazar referencias sin alias; si hay ciclo, mover la función causante y anotarla.
- **Dependencias:** `poly` operativo; componente `capabilities` existente; decisiones de la sección AMBIGUEDADES resueltas.
- **Validaciones futuras:** las cuatro de Validation, más un conteo de interfaces por componente saliente, que hoy no tiene herramienta asignada.

**FUTURO**
- **Decide un humano:** qué son los anillos; si `scaffold` y `create` se fusionan; qué documentos son vigentes; qué brick posee cada tema en caso de ciclo; cómo cuentan los subnamespaces; qué plantillas cambian y a qué nombre.
- **Produce otro nodo:** la ejecución del movimiento, la actualización de referencias y la validación final.
