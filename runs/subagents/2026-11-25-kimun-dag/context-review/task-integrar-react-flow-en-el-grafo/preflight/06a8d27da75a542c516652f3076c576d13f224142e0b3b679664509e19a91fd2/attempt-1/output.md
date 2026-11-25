## REFORMULACION

Propósito: sustituir el canvas actual del grafo de Kimun por uno basado en `@xyflow/react`, como corte verificable del plan. Resultado: un grafo con ocho nodos, sus enlaces y posiciones iniciales. Repo: `/mnt/ssd/proyectos/kimun` (CWD); el TaskDoc no fija rutas ni paquete. Límites declarados: reemplazo del canvas y representación de esos ocho nodos, enlaces y posiciones; no se delimita más. Es una tarea ejecutable `task.code`, no un agregado ni paquete.

## AMBIGUEDADES

1. «Reemplazar el canvas por @xyflow/react»: no indica archivo, componente ni canvas existente. Obliga a inventar la superficie de cambio.
2. «con los ocho nodos, enlaces y posiciones iniciales»: no define identidad, datos, relaciones ni coordenadas. Obliga a inventar el modelo del grafo.
3. «Verificar selección, apertura del documento, zoom y paneo»: no fija comportamiento esperado ni criterio de aprobación. Obliga a inventar la aceptación.
4. «Se conserva evidencia de esta prueba»: no indica formato, ubicación ni responsable. Obliga a inventar el artefacto de evidencia.
5. «summary: ''», «files: []», «references: []», «atoms: []»: el documento no aporta resumen, archivos ni referencias operativas. Obliga a inventar contexto de ejecución.
6. «depends_on: - task-migrar-navegacion-web-a-react-y-xstate»: no declara el estado o contrato exigido a la dependencia. Obliga a inventar cuándo está satisfecha.
7. «status: draft» frente a «current_node: ritual-execution»: no aclara si el borrador está autorizado para ejecutarse. Obliga a inventar la puerta de aprobación.

## DRY-RUN

Sin ejecutar: un ejecutor leería el TaskDoc y comprobaría la dependencia; localizaría el canvas actual; incorporaría `@xyflow/react`; modelaría ocho nodos, enlaces y posiciones; renderizaría el grafo; después probaría selección, apertura del documento, zoom y paneo, y guardaría evidencia. Dependencias previstas: la migración React/XState y un canvas identificable. Validaciones futuras: las cuatro interacciones citadas y la evidencia conservada. No hay hijos que recorrer.

## FUTURO

`task-migrar-navegacion-web-a-react-y-xstate` debe entregar la base React/XState utilizable. Un humano o nodo de diseño debe fijar los ocho nodos, enlaces, posiciones y el criterio/evidencia de aceptación. Otro nodo valida el corte antes de cerrar.
