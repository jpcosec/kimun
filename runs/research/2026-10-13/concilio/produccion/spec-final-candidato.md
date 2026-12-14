# kimun — especificación consolidada para implementación (candidata)

> **Antecedente superado en parte (2026-11-14):** identidad por lugar/ruta,
> secuencia S–M/G y cobertura de unidad, relaciones, embeddings y heartbeat
> contradicen o no cubren la dirección posterior del dueño. Ver
> `runs/research/2026-11-14/concilio/auditoria-spec.md`. No usar como contrato
> de implementación sin revisar esos puntos.

**Estado:** consolidación de contratos vigentes; no aprobada como spec final. **No implementar los apartados marcados `OWNER GATE`** hasta que el dueño registre la decisión en `docs/v2/05-estado.md` y actualice la autoridad de `docs/v2/README.md`.

**Alcance de esta versión:** kimun completo: ambiente y anclaje S, estructura/modelos M y grafo contextual G, incluidas sus superficies, distribución y operación de producción. No se divide el producto en releases parciales S/M y G. Este documento no dice que el repositorio actual ya implemente lo aquí descrito ni que se hayan ejecutado pruebas. Los estados se marcan como:

- **FIJADO:** lo respalda el documento de mayor autoridad; puede convertirse en requisito.
- **IMPLEMENTADO:** hay ruta de código documentada/revisada; no implica validación reciente.
- **PENDIENTE:** hay una dirección acordada pero falta diseño/implementación/evidencia.
- **OWNER GATE:** hay opciones incompatibles reservadas al dueño.
- **PROPUESTA:** recomendación para completar un vacío; no es contrato hasta aprobación.

## 1. Producto, alcance y exclusiones

### 1.1 Propósito — FIJADO

Kimun organiza conocimiento sobre lenguaje estructurado proveniente de fuentes (texto, código y otros artefactos). El conocimiento se representa como símbolos y proposiciones `(R A B)` dentro de contextos; el sistema conserva trazabilidad entre el soporte de una fuente y lo formalizado. Igualar cadenas no establece identidad semántica ni equivalencia entre contextos. (`docs/v2/00-nucleo.md §1–4`; `14 §1–8, §18–20`).

### 1.2 Alcance de producción completo — PENDIENTE DE ESPECIFICAR

El objetivo cubre el producto completo, incluida G. Los documentos aún no fijan entorno de despliegue, usuarios, límites de tamaño, SLO, recuperación, sistema operativo mínimo ni criterio operacional de producción. El spec debe precisar y trazar esos requisitos para la forma completa del producto; no reducirlos a una etapa local ni diferir G como producto aparte.

Antes de afirmar que el diseño de producción está cerrado, se deben especificar: a) entornos y plataformas soportados; b) usuarios, concurrencia y aislamiento; c) escala y SLO; d) instalación, actualización, backup/restore y recuperación; e) operación, soporte y retención. G forma parte obligatoria del alcance completo; G3/embeddings figura en el backlog completo y no se elimina por una decisión de releases.

### 1.3 Fuera de alcance ya fijado

- Migrar consumidores de sldb v1 ahora: v1 queda congelado y sus consumidores siguen en v1 (`05` decisión 18; `12 §4`).
- Sync/fetch/push de stores entre hosts: fuera de alcance hasta cerrar hitos 0–8 (`02 §9`).
- Preservar bugs de v1 o exigir round-trip extract→render idéntico para todo documento: se preservan features, no bugs; anclaje y generación son modelos distintos (`sesion §8`; `14 §18.7`).
- Tratar `spec15` archivado como especificación de G vigente: requiere reemplazo tras lectura de fuentes (`drafts/capa-g-dudas.md`, `12 §1`).

## 2. Modelo de autoridad y capas — FIJADO

| Capa | Autoridad | Persistencia | Requisito |
|---|---|---|---|
| Ambiente / fuente S | archivo fuente y su historia Git | fuera del store; kimun guarda anchor, locator y huella | Detectar cambio/desaparición y declararlo; no guardar una copia del ambiente como respaldo. |
| Estructura M | parse/proyección determinista verificable | caché recomputable; raíz/hash de la proyección trackeada en registro estable | Borrar caché no pierde conocimiento propio; reconstrucción debe verificar contra raíz registrada. |
| Grafo G | hechos, contextos, clases/modelos y decisiones que viven solo en el grafo | objetivo: paquete lógico `kimun.graph.*` encima de la base, separado mediante P1; índices de consulta derivados. Hoy la separación no está implementada | Todo hecho/contexto conserva contexto y justificación recorrible; no hay cruces por coincidencia de string. |

Reglas transversales: los objetos existentes son inmutables; cambios propios se registran como revisiones/transacciones; la unidad de anclaje es hoja + rango de grafemas NFC (decisión 32); índices/embeddings/cachés son derivados y borrables; el estado de anclaje se calcula y no se persiste como autoridad. (`00 §2–6`, `14 §2–3, §7, §19–20`, `02 §5–6`).

## 3. Identidad y estado del contenido — PRINCIPIO D0 ACLARADO; CICLO DE VIDA PENDIENTE

### 3.1 Contrato actual que aún rige el código

El código actual define `id = H(canonical-bytes({:class c :kind k :content content}))`; clase y kind se hashean, address se deriva, provenance/evidencia quedan fuera del hash (`02 §2.1`, `kimun.kernel.canon`, `bb oracle`). Este es el contrato implementado que K1 debe reemplazar, no el principio objetivo. **CAS** significa almacenamiento direccionado por contenido: el hash del contenido se usa como nombre/dirección del objeto. La aclaración del dueño es que, en kimun, el hash expresa el estado del contenido y no la identidad del nodo; ocurrencias distintas pueden compartir huella.

### 3.2 Dirección pendiente

El dueño aclara que hash no es identidad: expresa estado/cambio. También corrige que la estructura no es la identidad a preservar: Kimun trata contenido y relaciones semánticas, y la estructura asumida debe poder repararse automáticamente. Por tanto, identidad no se deduce de ruta/posición ni solo de hash. K1 debe especificar cómo se reconcilian anchors y referencias después de cambios estructurales, usando evidencia de contenido y relaciones semánticas; resolver duplicación y ambigüedad es parte del contrato. Esto sigue pendiente de formalización:

- no implementar el nuevo esquema de IDs ni cambiar contratos del oráculo;
- no confundir el hash/huella de estado con IDs de nodos, aristas, ocurrencias o revisiones;
- tratar `02` como contrato del código existente y migrarlo expresamente dentro de K1.

### 3.3 Entregable obligatorio de D0 antes de K1

Una tabla de identidad para nodos S/M/G, posiciones y árboles, aristas, revisiones y contenido; reglas para creación, duplicación, movimiento, edición, borrado y recreación; referencia/nombre estable; propagación de sucesión y estado de soporte; formato del ID; estrategia separada para guardar/deduplicar huellas de estado; impacto en canónico/oráculo; y fixtures que cubren dos fuentes con el mismo hecho y dos ocurrencias idénticas.

## 4. Grafo G: sentido, verdad y procedencia — OWNER GATE D-G

### 4.1 Lo fijado

Un hecho pertenece a un contexto `W_i`; los términos/relaciones tienen jerarquía; los cruces de contexto requieren correspondencias justificadas; G debe poder justificar consultas hasta anclas de fuente; conflicto no se resuelve en silencio. (`00 §1–4`, `14 §3–8`).

### 4.2 Lo que no es contrato final

`14 §5–7` incluye `:status`, `proposed`, `TRUE/FALSE/UNKNOWN` y políticas de promoción, pero decisiones 24/31 están en revisión. `drafts/capa-g-dudas.md` rechaza “propuesto” y distingue sentido (`sinnvoll/sinnlos/unsinnig`) y soporte (`anclado/derivado`). El dueño aclara que lo no sabido no está mapeado y que G no es un evaluador True/False clásico de base de datos. Cuestiona además que `~(R A B)` sea falso en todos los casos y remite a TLP 1: el mundo es la totalidad de los hechos, no de las cosas. Por ello este spec no puede derivar todavía un esquema de polaridad/valor ni identificar “hecho falso”, “proposición falsa”, negación y desconocimiento. TLP 1 fija una tesis ontológica, pero su consecuencia para la representación parcial de Kimun debe argumentarse, no darse por obvia. Tampoco debe reintroducirse UNKNOWN como tercer valor: ausencia de mapeo sigue siendo ausencia de mapeo, pero eso no resuelve qué contenido semántico puede representarse como hecho.

### 4.3 Diseño que debe acompañar G1

La lectura del Tractatus completo se documentó en `runs/research/2026-10-13/concilio/g-profundo/pi-tractatus-completo.md`, contrastando el EPUB español de `/home/jp/Downloads/0ld/Wittgenstein, Ludwig. - Tractatus Logico-Philosophicus [1922] [2007].epub` con la transcripción alemana de 526 proposiciones `wittgenstein/Matrix/Old/tractatus/truth_machine/tractatus_tree_de.json`; control de calidad en `g-profundo/revision-pi-tractatus.md`. G1 debe convertir esa lectura en un contrato, sin heredar `UNKNOWN` ni confundir negación, hecho negativo y ausencia. Faltan diseñar: documento `source` EDN que define contexto/vocabulario `L_i`; tupla canónica de hecho/proposición/contexto/valor; separación entre `:evidence` anclada y `:derivation` con reglas, premisas, motor y versión; salida de consulta que distinga `:true`, `:false`, `:unmapped`, `:unsinnig` y `:conflict` sin elevar diagnóstico de cobertura a verdad; licencias K7; protocolo `propositions` entre adaptadores, M y G; frontera P1; y consulta/justificación hasta span. La matriz `S_i` es derivada según `14 §8`, no fuente de autoridad. Resolver T01; G2 y G3 dependen de G1; el motor G definitivo sigue pendiente de decisión 30. La fuerza de una falsedad derivada y la identidad de `p:False` frente a `~p:True` permanecen sujetas a las preguntas del dueño.

## 5. Store estable, árboles y revisiones

### 5.1 Contrato base vigente — FIJADO / IMPLEMENTADO

Kernel `.cljc` puro con puertos de host; Babashka es host final del CLI (`03 §1`, `05` decisiones 14/19). El formato 4 del filesystem registra documentos con archivo mediante anchor, clase, raíz Merkle y hash del payload; documentos/árboles derivados usan `<store>/cache/`; `open` lee heads sin replay; verificación completa replaya. TransactionPlan es entrada transaccional del kernel (`02 §5`); `heads.edn` es commit point con lock de escritura (`10 §6–7`).

### 5.2 Contrato objetivo del store estable — PENDIENTE K2a/K2b

El Merkle estable debe organizar lo trackeado por ruta, contener fingerprint de fuente, clase y hash de proyección rastreada, y permitir reconciliar solo la rama modificada. El plan de build sale del CAS (caché o eliminación). Se deben retirar el índice mmap por IDs internos y las tres relaciones redundantes por documento cuando K1/K2a permitan un registro mínimo. (`14 §19–20`, `12 §1`).

**Falta especificar antes de codear K2a:** esquema exacto de ruta/entrada/hoja/rama/root, formato canónico y hash del registro, ordenamiento/case/symlinks/ignorados, rename/move, fuente faltante, archivos no leíbles, documentos genéricos, relación con índices por revisión, log/heads/atomicidad, referencias G que sobreviven a cambios, caché inválida, recuperación ante crash, GC/reachability y procedimiento reproducible de rebuild. K2a puede prototiparse/documentarse sin mutar IDs; el layout en disco debe coordinar con K1/K2b.

### 5.3 Formatos y migración

El store en código soporta formatos 1–4; formato 4 se obtiene desde fuentes mediante `include build --rebuild`, y `stores upgrade` no convierte 3→4 en sitio (`10 §11`). No hay contrato de formato futuro ni promesa de compatibilidad GA. **No afirmar upgrade o rebuild como decisión final** sin decidir:

- versión/nombre del nuevo formato y matriz de lectura/escritura;
- qué conserva upgrade (historia, IDs, timestamps, decisiones, actor) frente a rebuild;
- backup, validación, rollback, disk space y comportamiento si falla a mitad;
- si se garantiza regeneración exacta por versión de parser/modelo;
- tabla de compatibilidad y ventana de soporte.

La decisión 18 permite regenerar stores de kimun no desplegados; es una opción operativa hoy, no la especificación de migración GA.

### 5.4 Identificadores de documentos — PENDIENTE K8

Ruta cualificada relativa es el candidato para identidad de documento; stem puede ser alias solo si único. `13` hoy nombra por stem y rechaza homónimos. Definir normalización, rutas relativas, mayúsculas/case por plataforma, percent/Unicode, rename alias, referencias `Model:doc`, direcciones `st.*`, enlaces federados, export e IDs de adapters antes de cambiar CLI/include.

### 5.5 Clases genéricas — PENDIENTE K3

Cada documento será instancia de clase: `generic/<ext>` para estructura de perfil, o clase gobernada por modelo. El perfil de granularidad es por store; la regla de qué estructura/contenido/azúcar indexar por documento. **Falta decidir el dueño/formato del perfil** (`store.edn` o `kimun.include.edn`), herencia y cambios de perfil, extensión multipart/archivos sin extensión, incorporación de fuentes no textuales y enlace con cache contract digest.

## 6. Parser y contratos de caché

### 6.1 Perfil Markdown — FIJADO

SLDB-MD es perfil cerrado, con CST lossless, AST neutro, render canónico; fuera de perfil se conserva opaco. Tree-sitter como pod reemplaza segmentación de bloques por fases, no convierte el perfil en CommonMark completo. Hoy `KIMUN_PARSER=treesitter` es opt-in; paridad anotada 1099/1099 corpus+desk, con ~3% divergencias en Markdown libre. (`04 §1–11.2`, `12 §1` S1).

### 6.2 Contrato necesario — PENDIENTE K6/S1/S2

El cache key no puede depender solo de versión global fija. Especificar digest reproducible que cubra al menos versión/gramática del parser, perfil, normalización, selector/modelo y clase, más reglas ante parser que falta y diagnóstico distinto para cambio de fuente, cambio de contrato, parser no disponible y discrepancia de rebuild. Probar que caché borrada/expirada se reconstruye sin cambiar estado estable.

S1 cierra divergencias antes de cambiar default. S2 añade anclas por rangos bytes/nodos CST solo tras D0. No se fija todavía unidad interna si bytes, code points y grafemas no están armonizados; la promesa vigente de anclaje es grafemas NFC.

## 7. Modelos y documentos — PENDIENTE M1 / spec 16

`07` implementa/documenta el modelo como descriptor EDN opaco con template v1, extract/render/validate y contrato de lectura. `14 §18` gobierna el objetivo y revisa `07`:

1. todo documento tiene clase genérica o gobernada;
2. modelo de anclaje selecciona lo que se ingesta como conocimiento; modelo de generación produce una o más expresiones;
3. templates son azúcar/caso particular, no contrato de round-trip universal;
4. clases son inmutables y herencia expresa especializaciones;
5. source: archivo autoridad; generado: datos de instancia durables + generación autoridad.

Spec 16 debe definir descriptor/AST del selector, sustrato de parse, definición/inmutabilidad de clase, herencia y conflictos, payload de instancia, selector vacío/desconocido, modelo múltiple de generación, procedencia, reconocimiento/clasificación/reclasificación, API de extract/render/validate, errores, versión de esquema, migración del descriptor y correspondencia con templates v1. Debe resolver si `models define NAME` crea clase nueva o sucede al descriptor (la sucesión actual y decisión 2 chocan con §18.3). Debe declarar qué tests de paridad v1 conservan semántica y cuáles se retiran como bugs.

M1 es un trabajo de especificación independiente; su implementación depende de P1/K1 según `12`. M2 repuebla desk solo después del contrato y de decidir si sus Markdown son source (nota vigente de `14 §18.9` dice source salvo instancia durable independiente).

## 8. API CLI, HTTP, adaptadores e include

### 8.1 Compatibilidad existente — IMPLEMENTADO

La CLI expone envelope y códigos documentados por `06`; `serve` delega a comandos; adapters protocol 1 produce JSON de `symbols|cli`; include v1 declara modelos y globs de documentos. Son contratos existentes. No todos tienen versión explícita, y `06` contiene al menos un error documental sobre replay de `stores check`.

### 8.2 Cambios necesarios — PENDIENTE

- `include` v2: reglas para clase genérica, perfil por store, anclaje/generación, rutas K8, fuerza/exclude, includes anidados, detección determinista, migración/lectura v1.
- CLI: nombre cualificado con alias no ambiguo; comandos de clasificar/reclasificar; forma de `:data` incluye clase; semantics de `--force`, `strict-roundtrip`, `--backfill`; diferencias de error y código de salida.
- HTTP: versionado del schema/envelope antes de cambiar `:data`; auth, bind por defecto, CORS, límites de request, timeouts, concurrencia, exposición de rutas sensibles y modelo de permisos.
- adapters: compatibilidad v1, negociación de protocolo, entorno/runtime, directorio permitido y garantías de no escritura; decidir si outputs son sources o documentos generados con dato durable.
- Python client/wheels y UI no son requisitos existentes de la capa base; `06 §6` y `08 §7` los listan pendientes. Definirlos solo si entran en alcance de producción aprobado.

## 9. Consistencia y atomicidad

### 9.1 Kernel/store — FIJADO

Un `TransactionPlan` se valida y aplica entero o se rechaza entero; efectos externos no mutan el grafo directamente (`02` invariantes 11,15). El backend FS hace commit log+heads bajo lock; no garantiza `fsync` ante pérdida de energía (`10 §7`).

### 9.2 Escrituras source↔store — GAP P25

La CLI actual tiene rutas donde primero confirma en store y luego escribe el archivo (`surface/fields` y `cli/commands/docs`). Antes de producción debe decidirse e implementar la recuperación frente a fallo I/O y edición concurrente: before-image, staging, rename, compensación/retry/journal y verificación de precondiciones. Store transaction atómica no implica transacción atómica con filesystem externo. El backlog menciona C1/F25, pero no da el protocolo. Aceptación exige pruebas de inyección de fallos y carrera, definidas después del diseño; no se afirma que hayan corrido.

## 10. Seguridad, privacidad y operación — DISEÑO AUSENTE

Los documentos no contienen threat model ni requisitos de operación de producción. Antes de GA especificar y verificar:

- permisos de archivos/store, symlinks/path traversal y datos de salida;
- token de `serve`, almacenamiento/rotación, bind/CORS y autorización por comando/contexto;
- ejecución de adaptadores externos: allowlist, timeout, tamaño de stdout/stderr, cwd/env, dependencia Python y aislamiento;
- parser/pod nativo: pin reproducible, hashes, provenance de binarios, SBOM/licencias y actualización;
- secretos/PII en anchors, logs, errores, muestras y copias; política de redacción/retención;
- backup/restore y corrupción, crash, lock stale, espacio de disco, fsync requerido o declarado no requerido;
- diagnósticos/logging legible, exit codes estables, métricas sin telemetría no consentida;
- procedimiento de upgrade/rollback, soporte de plataformas, CVE/dependencias y release signing.

Estos elementos son gaps de diseño; no se infiere que ya estén resueltos por CI, empaquetado o `serve --token`.

## 11. Reglas de implementación y evidencia — FIJADO

Aplicar anillos y contratos de `03`; funciones puras del kernel con puertos, efectos en host; promesa normativa ligada a tests falsables; fixture dorado + propiedades + negativos por hito; `bb lint`, `bb test`, `bb oracle`; evidencia de cierre en `runs/subagents/<run>/validation.log` y commit por tarea conforme `AGENTS.md`. No basta con pasar la suite: actualizar `docs/v2/tests/promises.md`, paridad v1, documentación de superficies y evidencia del estado real.

En este momento la cifra de `05 §2` es una corrida fechada de 2026-10-09; la revisión previa no encontró su log local correspondiente. Debe tratarse como evidencia histórica sin verificar en esta sesión, no como estado de CI actual.

## 12. Bloqueos que impiden declarar este documento “spec final”

1. **Ciclo de vida K1/D0**: reconciliación reparable de identidad semántica ante cambio estructural; hash=estado ya fue aclarado, pero la evidencia y resolución de ambigüedades siguen abiertas.
2. **D-G**: representar hechos/proposiciones falsos o desconocidos, su relación formal con negación, sentido, soporte y ausencia de mapeo; no modelar G como evaluador clásico ni suponer que `~p` equivale siempre a `p=false`.
3. **Operación completa**: entornos/plataformas, usuarios/concurrencia, escala/SLO, recuperación/retención y soporte; no decidir entre producto parcial/completo (el alcance es kimun S/M/G).
4. **Spec 16**: modelos/clases/instancias y generación.
5. **Store next format**: schema, index, cache, migration/rollback.
6. **Include v2/K8/K3**: ruta, aliases, perfiles, clases genéricas.
7. **Parser contract/K6 y S1/S2**.
8. **Transacción entre filesystem y store**.
9. **Protocolo de graph/evaluator y gates T01/K7**.
10. **Threat model y production operations**.

Un spec pasa de candidato a final cuando esas decisiones se registren, este texto se reconcilie con documentos dueños, y cada API/esquema/error/estado tenga contrato verificable y un plan de migración/rollback.

## Fuentes de autoridad y estado

`docs/v2/README.md` (autoridad); `00-nucleo.md`; `01-orden-filosofico.md`; `02-sustrato-computacional.md`; `03-estandares-de-codigo.md`; `04-superficie-markdown.md`; `05-estado.md`; `06-superficies-y-cli.md`; `07-modelos-como-nodos.md`; `08-distribucion.md`; `10-escala.md`; `11-adaptadores.md`; `12-ecosistema-y-pendientes.md`; `13-include.md`; `14-juego-del-lenguaje.md`; `drafts/preguntas-abiertas.md`; `drafts/capa-g-dudas.md`; `drafts/sesion-2026-10-08-09.md`; `runs/research/2026-10-13/concilio/v2-review/`.
