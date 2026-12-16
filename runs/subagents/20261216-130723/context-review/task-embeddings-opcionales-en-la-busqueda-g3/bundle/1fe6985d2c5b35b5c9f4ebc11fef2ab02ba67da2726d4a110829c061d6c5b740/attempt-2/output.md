REFORMULACION

Propósito: incorporar embeddings opcionales sobre anclas dentro de kimun para rankear `search-terms` más allá de BM25.
Resultado: con el adaptador activo, los hits llevan `:ranker "embedding"`; sin él, todo sigue en BM25 con `:ranker "bm25"` y sin cambios.
Repo: kimun, en `adapters/` y `components/ops/src/kimun/ops/sdk/corpus.cljc`, sin cambio de forma en CLI/MCP/HTTP/Python.
Límites: la opcionalidad es obligatoria; queda fuera imponer los embeddings.

AMBIGUEDADES

1. "modelo multilingüe" — no nombra modelo, versión ni dimensiones; obligaría a inventar la elección.
2. "rankea search-terms por similitud (o combinado con BM25)" — la disyuntiva no fija fórmula ni ponderación; obligaría a inventarla.
3. "cuando está instalado y activo" — no define señal de detección ni activación; obligaría a inventar el mecanismo.
4. "proceso externo como el adaptador semántico" — no fija protocolo, arranque, timeouts ni manejo de errores; obligaría a inventar el contrato.
5. "caché de vectores por término/ancla regenerable" — no fija ubicación, clave ni invalidación; obligaría a inventar el diseño.
6. "el set de tutor_apoe se puede medir con search --eval" — no fija métrica ni umbral; obligaría a inventar el criterio de calidad.
7. "_Outline the expected implementation route or affected surface._" — la ruta de implementación está vacía; obligaría a inventar la secuencia exacta.

DRY-RUN

Lecturas hipotéticas: el TaskDoc, `corpus.cljc`, el adaptador semántico existente como patrón, los tests de `kimun.ops.search` y la definición de `search --eval`.
Cambios previstos: crear el adaptador opcional en `adapters/` con su venv, elegir el ranker en `corpus.cljc`, agregar la caché regenerable y documentar el modelo elegido.
Dependencias: disponibilidad y arranque del proceso externo del modelo, y compatibilidad del SDK `.cljc` entre entornos.
Validaciones futuras, sin ejecutar: `bb lint`, `bb test kimun.ops.search`, y contraste con y sin adaptador activo verificando `:ranker` y el eval de `tutor_apoe`.

FUTURO

El ejecutor futuro implementa el adaptador y elige y documenta el modelo. Un humano u operador decide instalarlo y activarlo en cada entorno, y acepta la métrica del eval antes del cierre.
