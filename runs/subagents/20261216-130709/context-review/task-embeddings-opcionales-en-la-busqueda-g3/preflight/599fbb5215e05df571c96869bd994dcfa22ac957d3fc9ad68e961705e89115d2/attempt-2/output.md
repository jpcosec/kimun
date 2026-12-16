**REFORMULACION**

- **Propósito:** Incorporar embeddings opcionales sobre anclas en kimun para mejorar el ranking de `search-terms`, hoy exclusivamente BM25.
- **Resultado:** Un adaptador externo de embeddings multilingües que, si está instalado y activo, rankea por similitud o en combinación con BM25 y marca cada hit con `:ranker "embedding"`; sin adaptador, el comportamiento BM25 y `:ranker "bm25"` quedan intactos.
- **Repo:** kimun, en `adapters/` y `components/ops/src/kimun/ops/sdk/corpus.cljc`, con caché regenerable de vectores por término/ancla, sin cambiar la forma de CLI/MCP/HTTP/Python.
- **Límites:** La obligatoriedad queda fuera; el adaptador debe ofrecerse y usarse apenas esté activo, pero su ausencia no puede romper nada.

**AMBIGUEDADES**

1. Cita: «rankea search-terms por similitud (o combinado con BM25)». Obliga a inventar si es ranking puro o híbrido y, en ese caso, la ponderación.
2. Cita: «cuando está instalado y activo». Obliga a inventar el mecanismo de detección/activación: variable, configuración, presencia del venv u otro.
3. Cita: «modelo multilingüe, proceso externo como el adaptador semántico» y «elegir y documentar el modelo». Obliga a inventar modelo, dimensiones, licencia, protocolo del proceso y criterios de elección.
4. Cita: «p.ej. adapters/embeddings con su venv». Obliga a inventar nombre y estructura definitivos del adaptador.
5. Cita: «caché de vectores por término/ancla regenerable». Obliga a inventar ubicación, formato, clave e invalidación de la caché.
6. Cita: «el set de tutor_apoe se puede medir con search --eval». Obliga a inventar métrica y umbral de aceptación. Además, Validation pide `bb test kimun.ops.search` pero Done When pide «tests de kimun.ops verdes», sin aclarar el alcance final.

**DRY-RUN**

Un ejecutor futuro leería `corpus.cljc`, el adaptador semántico existente, la implementación BM25 de `search-terms`, sus tests y el comando `search --eval`. Previsto: crear el adaptador opcional con su venv y protocolo externo, añadir selección de ranker y caché regenerable, y mantener intactas las superficies externas. Dependencias: modelo elegido, runtime del proceso externo y set `tutor_apoe`. Validaciones futuras, sin ejecutar ahora: `bb lint`, `bb test kimun.ops.search` —y, por Done When, tests de `kimun.ops`—, más prueba con adaptador activo (`:ranker "embedding"`) y sin él (`"bm25"`). No es un agregado: es una tarea ejecutable única.

**FUTURO**

Decide un humano, o produce otro nodo, la instalación/activación real del adaptador en cada entorno y la medición efectiva con `search --eval` sobre `tutor_apoe`; no son ambigüedades del encargo, sino operación y evidencia posteriores.
