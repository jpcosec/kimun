## REFORMULACION

Encargo: añadir a `docs/v2/06-superficies-y-cli.md` una nota de corrección fechada el 2026-12-13, al inicio, sin reescribir el cuerpo. La nota debe declarar que el cuerpo es contrato histórico de la era “store”, listar los grupos vivos con una línea de propósito verificada contra `./bin/kimun --help` y `src/kimun/face/cli/main.cljc:26-49`, y nombrar explícitamente los grupos retirados el 2026-12-02. Resultado: documento con autoridad histórica acotada y lista viva correcta. Repo: `kimun`. Límites: solo nota superior y archivo de tarea; fuera cuerpo, código y otros docs.

## AMBIGUEDADES

1. “verified against bin/kimun --help/main.cljc” — no define qué hacer si `--help` y `main.cljc` discrepan; obligaría a inventar precedencia.
2. “current live group list with per-group one-line purpose” — no da los textos de propósito; obligaría a inventar redacción.
3. “Insert dated note after title/first blockquote in 05-estado style” — el input no define ese estilo; obligaría a inventar formato.
4. “Probe ./bin/kimun --help (KIMUN_POD set)” — no indica valor de `KIMUN_POD`; obligaría a inventar entorno.
5. “dated 2026-12-13” frente a metadatos `at: '2026-12-14T08:00:14Z'` — no aclara fecha canónica; obligaría a elegir.
6. “include (check/gitignore/hook only)” — no aclara si “include” se documenta como grupo vivo con subcomandos o solo esos tres; obligaría a inventar alcance.

## DRY-RUN

Lecturas: TaskDoc, `docs/v2/06-superficies-y-cli.md`, `main.cljc:26-49`, `./bin/kimun --help`, referencia de estilo `05-estado` y `tester-summary`. Cambios previstos: insertar nota fechada tras título/primer blockquote de `06`; actualizar archivo de tarea. Dependencias: binario/CLI construido, `KIMUN_POD` disponible, referencia de estilo localizable. Validaciones futuras: `bin/kimun include check`; `deskops graph missing --root .`; además, pruebas de verbos retirados con exit 6. No es agregado ni paquete: es tarea documental ejecutable; no hay hijos.

## FUTURO

El tester producirá los resultados de `include check`, `deskops graph missing` y las pruebas de exit 6. Un humano decidirá si la nota y la redacción de propósitos son aceptables.
