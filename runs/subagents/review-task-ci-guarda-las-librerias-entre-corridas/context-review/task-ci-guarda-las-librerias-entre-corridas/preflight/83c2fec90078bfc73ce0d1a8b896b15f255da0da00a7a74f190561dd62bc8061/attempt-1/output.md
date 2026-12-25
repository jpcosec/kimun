## REFORMULACION
- **Propósito:** que las corridas de CI con las mismas dependencias no vuelvan a descargar librerías, para que un 429 de Maven Central no rompa el build sin culpa del código.
- **Resultado:** caché de `~/.m2/repository` y `~/.gitlibs` con clave derivada de `deps.edn`, `bb.edn` y `versions.edn`, más restauración parcial; un paso previo que descarga dependencias con reintentos; y el test `clients-that-start-together-share-one-service` muestra la respuesta del cliente al fallar. Criterio: una corrida verde de este commit que guarda la caché, y la siguiente que la restaura.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), archivos `.github/workflows/ci.yml` y `release.yml`.
- **Límites:** no cambiar dependencias ni código del cliente.

## AMBIGUEDADES
1. "clave por los deps.edn, bb.edn y versions.edn": no dice cómo combinar los hashes ni si `versions.edn` existe en el repo. Obligaría a inventar la expresión de `hashFiles`.
2. "y restauración parcial": no define `restore-keys`. Obligaría a inventar el prefijo de respaldo.
3. "las dependencias de los alias y projects que usan los tests": no enumera alias ni projects. Obligaría a deducirlos del repo.
4. "con reintentos": no fija número de intentos, espera ni backoff.
5. "Dentro: .github/workflows/ci.yml y release.yml": el Implementation Path no describe ningún cambio en `release.yml`. Obligaría a inventar qué modificar.
6. "El test muestra la respuesta del cliente cuando falla": no indica qué parte de la respuesta mostrar (estado, cuerpo, cabeceras) ni en qué archivo está el test.
7. "la siguiente la restaura": no define si "siguiente" es la próxima corrida de la misma rama, de otra rama o de `main`. Esto cambia cuándo la clave coincide.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** `ci.yml`, `release.yml`, `deps.edn`, `bb.edn`, `versions.edn` (si existe) y el archivo del test `clients-that-start-together-share-one-service`.
- **Cambios previstos:** en `ci.yml`, un `actions/cache` sobre `~/.m2/repository` y `~/.gitlibs` con clave hash y `restore-keys`; un paso previo de descarga con reintentos; en el test, impresión de la respuesta del cliente en fallo; `release.yml` según se defina.
- **Dependencias:** runner de GitHub Actions con `actions/cache`; Maven Central disponible para el primer llenado; `bb` y `clojure` CLI instalados en el job.
- **Validaciones futuras:** `bb test`, `bb lint`, `clojure -M:poly check`; corrida verde de este commit con caché guardada; una segunda corrida con la misma clave que registre la restauración.

## FUTURO
- Qué alias y projects entran en el paso de descarga, y la política de reintentos (decisión humana).
- Si `release.yml` cambia y en qué sentido.
- Si `versions.edn` existe; si no, si se crea o se quita de la clave (decisión de alcance).
- Si "siguiente" significa misma rama o cualquier rama (decisión humana).
