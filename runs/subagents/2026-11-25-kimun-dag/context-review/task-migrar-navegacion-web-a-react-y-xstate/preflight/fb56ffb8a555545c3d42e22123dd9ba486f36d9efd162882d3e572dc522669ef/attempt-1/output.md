## REFORMULACION
El encargo es migrar la navegación web de Kimun a React y coordinarla con XState, entregando un corte verificable. El resultado esperado es una demo donde selección, vista y retorno al origen funcionan bajo React/XState, conservando ProseMirror y las claves de almacenamiento existentes. El repo es el proyecto Kimun (`/mnt/ssd/proyectos/kimun`), aunque el TaskDoc no declara rutas concretas. Límites: no reemplazar ProseMirror ni cambiar claves de almacenamiento; depende de `task-integrar-demo-web-de-kimun`; la validación exige comparar con la demo anterior.

## AMBIGUEDADES
1. “Entregar un corte verificable del plan de Kimun”: no define qué artefacto ni alcance mínimo constituye el corte; obligaría a inventar criterios de aceptación.
2. “Montar React y coordinar selección, vista y retorno al origen con XState”: no especifica entrypoint, router, estructura de estados ni qué significa “origen”; obligaría a inventar arquitectura y semántica de navegación.
3. “Mantener ProseMirror y claves de almacenamiento”: no enumera las claves ni la integración exacta con ProseMirror; obligaría a inventar el contrato de persistencia.
4. “Crear borrador y versión en la demo anterior, abrirlos, editar y recargar en la nueva”: no indica cómo acceder a la demo anterior ni pasos reproducibles; obligaría a inventar el procedimiento de prueba.
5. “Se conserva evidencia de esta prueba”: no fija formato, ubicación ni responsable; obligaría a inventar el criterio documental.

## DRY-RUN
Un ejecutor futuro leería el TaskDoc, la tarea dependiente, el código web actual, configuración de paquetes, entrada React, máquina XState existente o propuesta, integración ProseMirror y claves de almacenamiento. Cambios previstos: montar React, definir máquina XState para selección/vista/retorno, conectar navegación y preservar persistencia/editor. Dependencias: demo integrada previa, gestor de paquetes y entorno de ejecución web. Validaciones futuras: crear borrador y versión en la demo anterior; abrirlos, editarlos y recargar en la nueva; conservar evidencia. No se ejecuta nada.

## FUTURO
`task-integrar-demo-web-de-kimun` debe aportar la demo base. Un humano o nodo validador decidirá si la evidencia basta para cerrar y si el corte cumple el plan.
