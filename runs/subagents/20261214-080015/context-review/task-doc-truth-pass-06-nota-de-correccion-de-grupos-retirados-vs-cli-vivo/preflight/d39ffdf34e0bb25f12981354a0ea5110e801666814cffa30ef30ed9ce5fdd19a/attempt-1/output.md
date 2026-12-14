## REFORMULACION

Encargo: añadir a `docs/v2/06-superficies-y-cli.md` una nota de corrección fechada 2026-12-13 en la cabecera (tras título/primer blockquote), declarando que el cuerpo inferior es contrato histórico de la era store; listar los grupos CLI vivos con propósito de una línea verificado contra `src/kimun/face/cli/main.cljc:26-49` y `bin/kimun --help`; nombrar explícitamente como retirados (2026-12-02) los grupos obsoletos. Resultado observable: la nota coincide exactamente con `--help`, sin afirmaciones en presente sobre verbos retirados. Límites: solo nota superior del doc y archivo de tarea; fuera cuerpo, código y otros docs. Repo: kimun.

## AMBIGUEDADES

1. «in 05-estado style» — no se aporta `05-estado` ni su formato; obligaría a inventar estructura, encabezado y tono de la nota.
2. «with per-group one-line purpose» — el input no da los propósitos; obligaría a redactarlos (o inferirlos) sin fuente citada.
3. «./bin/kimun --help (KIMUN_POD set)» — no se especifica valor/ruta de `KIMUN_POD`; obligaría a inventar la configuración del entorno.
4. «deskops graph missing --root .» — no se indica resultado esperado (¿exit 0? ¿lista vacía?); obligaría a inventar el criterio de éxito.
5. «include (check/gitignore/hook only)» frente a «bin/kimun graph/find/include build -> exit 6»: no queda claro si `include` es vivo, retirado o parcial; obligaría a decidir su clasificación.
6. «IN: ... + task file» — no se dice qué edición del archivo de tarea corresponde (¿estado, historia?); obligaría a inventarla.
7. Referencia «f2ac7b5d» — hash opaco sin contexto; obligaría a adivinar su rol.

## DRY-RUN

Lecturas: `docs/v2/06`, `main.cljc:26-49`, `runs/.../tester-summary.md`, un `05-estado` como patrón, `bin/kimun --help`. Cambios previstos: insertar bloque de nota fechado; actualizar metadatos del archivo de tarea. Dependencias: binario `bin/kimun` funcional, `KIMUN_POD`, `deskops`. Validaciones futuras: `bin/kimun include check`; `deskops graph missing --root .`; probes de verbos retirados esperando exit 6.

## FUTURO

Un nodo tester ejecutará los probes de verbos retirados (exit 6). Un humano decidirá el formato exacto «05-estado», la redacción de propósitos por grupo y el valor de `KIMUN_POD`. La clasificación final de `include` requiere confirmación humana.
