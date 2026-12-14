# Acuerdo de cierre hacia producción — concilio

**Fecha:** 2026-10-13  
**Estado:** acuerdo de trabajo revisado con el dueño; G sigue en análisis. No sustituye los documentos de autoridad.  
**Participantes:** Codex (coordinación), Claude, AGY y Pi. Insumos: `postura-claude.md`, `postura-agy.md`, `postura-pi.md`, revisiones de producto/kernel y documentos autoritativos `docs/v2/`.

## Para qué sirve este acuerdo

Cerrar primero los contratos y decisiones que de verdad bloquean implementación, luego completar el backlog según sus dependencias y finalmente declarar producción contra un alcance medible. `docs/v2/12-ecosistema-y-pendientes.md §1` dice que no hay prioridades y que todo el backlog se hace; el orden de abajo es una **secuencia de ejecución propuesta**, no una priorización.

## Acuerdo entre revisores

1. **El entregable es un spec y roadmap completos para kimun.** No se dividirá el objetivo en releases parciales S/M y G. Los documentos actuales siguen siendo candidatos porque G requiere una revisión profunda del Tractatus y el roadmap aún debe abarcar el producto íntegro y sus criterios de producción.
2. **Separar M1 diseño de M1 código.** El spec 16 puede escribirse ahora, en paralelo con P1. La implementación de M1 espera P1 y K1, tal como dice `12 §1`.
3. **Fijar K8 antes de congelar el diseño de K2a.** La ruta cualificada es insumo natural del registro Merkle por ruta. El backlog solo pide “alinear con K2a”; **no** establece la arista formal K8→K2a. Se acuerda coordinar diseño y evitar congelar el formato con nombres por stem; la arista es una propuesta de secuencia.
4. **K3 no depende automáticamente de S1.** `12 §1` lista K3 y S1 sin arista. K3 requiere un contrato de perfil genérico (M1) según la propuesta técnica; solo dependería de S1 si ese perfil exige el CST del pod. Completar K6 antes de cambiar el parser predeterminado es una guarda de ingeniería recomendada, no una dependencia escrita hoy en el backlog.
5. **Rebuild es el camino de desarrollo actualmente permitido, no política GA ya aprobada.** La decisión 18 permite regenerar stores kimun no desplegados. La política para consumidores futuros (rebuild, upgrade o ambos) sigue pendiente; cambios de identidad/layout deben tener su comportamiento especificado antes de implementarse.
6. **La semántica de G no se da por cerrada.** El dueño aclaró que lo no sabido no está mapeado y que esto no es un evaluador True/False clásico de base de datos. También cuestionó que `~(R A B)` sea falso en todos los casos y remite al punto 1 del Tractatus: el mundo es la totalidad de los hechos, no de las cosas. No reducir falsedad o desconocimiento a flags de evaluación; revisar qué cuenta como hecho representado en Kimun. No usar spec15 como autoridad.
7. **La estructura es reparable.** El dueño señala que Kimun trata contenido y relaciones semánticas; la estructura se puede dar por hecha y reparar automáticamente. La identidad no debe fijarse por la posición estructural ni la huella/hash; el contrato debe especificar la reconciliación de anchors y referencias cuando la estructura cambia, y qué evidencia permite repararla sin confundir estado con identidad.
8. Cada cierre de implementación debe respetar `AGENTS.md` y `12 §1`: evidencia de validación en `runs/subagents/`, commit con trailer requerido, lint/tests/paridad/include/oracle según aplique. No se ejecutaron validaciones para este acuerdo.

## Secuencia propuesta y condiciones de salida

| Tramo | Trabajo | Condición para cerrarlo |
|---|---|---|
| **0. Contrato y objetivo completo** | Registrar la aclaración de D0: hash expresa el estado/cambio observado, no identidad. Alinear la matriz de IDs por capa con `14 §21`. Definir producción para kimun completo (S/M/G), sus entornos, concurrencia/escala, embeddings, soporte y retención. Revisar Tractatus y Matrix antes de cerrar D-G. | Principio D0 registrado y ciclo de vida de IDs especificado antes de K1; D-G queda registrado solo tras revisión y aprobación; alcance completo tiene criterios verificables. |
| **A. Dirección ejecutable** | Sin esperar esos gates: DOC1, T01, M1/spec16, P1, K6, K8, diseño K2a, S1, C1 y diseño/implementación separada de F25. Coordinar `kimun.surface.docs` entre P1/K2a/K3. | Contratos con formato, errores, compatibilidad y fixtures; M1 sin fijar IDs; K8/K2a alineados; P1 con anillo definido. |
| **B. Store e identidad** | K2a y K8; con D0, K1 y luego K2b; S2 tras K1. K4/K5 tras K2a, coordinando reachability/pins con K1/K2b. | Cache reconstruible, verificación del store y política clara de rebuild/upgrade; oracle actualizado solo en K1; casos de movimiento/duplicado/borrado resueltos. |
| **C. Modelos y documentos** | Implementar M1 después de P1+K1; K3 una vez definido perfil genérico; M2 tras M1. S1 puede avanzar en paralelo; solo cambiar default con K6 y evidencia de parser. | Include/ingest sin decisiones implícitas; clases, anchors y generaciones con fixtures; desk regenerable bajo contrato nuevo. |
| **D. Grafo G** | Solo después del contrato K1/D0, la revisión y decisión de G, M1 y T01: G1; luego K7, G2 y G3 (todos son parte del objetivo completo). | Consultas y resultados con contexto y justificación hasta fuente; licencias de inferencia; semántica de conflicto/verdad aprobada. No reutilizar spec15 como autoridad. |
| **E. Producción y piloto** | Threat model, seguridad de superficies, distribución reproducible, backup/restore/rollback, observabilidad y límites declarados; pilot en copia del desk/corpus acordado. | Bundle probado en entorno limpio en plataformas de PROD-0; runbooks ejercitados; gates del alcance escogido satisfechos; autorización humana de publicación conforme a `docs/v2/08-distribucion.md §6`. |

Los nombres de tramos no añaden dependencias al backlog. El orden respeta las aristas de `12 §1` y evita congelar formatos antes de sus contratos. No establece entregas parciales del producto.

## Decisiones y contratos que aún requieren cierre

- **D0:** principio aclarado por el dueño: hash no es identidad, expresa estado. La estructura es reparable y la identidad debe sobrevivir a cambios estructurales cuando el contenido/relaciones semánticas permitan reconciliarla. Falta definir evidencia, algoritmo, ambigüedades y referencias afectadas antes de K1; no deducir identidad solo de ruta o hash.
- **D-G:** no convertir el dominio en un evaluador clásico de base de datos ni asumir que `~p` equivale siempre a “p falso”. El dueño remite a TLP 1 y al mundo como totalidad de hechos. Falta definir cómo Kimun representa hechos/proposiciones falsos o desconocidos, cómo se distinguen de la ausencia de mapeo, y qué relación formal guardan con negación y evaluación.
- **Objetivo completo de producción:** plataformas, concurrencia/SLO, embeddings, soporte/retención y operación para S/M/G. No proponer dividir el producto en releases parciales. Los límites aún no especificados se vuelven preguntas concretas al redactar sus apartados.
- **Migración GA:** si stores futuros requieren rebuild o tendrán upgrade in-place. La decisión 18 permite regenerar los stores actuales; no resuelve compatibilidad de releases futuros.

Decisiones adicionales como dónde vive el perfil genérico y la frontera de proceso de G se deben resolver en los specs correspondientes antes de congelar esos contratos; no bloquean el trabajo independiente listado en `12 §1`.

## Decisiones de secuencia (no hechos del backlog)

- K8 como input de diseño de K2a; coordinar ambas; no declarar K8→K2a como dependencia oficial sin actualizar la autoridad.
- K6 antes del cambio de parser default; K3→M1 si el perfil genérico lo requiere. Ni K6→S1 ni K3→S1 están escritos como dependencias hoy.
- Mantener rebuild durante desarrollo mientras aplica decisión 18; definir migración GA antes del release.
- El primer borrador proponía dos cortes locales/G; el dueño corrigió que el spec y el roadmap deben abarcar kimun completo. Esa propuesta se descarta.

## Qué significa “cerrar”

El trabajo se puede declarar cerrado cuando: (1) las decisiones de alcance y semántica se registran en los docs de autoridad; (2) cada ítem del backlog requerido para ese alcance llega a Done con contratos y fixtures; (3) invariantes de `12 §1` pasan y quedan logs en `runs/subagents/`; (4) existe un commit por tarea con trailer de `AGENTS.md`; (5) el piloto y los runbooks cubren las plataformas/operación declaradas; y (6) el dueño autoriza el release. Antes de eso se reporta madurez por estado y evidencia, no “listo para producción”.

## Resultado de la revisión profunda del Tractatus

La lectura cubrió los siete grupos y se contrastó la transcripción alemana completa (526 proposiciones) con el EPUB español de Valdés Villanueva. El informe integrado está en `../g-profundo/pi-tractatus-completo.md`; control de calidad y contraste Matrix están en `revision-pi-tractatus.md` y `agy-g-tractatus-corregido.md`.

- TLP 2.06 distingue el darse/no darse de estados de cosas y llama positivos/negativos a los hechos; 2.222 y 4.25 tratan verdad/falsedad como concordancia de la proposición con la realidad. No colapsar `proposición falsa`, `~p`, `hecho negativo` y `ausencia de mapeo`.
- 4.023/4.25 fijan bivalencia para proposiciones con sentido; no obligan a que el mapa parcial de kimun enumere el mundo. La respuesta del dueño resuelve la ausencia: lo no sabido no se mapea; `:unmapped` sería un diagnóstico de cobertura, no un tercer valor de verdad.
- 4.0621: `p` y `~p` tienen sentidos opuestos y corresponden a la misma realidad; el signo de negación no nombra una entidad. 5.5151 considera expresar la proposición negativa mediante un hecho negativo y dice que la forma negativa se construye indirectamente desde la positiva. El Tractatus no decide el formato de almacenamiento de kimun.
- Sinn/admisibilidad precede a evaluación de verdad. Recomendación de los revisores: especificarlo como regla del contexto lógico G y su vocabulario; M puede proveer estructura/tipos, pero una máscara matricial `S_i` concreta es una elección de Matrix que no debe confundirse con el texto de Wittgenstein.

## Preguntas de dueño que permanecen

1. **Reparación de identidad:** cuando cambia la estructura, ¿qué evidencia semántica basta para que Kimun reconcilie automáticamente anchors y referencias? ¿Qué hace cuando hay cero o varias correspondencias plausibles? La respuesta ya descarta identidad igual a ruta o hash, pero todavía no fija criterios de reparación ni comportamiento ante ambigüedad.
2. **Hechos, falsedad y desconocimiento en G:** el dueño objeta que `~(R A B)` sea falso en todos los casos y dice que falso/desconocido podrían ser hechos `(R A B)` por derecho propio, citando TLP 1. La formulación exacta y su distinción respecto de “no mapeado” requieren una revisión más fina del texto y del modelo de Kimun. No presentar las antiguas alternativas (forma negada frente a campo de polaridad) como exhaustivas ni dar por aprobada una representación.
3. **Autoridad de derivaciones:** si una regla deriva contenido con premisas trazables, ¿queda establecido automáticamente en el contexto o requiere una decisión humana registrada? Mantener explícitos contexto, regla, versión y premisas; no inventar `proposed` como estado semántico.

Las decisiones de placement de `S_i`, derivación de falsedad, consultas y evaluación deben presentarse en el spec como contrato propuesto con evidencia y contraejemplos; no todo detalle de representación exige una decisión filosófica adicional del dueño.

## Diferencias que no se deben esconder

- AGY describió K2a como dependiente de K8; al cotejar `12 §1`, la fila K2a no tiene dependencia y K8 dice “alinear con K2a”. El acuerdo conserva coordinación como propuesta, no como arista formal.
- Algunas notas proponen dependencias técnicas M1→K3 o K6→S1(default). El backlog no las contiene; se mantienen condicionales hasta que DOC1/una decisión las incorpore.
- El primer borrador propuso dos cortes locales/G; el dueño corrigió que el spec y roadmap deben abarcar kimun completo. Esa propuesta se descarta.

## Evidencia consultada

`docs/v2/README.md`; `docs/v2/00-nucleo.md`; `docs/v2/05-estado.md`; `docs/v2/08-distribucion.md`; `docs/v2/12-ecosistema-y-pendientes.md §1`; `docs/v2/14-juego-del-lenguaje.md §§18–21`; `docs/v2/drafts/preguntas-abiertas.md`; `docs/v2/drafts/sesion-2026-10-08-09.md`; y los artefactos de revisión en este directorio. Este documento es un artefacto de investigación, no una modificación de los docs autoritativos.
