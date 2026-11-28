## REFORMULACION
Encargo ejecutable `task.code`: migrar a kimun-web (`/home/jp/proyectos/kimun/prototypes/kimun-web`) los módulos puros de dibujo de notaciones existentes en graph_ui (`/home/jp/proyectos/SLDB_1/UIs/graph_ui`). Resultado: copias anotadas en `src/notation/`, tests portados a vitest, `NotationView.jsx`, métodos de cliente, botón en GraphView, descarga de YAML/SVG y e2e. Límites: no rehacer módulos ni editar diagramas; adaptar solo imports; conservar aserciones de tests. No es agregado.

## AMBIGUEDADES
1. «una vista 'notation'»: no se fija ruta, nombre de ruta ni punto de navegación; obligaría a inventar el enrutado.
2. «un aviso Astryx dentro de la vista»: no se concreta componente/API Astryx; obligaría a inventar su uso.
3. «sus tests portados a vitest»: no se indica ruta ni nombres destino; obligaría a inventar la estructura de tests.
4. «descarga del spec YAML de specIR (/api/view/export)»: no se detalla verbo, parámetros ni formato de respuesta; obligaría a inventar el contrato HTTP, aunque `exportSpec(spec, notation)` acota algo.

## DRY-RUN
Lecturas: TaskDoc; módulos, CSS, `notation-view.js`, tests y `package.json` de graph_ui; `GraphView`, cliente, configuración vitest/e2e y contratos de `/api/view`, `/api/notations`, `/api/view/export` en kimun-web. Cambios previstos: copiar ocho módulos y CSS con cabecera de origen; portar tres tests sin cambiar aserciones; crear `src/notation/`, `src/views/NotationView.jsx`; ampliar `kimunClient.js`; añadir botón en GraphView; crear `e2e/notation.spec.js`; agregar `elkjs` si falta. Dependencias: archivos fuente, `elkjs` con `elk.bundled.js`, Astryx, RefLink, endpoints y pod de treesitter. Validaciones futuras: `npm test`, `npm run build` y e2e con `KIMUN_POD`; comprobar rótulos SVG y YAML con `type:`.

## FUTURO
Otros nodos deben entregar los endpoints y contratos de specIR/notaciones/exportación, la vista por foco y la exportación; un humano decide ubicación/navegación de la vista y tratamiento de conflictos de migración.
