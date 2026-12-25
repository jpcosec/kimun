## REFORMULACION

- **Propósito:** que el paquete instalado de kimun responda su primer comando en menos de la mitad del tiempo actual, en un proyecto que ya se abrió antes. Hoy tarda unos 17 s: 8,5 s compilando kimun desde fuentes y 3,8 s releyendo documentos.
- **Resultado:** (a) `write-service-jar!` incluye las clases compiladas de kimun en el jar del servicio; (b) la caché de lectura se guarda en `.kimun/` si el proyecto la tiene, y si no, en el directorio de caché del usuario, en una carpeta por raíz de proyecto; (c) tests que verifican ambos comportamientos y la relectura de archivos cambiados; (d) cifras de arranque y tamaño del paquete en el commit.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), con `scripts/release.clj`, `components/source-reading/src/kimun/source_reading/cache.cljc` y `docs/v2/08-distribucion.md`.
- **Límites:** fuera quedan el checkout de desarrollo, el pod de tree-sitter, la doble evaluación de declaraciones y Datomic. No se crea `.kimun/` en proyectos que no la tienen.

## AMBIGUEDADES

1. Cita: "responde su primer comando en menos de la mitad del tiempo de hoy". No indica si la referencia son los 17 s totales o el arranque con caché, ni en qué máquina se mide. Obligaría a inventar la línea base y el criterio de aceptación.
2. Cita: "en un proyecto que ya se abrió antes". No define qué cuenta como "abrir" ni qué estado deja la apertura.
3. Cita: "si el proyecto ya tiene .kimun/". No dice si un `.kimun/` vacío o parcial cuenta como existente.
4. Cita: "compila todo namespace de los src de projects/service". No dice si incluye namespaces de componentes dependientes ni cómo se tratan los que dependen de código opcional.
5. Cita: "más nuevas que sus fuentes". No define la regla de obsolescencia (mtime, hash o recompilación siempre).
6. Cita: "en una carpeta por raíz de proyecto". No define cómo se nombra la carpeta ni cómo se deriva de la raíz.
7. Cita: "Medir antes y después con el paquete de bb release". No dice qué versión de referencia usar para el "antes" ni si el paquete de bb debe estar en uso para la medición.
8. Cita: "docs/v2/08". No especifica qué debe cambiar en el documento.

## DRY-RUN

Ejecutor futuro, hipotético, sin ejecutar nada:

- **Lecturas:** `scripts/release.clj` (`write-service-jar!`), `cache.cljc`, sus tests, `docs/v2/08-distribucion.md`, y la configuración de `no-disk-write?` y `KIMUN_NO_READING_CACHE`.
- **Cambios previstos:** añadir compilación de namespaces del servicio al jar; resolver la ruta de caché (`.kimun/` si existe, si no `XDG_CACHE_HOME` o `~/.cache/kimun/<raíz>`); actualizar docs.
- **Dependencias:** el paso de compilación depende de que todos los namespaces compilen; la caché depende de la detección de `.kimun/`.
- **Validaciones futuras:** test de clases en el jar; test de reutilización de caché sin crear `.kimun/`; test de relectura de archivo cambiado; `scripts/test_jvm.sh`, `bb test`, `bb lint`, `clojure -M:poly check`; medición con mediana de tres sobre primer arranque y arranque con caché, más tamaño del paquete.

## FUTURO

- Un humano debe fijar la línea base y el umbral de aceptación (ver ambigüedades 1 y 7).
- Un humano debe decidir la regla de detección de `.kimun/` y la de obsolescencia (ambigüedades 3 y 5).
- El nodo de implementación produce el código, los tests y las cifras en el commit.
