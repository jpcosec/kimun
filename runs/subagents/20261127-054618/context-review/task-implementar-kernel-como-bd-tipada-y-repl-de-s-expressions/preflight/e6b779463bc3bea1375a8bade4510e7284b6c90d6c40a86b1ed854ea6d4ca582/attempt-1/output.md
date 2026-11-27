## REFORMULACION

Encargo ejecutable (no agregado) en el repo `kimun`: implementar el kernel como base de datos tipada y REPL de S-expressions. Propósito: que el conocimiento del núcleo sea consultable y transaccionable, y que declaraciones externas compartan helpers `def`/`defn`. Resultado: añadir `kimun.kernel.{types,db,repl}` puros en anillo 0, `kimun.engine.session` en anillo 2 con sci, y extender `kimun.surface.declare` con exportación de helpers y formas `def-type`, `type-of`, `def-plugin`, `def-command`. Límites: solo los archivos y pruebas listados; lint limpio en anillos 0..2, sin `#?` ni átomos globales en kernel. Cierre observable: un S-expr en sesión define relaciones, tipos y comandos, consulta proposiciones —incluida `{:proposition id}`— y los archivos de declaración comparten `defn`.

## AMBIGUEDADES

1. «exportar def/defn compartibles» y «hacia contextos que hacen :require»: no se especifica el mecanismo (vars, macros, registro); obligaría a inventar la API de exportación.
2. «capturar definiciones de tipos/plugins/comandos en datos/metadatos»: no se elige entre datos o metadatos ni su forma; obligaría a inventar el contrato.
3. «eval-form puro sobre S-expressions» frente a «REPL vivo con sci»: no se delimita qué evalúa cada capa ni cómo se conserva pureza; obligaría a inventar la frontera.
4. «consulta por {:proposition id}»: no se define retorno ni error si no existe; obligaría a inventar semántica.
5. «jerarquia por puntos»: no se aclara si “puntos” son separadores, niveles o paths; obligaría a inventar el modelo jerárquico.
6. «sharing de helpers defn entre archivos»: no se fija orden, resolución ni alcance del registro compartido; obligaría a inventar el cargador.

## DRY-RUN

Lecturas: TaskDoc, `docs/v2/drafts/arquitectura-anillos-plugins.md` y los archivos existentes listados. Cambios previstos: crear `kernel/types` (tipos, jerarquía, esquemas), `kernel/db` (`empty-db`, `transact`, consultas), `kernel/repl` (`eval-form`), `engine/session` (open/eval! con sci), extender `surface/declare`, y añadir pruebas dirigidas. Dependencias: sci, convenciones de anillos y API previa de `declare`. Validaciones futuras: `bb lint` en anillos 0..2 y tests con `KIMUN_POD`. Sin ejecución.

## FUTURO

Otro nodo ejecutará los tests/lint; un humano decidirá las ambigüedades anteriores antes de implementar; el cierre dependerá de evidencias de sesión y compartición entre archivos.
