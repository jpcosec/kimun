REFORMULACION
Propósito: producir “un corte verificable del plan de Kimun” conectando Composiciones con procedencia por bloque. Resultado: aceptar bloques ordenados con ID local, texto y anclaje opcional, además de recetas que devuelven texto; concatenar igual en preview y generación; conectar el salto web a Anchorings; conservar evidencia de la prueba indicada. Repo: no declarado en el TaskDoc; cwd `/mnt/ssd/proyectos/kimun`. Límites: solo ese alcance; no se definen modelo, contratos ni formato de evidencia. Es `task.code`, no agregado ni paquete: no tiene hijos que recorrer.

AMBIGUEDADES
1. “Aceptar bloques ordenados con ID local, texto y anclaje opcional además de recetas que devuelven texto”: no define forma del bloque, tipo de ID, contrato de receta ni cómo se combinan; obligaría a inventar esquema/API.
2. “Concatenar igual en preview y generación”: no fija separadores, orden, normalización ni si debe existir una función compartida; obligaría a inventar formato y arquitectura.
3. “Conectar el salto web a Anchorings”: “salto web” no identifica ruta, evento ni contrato de destino/rango; obligaría a inventar la integración.
4. “un bloque sin origen; comprobar destino y rango de cada salto”: no dice qué debe ocurrir con el bloque sin origen ni qué rango esperar; obligaría a inventar fixture y aserciones.
5. “Se conserva evidencia de esta prueba”: no indica soporte, ubicación ni contenido; obligaría a inventar el registro.

DRY-RUN
Hipotéticamente, lecturas: este TaskDoc y salidas de `task-previsualizar-recetas-de-kimun` y `task-conectar-documento-y-anchorings-a-kimun`. Cambios previstos: composición de bloques, concatenación compartida preview/generación, conexión del salto web y prueba de dos anclajes del mismo archivo, uno reutilizado y uno sin origen. Dependencias: las dos tareas citadas. Validaciones futuras: destino y rango de cada salto, más evidencia conservada. Sin ejecutar nada.

FUTURO
Un nodo de implementación elegirá módulos y contratos; las dependencias aportarán preview de recetas y anclajes; un humano aceptará la evidencia y cerrará la tarea draft.
