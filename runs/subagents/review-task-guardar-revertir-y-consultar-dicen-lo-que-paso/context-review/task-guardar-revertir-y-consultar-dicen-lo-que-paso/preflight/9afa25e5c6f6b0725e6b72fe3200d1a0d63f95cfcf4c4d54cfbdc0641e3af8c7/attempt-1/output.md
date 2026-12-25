REFORMULACION
- Propósito: que quien usa la CLI o HTTP de kimun reciba respuestas que dicen qué pasó, y que los ids que kimun entrega sirvan para volver a pedirlos.
- Resultado: cuatro casos de la prueba de uso del 2026-12-25 corregidos (POST /save con ids de GET /graph en carpetas; revert en conflicto que responde ok sin hacer nada; revert por HTTP con 200 y cuerpo vacío; graph que responde cero resultados ante nombres inexistentes), cada uno con su test previo que falla, más documentación en docs/v2/06 alineada con el código.
- Repo: kimun (/home/jp/proyectos/kimun), superficies http, journal, command y graph-model.
- Límites: dentro, solo esos cuatro casos, sus tests y docs/v2/06. Fuera, la seguridad de no salir del proyecto (se mantiene) y el formato de respuestas que hoy son correctas.

AMBIGUEDADES
1. "POST /save rechaza los ids que entrega GET /graph si el documento está en una carpeta": no se indica el formato exacto del id ni cómo se traduce a ruta relativa; obligaría a inventar la regla de conversión id→ruta.
2. "/save acepta rutas relativas dentro del proyecto, con el mismo control de escape que ya usan las otras rutas": no se nombra cuál es ese control; obligaría a inventar qué validador reutilizar.
3. "un revert en conflicto falla con su tipo, los archivos y el código que corresponde": no se define el código de error ni la forma de "tipo"; obligaría a inventar el contrato de error.
4. "El revert por HTTP devuelve lo que hizo": no se especifica el esquema del cuerpo de respuesta; obligaría a inventar los campos.
5. "con los nombres parecidos si los hay": no se define el criterio de similitud ni el número de sugerencias; obligaría a inventar el algoritmo.
6. "Un nodo o relación desconocidos se dicen": la task habla de "nodo" y "relación" pero el scope solo menciona "graph" sin distinguir qué operación de graph; obligaría a inventar qué consultas quedan cubiertas.
7. "docs/v2/06 dice lo que hace el código": no se dice qué secciones revisar ni si la documentación debe reflejar solo estos cuatro casos.

DRY-RUN
(Hipotético, sin ejecutar nada.)
- Lecturas: docs/v2/06-superficies-y-cli.md; módulos http, journal, command y graph-model; tests existentes de estas superficies; el validador de rutas usado por las otras operaciones.
- Cambios previstos: añadir un test fallido por caso; ajustar /save para aceptar rutas relativas con el validador existente; ajustar la respuesta de revert en conflicto (CLI y HTTP) con tipo, archivos y código; devolver el resultado del revert por HTTP; hacer que graph diga "no encontrado" con sugerencias cercanas; actualizar docs/v2/06.
- Dependencias: el validador de escape existente debe ser reutilizable desde /save; el contrato de errores debe fijarse antes de tocar CLI y HTTP.
- Validaciones futuras: scripts/test_jvm.sh, bb lint, bb arch, scripts/check_poly.sh; verificar que un intento de escritura fuera del proyecto sigue rechazado; repetir los cuatro casos de la prueba de uso.

FUTURO
- Decidir el formato exacto de ids, el contrato de error del revert en conflicto y el criterio de sugerencias por similitud (decisión humana o de diseño).
- Escribir los tests fallidos y las correcciones (ejecutor futuro).
- Confirmar si docs/v2/06 debe cubrir solo estos casos o más superficie (decisión humana).
