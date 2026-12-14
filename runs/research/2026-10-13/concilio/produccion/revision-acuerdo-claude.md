# Revisión de `acuerdo-cierre.md` (Claude) — correcciones

Fecha: 2026-10-13. Contrastado con `docs/v2/12-ecosistema-y-pendientes.md §1` (líneas 11, 21–42,
46–47, estado 2026-10-13), `postura-claude.md` y `reconciliacion-claude.md`. No edito el acuerdo.

## A. Errores factuales frente a `12 §1`

1. **Tramo D, G3.** El acuerdo dice "luego K7/G2 y G3 si el alcance lo incluye" (solo tras G1).
   `12 §1` línea 35: G3 depende de `G1, K2a`. Añadir K2a como dependencia de G3.
2. **Punto 6 del acuerdo.** "La capa G requiere D0 y D-G" es incompleto: `12 §1` línea 33 dice
   G1 ← `D0, D-G, M1, T01`. El tramo D sí lo cita bien; alinear el punto 6 con el tramo D.
3. **Tramo A omite K3.** `12 §1` línea 46 lista K3 entre lo que va "en paralelo hoy, sin esperar
   al dueño" y la fila 25 no le da dependencias. El acuerdo lo mueve al tramo C ("una vez
   definido perfil genérico"). Es coherente con el consenso de las posturas, pero es una
   **desviación del literal** y debe decirse así en "Decisiones de secuencia", no silenciarse en
   la tabla.
4. **Tramo A parte K2a en "diseño" (A) e implementación (B).** `12 §1` línea 46 pone K2a entero
   "en paralelo hoy". La partición es la propuesta "no congelar formato antes de K8/D0"; debe
   quedar etiquetada como propuesta de secuencia, igual que el punto 3 del acuerdo hace con K8.

## B. Inconsistencias internas

5. **Perfil genérico.** El párrafo "Decisiones adicionales como dónde vive el perfil genérico …
   no bloquean el trabajo independiente listado en `12 §1`" contradice el punto 4 y el tramo C,
   donde K3 (que está en la lista de `12 §1`) espera a ese perfil. O el perfil bloquea K3, o K3
   sigue en paralelo; el acuerdo debe elegir una redacción.
6. **Tramo 0** dice "D0 desbloquea K1/K2b/S2/G1". Es la frase de `12 §1` línea 47; literalmente
   K2b ← `K1, K2a` y S2 ← `K1` (líneas 24, 32): D0 los desbloquea **a través de K1**. Precisar
   para que nadie lea K2b o S2 como dependientes directos de D0.

## C. Afirmaciones que sobrepasan o quedan por debajo del consenso

7. **K3 → M1.** "Decisiones de secuencia" dice "K3→M1 si el perfil genérico lo requiere". Las
   tres posturas (Pi §2.3, agy §2.3, Claude §3) coinciden en que K3 **requiere** el perfil
   genérico (spec 16) **y K6**; el condicional vale para S1, no para M1. Redactar: "K3 tras el
   perfil (spec 16) y K6; tras S1 solo si el perfil se define sobre el CST del pod".
8. **Correcciones de los maestros no recogidas.** El acuerdo trata `spec-final-candidato.md` y
   `roadmap-produccion.md` como insumos, pero no pide corregir lo que las tres revisiones
   señalaron: fila K3 del roadmap ("M1 + K2a"; sin arista K3→K2a en `12 §1` ni en las posturas),
   fila S2 ("D0 + S1 + K6" donde el backlog dice `K1`), errata "P25"→F25 en el spec §9.2,
   y el etiquetado de HTTP en spec §8.2 (`cross-review-pi.md §A–B`, `producto-operacion-review
   §13`). Añadir una línea: "antes de presentarlos al dueño se aplican esas correcciones".
9. **F2 (ancla externa `orphan`) ausente.** Consenso de `v2-review/discusion.md §2` y
   `cross-review-pi.md §C.8`: es insumo del diseño de K2a/K2b, no parche local. El acuerdo no lo
   nombra; conviene citarlo en el tramo B para que K2a no se congele sin resolverlo.
10. **`:schema-version` y goldens.** Las posturas de Pi (§4) y agy (§3.2) incorporan el
    versionado del envelope y los gates de `producto-operacion-review §9` como condiciones del
    corte 1 sin D0. El tramo E habla de "límites declarados" y "distribución reproducible" pero
    no nombra el envelope ni la CI con pod. Es omisión, no error; añadir si se quiere que E sea
    verificable.

## D. Lo que está bien y no debe tocarse

- Estado del documento ("no es decisión del dueño"), punto 1 (no hay spec final), punto 2 (M1
  spec/impl, literal de la línea 29), punto 3 (K8 "alinear", sin arista), punto 5 (rebuild como
  permiso de decisión 18), tabla de gates del dueño, "Diferencias que no se deben esconder",
  y la sección "Qué significa cerrar". Coinciden con `12 §1`, con `AGENTS.md` y con las tres
  posturas.
