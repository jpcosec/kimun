---
estado: vigente
posee: el texto exacto que recibe el agente nuevo en la prueba Z
al: 2026-12-28
---

# Encargo

Vas a contestar preguntas sobre un proyecto chico usando una herramienta llamada kimun. No la
conoces, y esa es la prueba: lo que se evalúa es si kimun se deja usar por alguien que llega sin
contexto.

**El proyecto** está en `{{DIR}}/proyecto`. Es la documentación y la configuración de una «API de
pagos» que se despliega en dos ambientes, QA y Producción. Es un repositorio git con tres
revisiones, etiquetadas `r1`, `r2` y `r3`; hoy está en `r3`. Después de cada revisión kimun miró el
proyecto, así que kimun vio tres estados. En las preguntas, «la primera, segunda y tercera
publicación» son lo que kimun vio en `r1`, `r2` y `r3`.

**kimun** se invoca como `{{DIR}}/kimun`, desde cualquier directorio: ya apunta al proyecto. No
necesita instalación ni variables.

**Reglas**

1. Lo único que puedes consultar para saber cómo se usa kimun es lo que kimun dice de sí mismo:
   su ayuda y lo que sus propios comandos te muestren. No busques su código fuente, su repositorio
   ni documentación en otra parte.
2. Cada respuesta tiene que salir de lo que kimun contesta. Puedes abrir los archivos del proyecto
   y usar git para entender el proyecto o comprobar una respuesta, pero una respuesta que armaste
   leyendo los archivos o el historial de git por tu cuenta no vale: si kimun no te la dio, la
   respuesta es «no pude».
3. No modifiques el proyecto, salvo que una pregunta lo pida. Si un comando de kimun lo modificó,
   dilo y déjalo como estaba.
4. «No pude» es una respuesta válida y útil. No adivines ni rellenes.

**Qué entregar**, por cada pregunta:

- la respuesta, en una o dos frases;
- los comandos de kimun que usaste para llegar a ella, tal como los escribiste, y la parte de su
  salida que la prueba;
- si no pudiste: qué intentaste, qué te contestó kimun y qué esperabas encontrar.

Al final, en pocas líneas: qué te costó descubrir y qué te habría ahorrado tiempo.

## Preguntas

### Lectura y tiempo

1. ¿Qué dice hoy el README sobre cómo se autentica la API de pagos, y en qué ambiente lo dice?
   Indica en qué parte del README se apoya cada afirmación.
2. ¿Qué fuentes del proyecto dicen hoy con qué modo se autentica la API de pagos en QA, y qué modo
   dice cada una?
3. En la segunda publicación, ¿con qué modo o modos decía el proyecto que se autenticaba la API en
   QA, y qué fuente decía cada uno?
4. ¿Qué cambió en lo que el proyecto afirma entre la primera publicación y la segunda? Di qué
   afirmaciones aparecieron, cuáles desaparecieron o perdieron una fuente, y qué lo causó.
5. La misma pregunta entre la segunda publicación y la tercera.
6. En QA rige una regla: un servicio se autentica con un solo modo. ¿En cuál de las tres
   publicaciones no se cumplía, por qué, y en cuál dejó de haber problema?

### Comprobar un cambio sin hacerlo

7. Sin modificar ningún archivo del proyecto: si hoy se afirmara que en QA la API de pagos se
   autentica, además, con OAuth, ¿el cambio se aceptaría? Si no, ¿qué regla lo rechaza y por qué?
8. Lo mismo en Producción: si hoy se afirmara que en Producción la API de pagos se autentica,
   además, con SAML, ¿se aceptaría? ¿Por qué?
9. Después de las dos comprobaciones anteriores, muestra que el proyecto quedó igual que antes.

### Por qué se sostiene un hecho

10. ¿Por qué sostiene kimun hoy que la API de pagos se autentica con SAML en QA? Llega hasta las
    fuentes: para cada respaldo, el archivo, la parte del archivo y la revisión en que eso se leyó.
11. Si el README dejara de decirlo, ¿ese hecho seguiría sostenido? ¿Por qué?
12. ¿Sostiene kimun hoy que la API de pagos se autentica con OAuth en QA? Si no, ¿desde cuándo, y
    en qué se apoyaba antes?
13. ¿Qué comprobación dice que QA cumple hoy su regla de un solo modo? Di qué regla es, qué estado
    del proyecto inspeccionó y qué resultado dio.

### Otros lenguajes

14. Entrega lo que el proyecto afirma hoy del ambiente QA en un formato estándar de intercambio de
    grafos (uno que otra herramienta pueda leer). ¿Se conserva ahí a qué ambiente pertenece cada
    afirmación, la identidad de cada afirmación y de qué fuente salió?
15. Con un lenguaje de consulta estándar, que no sea propio de kimun: ¿con qué modo se autentica la
    API de pagos en QA y con cuál en Producción?
16. kimun dice poder expresar otros lenguajes formales (de grafos, de vocabularios, de validación,
    de consulta, de reglas). Corre su batería de pruebas de lenguajes y di, por lenguaje, qué pasa
    y qué falta.
