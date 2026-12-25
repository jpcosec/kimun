REFORMULACION
- Propósito: que models_test, release_test y pdf_test dejen de crear carpetas en /tmp que no borran, cumpliendo docs/v2/03 (un test no deja nada fuera de su directorio temporal).
- Resultado: al correrlos, el conteo de kimun-models-cli-*, kimun-bundle-home-* y kimun-pdf-cli-* en /tmp no cambia. Medio: sustituir fs/create-temp-dir por kimun.test-util.interface/temp-dir en los tres.
- Repo: kimun (/home/jp/proyectos/kimun).
- Límites: dentro, solo esos tres tests; fuera, los que ya limpian su carpeta. Validación: scripts/test_jvm.sh models-test pdf-test release-test, bb lint, clojure -M:poly check.

AMBIGUEDADES
1. "pasan a usar temp-dir de test-util": no indica si temp-dir reemplaza la llamada 1:1 o si cada test debe además borrar su carpeta al terminar; sin cita de la firma de temp-dir, habría que inventar si limpia automáticamente.
2. "Cambiar fs/create-temp-dir por kimun.test-util.interface/temp-dir": no dice si la función acepta un prefijo que conserve los nombres kimun-*-cli-* usados en "Done When"; habría que inventar el patrón de nombres.
3. "Contar ... en /tmp antes y después ... da lo mismo": no fija si el conteo debe ser exacto o si basta con que no crezca; y no define si otros procesos concurrentes pueden alterar /tmp, lo que obligaría a inventar un método de aislamiento.
4. "Fuera: los tests que ya borran lo suyo": no indica qué hacer si uno de los tres ya borra parcialmente; habría que decidir por cuenta propia.

DRY-RUN (hipotético, sin ejecutar)
- Lecturas: docs/v2/03-estandares-de-codigo.md; los tres namespaces de test; definición de kimun.test-util.interface/temp-dir.
- Cambios previstos: reemplazar el require y la llamada a fs/create-temp-dir por temp-dir en cada uno de los tres tests.
- Dependencias: test-util disponible en el clasificador de tests de scripts/test_jvm.sh.
- Validaciones futuras: medir conteo de carpetas en /tmp antes y después de los tres tests; scripts/test_jvm.sh models-test pdf-test release-test; bb lint; clojure -M:poly check.

FUTURO
- Un ejecutor debe decidir si temp-dir borra al cerrar; si no lo hace, el cambio no cumple el objetivo.
- Un humano debe confirmar el criterio del conteo (exacto o no creciente).
- El commit y el closeout_evidence los genera otro nodo.
