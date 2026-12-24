**REFORMULACION**
- **Propósito:** dejar el repo kimun como un Polylith ordenado, protegido por `poly`. Los componentes se nombran por lo que son; si una interface crece, se parte el componente, no la interface.
- **Resultado:** `pkg` queda solo con leer, resolver y verificar paquetes (manifest, resolver, governance). `contracts` pasa a `package-contract`; `scaffold` y `create` a `package-scaffold`; `bridge` y `what_if` a `ontology-bridge`; `capabilities` va al componente `capabilities` existente. Las interfaces usan `kimun.<brick>.interface` o `kimun.<brick>.interface.<sub>`, sin alias. Tests y referencias se mueven o actualizan. Hecho cuando ningún componente que salga de `pkg` tenga más de dos interfaces.
- **Repo:** `/home/jp/proyectos/kimun`, rama `refactor/partir-pkg` sobre `main`.
- **Límites:** no cambiar comportamiento. No tocar `runs`, `desk`, `docs/v2/drafts` ni `bitacora.md`. Validar con `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh` y `bb test`.

**AMBIGUEDADES**
1. "Los anillos 1 a 4 de los paquetes de datos se quedan": no define qué son los anillos ni qué paquetes son "de datos". Obligaría a inventar qué módulos quedan fuera del corte.
2. "las plantillas de texto de scaffold nombran interfaces: se actualizan también": no dice qué plantillas existen. Obligaría a inventar la lista de archivos afectados.
3. "Si un corte forma un ciclo, se mueve la función que lo causa al brick dueño del tema y se anota": no dice cómo identificar al brick dueño, dónde anotar ni qué hacer si no hay dueño claro. Mover funciones también puede chocar con "Fuera: cambiar comportamiento".
4. "bridge y what_if a ontology-bridge" / "a package-contract" / "a package-scaffold": no indica si estos componentes existen o hay que crearlos.
5. "docs ... vigentes": "vigentes" solo se acota por exclusiones. Obligaría a decidir qué documentos lo son.
6. "Ningún componente que salga de pkg tiene más de dos interfaces": no aclara si cada `interface.<sub>` cuenta como interface propia.
7. `pills: []`, `atoms: []`, `history: []`: el encargo pide incluir rituales del Board y átomos o pills ligados, pero el input no trae contenido de ninguno. Obligaría a inventar contexto.

**DRY-RUN** (hipotético, sin ejecutar nada)
- **Lecturas:** `components/pkg`, `components/capabilities`, sus tests, y búsqueda de referencias a los namespaces de interfaces en código, scripts, projects y docs no excluidos.
- **Cambios previstos:** crear la rama; mover namespaces y archivos según el mapa de la REFORMULACION; mover tests con su código; actualizar plantillas de scaffold y referencias.
- **Dependencias:** el orden de los cortes depende de los ciclos detectados. `poly` debe reflejar los nuevos bricks antes de validar.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y conteo de interfaces por componente saliente (≤ 2).

**FUTURO**
- Un ejecutor crea la rama y realiza los cortes y validaciones.
- Un humano decide si los bricks destino deben crearse y resuelve las ambigüedades 1, 2, 3 y 5 antes de ejecutar.
- Un humano decide si el contenido de rituales, pills y átomos debe aportarse en otra entrega.
