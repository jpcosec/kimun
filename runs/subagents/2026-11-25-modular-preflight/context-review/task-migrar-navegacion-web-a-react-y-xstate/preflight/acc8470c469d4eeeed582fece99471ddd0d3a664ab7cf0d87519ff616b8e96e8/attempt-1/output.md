## REFORMULACION

**Propósito:** entregar un corte verificable del plan Kimun migrando la navegación web del shell imperativo a React+XState. **Resultado:** en `prototypes/kimun-web`, configurar Vitest; crear `src/state/navigationMachine.js` (máquina XState v5 pura, sin DOM), `src/storage/workspaceStore.js` (adaptador localStorage con claves `kimun:demo:2:*`) y componentes React en `src/components/`, con `ProseMirrorHost.jsx` aislando `src/editor.js`; añadir tests, build y recorrido Playwright con `REPORT.md`. **Repo:** `prototypes/kimun-web`. **Límites:** fuera de alcance migrar el canvas a React Flow y tocar tokens Astryx.

## AMBIGUEDADES

1. «sincronizados con location.hash»: no se define formato ni mapeo estado↔hash; obligaría a inventar el esquema de rutas.
2. «verificacion Playwright»: Playwright no figura en el paso 1, que solo añade «vitest (mas jsdom/@testing-library/react)»; obligaría a inventar instalación y configuración.
3. «runs/subagents/YYYY-MM-DD-react-xstate/REPORT.md»: fecha placeholder y raíz relativa indeterminada; obligaría a inventar ubicación y convención.
4. «adaptador puro de localStorage»: la pureza choca con el acceso a localStorage; no aclara si el storage se inyecta; obligaría a inventar el contrato.
5. «conservando las claves exactas kimun:demo:2:<id>:draft y kimun:demo:2:<id>:versions»: no define `<id>` ni si hay migración de datos previos; obligaría a inventar su semántica.
6. «transiciones XState explorer/link/composicion->anclaje»: faltan nombres de eventos y estados; obligaría a inventar la máquina.
7. «componentes React delgados»: es subjetivo; la lista de componentes excede `files` y este omite `app.js`, `layout.js` y `editor.js`; obligaría a inventar el alcance exacto.

## DRY-RUN

**Lecturas previstas:** `package.json`, `src/app.js`, `src/layout.js`, `src/editor.js`, uso actual de `location.hash` y claves `kimun:demo:2:*`. **Cambios previstos:** añadir dependencias y script `test`; crear máquina, store, componentes y tests; configurar Playwright; escribir `REPORT.md`. **Dependencias:** react, react-dom, xstate, @xstate/react, vitest, jsdom, @testing-library/react; Playwright no declarada. **Validaciones futuras:** `npm test`, `npm run build`, recorrido Playwright y evidencia en `REPORT.md`. Nada se ejecuta aquí.

## FUTURO

Otro nodo o humano debe: proveer/confirmar Playwright y su configuración; fijar fecha y raíz reales de `REPORT.md`; definir el esquema de hash; decidir la inyección de storage; y confirmar nombres de eventos XState.
