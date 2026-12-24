## REFORMULACION

- **Propósito:** que kimun funcione en la JVM como primer paso hacia la migración desde Babashka, usando Polylith según su guía. El servicio es opcional ("si hace falta").
- **Resultado:** la suite completa pasa en la JVM con cero fallas y sigue pasando en Babashka con el mismo código.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** dentro, `iri-str?` en `components/graph/.../literal.cljc`, el lanzamiento del worker de `code eval` en `bases/cli/.../code.cljc`, el error de `--read-only` que llega como `sci/error`, `release_test.cljc` y un corredor de la suite en la JVM. Fuera: rendimiento, Datomic y distribución.

## AMBIGUEDADES

1. "iri-str? privada usada desde su interface": no dice si debe hacerse pública, moverse o reemplazarse. Obligaría a elegir la API del componente.
2. "el worker de code eval se lanza con el ejecutable del proceso actual y supone bb": no define qué ejecutable usar en la JVM (`java -cp`, script, otro). Obligaría a inventar el mecanismo de lanzamiento.
3. "el error de --read-only que en la JVM llega como sci/error": no indica qué comportamiento esperado debe tener ese error. Obligaría a inventar el mapeo.
4. "y un corredor de la suite en la JVM": no especifica cómo se invoca ni qué herramienta lo hace. Obligaría a inventar el comando.
5. "Implementation Path" está vacío (solo la plantilla). Obligaría a diseñar la ruta de implementación.
6. "Una corrida en copia (commit a73859e0) dio ... 15 fallas en 5 archivos": solo se nombra un archivo en scope. No se sabe si los otros cuatro quedan dentro.
7. "como servicio si hace falta": no está claro si el servicio entra en el alcance de esta tarea.
8. "closeout_evidence: tests, commit" sin rama ni commit objetivo: no se sabe dónde debe quedar el commit.

## DRY-RUN

Ejecutor futuro, hipotético, sin ejecutar nada:

- **Lecturas:** los cuatro archivos del alcance, la guía de Polylith y la salida de la corrida en a73859e0 para listar las 15 fallas.
- **Cambios previstos:** hacer pública o mover `iri-str?` (decisión pendiente, ver 1); cambiar el lanzamiento del worker para usar el runtime JVM; mapear `sci/error` de `--read-only` según el criterio que se defina; ajustar `release_test.cljc`; añadir un corredor JVM.
- **Dependencias:** bb (para lint y tests actuales), JDK, herramienta de build de la JVM (no especificada).
- **Validaciones futuras:** `bb lint`, `bb test`, suite completa en JVM con cero fallas y cero errores, y repetición de la suite en Babashka.

## FUTURO

- Un humano debe decidir la forma de la API de `iri-str?`, si el servicio entra en esta tarea, qué herramienta usa el corredor JVM y en qué rama queda el commit.
- Un ejecutor debe producir los cambios de código y el corredor una vez que estas decisiones estén tomadas.
- Un humano debe confirmar cuáles son los cinco archivos con fallas.
