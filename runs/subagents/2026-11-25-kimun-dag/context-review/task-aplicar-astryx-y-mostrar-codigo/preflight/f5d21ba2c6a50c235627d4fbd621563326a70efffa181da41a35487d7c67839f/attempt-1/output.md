## REFORMULACION

Encargo del nodo `task-aplicar-astryx-y-mostrar-codigo` (tipo `task.code`, estado `draft`), en el repo `/mnt/ssd/proyectos/kimun`. Propósito: entregar un corte verificable del plan de Kimun aplicando Astryx y mostrando código. Resultado esperado: una superficie que use `paper-tokens.css` de SLDB Surface y el template IDE como referencia, más un archivo `.clj` de demo. Límite: depende de `task-migrar-navegacion-web-a-react-y-xstate`; no se define alcance adicional ni archivos destino (`files: []`).

## AMBIGUEDADES

1. «Aplicar Astryx y mostrar código»: no se define qué es Astryx, cómo aplicarlo ni qué código mostrar. Obligaría a inventar integración y salida.
2. «Usar paper-tokens.css de SLDB Surface y el template IDE como referencia»: sin rutas ni repositorio concreto. Obligaría a inventar ubicaciones y modo de uso.
3. «Incorporar un .clj de demo»: sin nombre, ruta ni contenido. Obligaría a inventar el archivo y su demo.
4. «Ver sintaxis y números de línea en Documento, rango en Anchorings y salto al origen desde Composiciones»: no define esos componentes ni el criterio de aceptación. Obligaría a inventar UI y aserciones.
5. «Entregar un corte verificable del plan de Kimun»: no concreta qué corte ni qué evidencia. Obligaría a inventar alcance y prueba.
6. «depends_on: task-migrar-navegacion-web-a-react-y-xstate»: sin estado ni entrega declarada. Obligaría a asumir que existe y está completada.

## DRY-RUN

Lecturas previstas: este TaskDoc, la salida de la tarea dependiente, `paper-tokens.css` de SLDB Surface y el template IDE. Cambios previstos: incorporar Astryx, añadir un `.clj` de demo y preparar la vista de código. Dependencias: migración de navegación web a React/XState. Validaciones futuras: comprobar sintaxis y numeración de líneas en Documento, rango en Anchorings y salto al origen desde Composiciones. Nada se ejecuta en este nodo.

## FUTURO

Otro nodo debe entregar la migración de navegación y, si aplica, las referencias de SLDB Surface. Un humano decide las rutas, el contenido del demo y la aceptación final. El ejecutor futuro realizará las validaciones y conservará la evidencia.
