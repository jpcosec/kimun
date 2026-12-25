---
estado: vigente
posee: contenido canónico, direcciones stand-off, capas de superficie y decisiones de runtime
fuentes: [components/kernel (canon), scripts/canon_oracle.py, tests/promises.md, formal/lean/]
al: 2026-12-21
---

# SLDB v2 — Sustrato computacional

> Qué construye la arquitectura. El «por qué» está en `01-orden-filosofico.md`; aquí están el
> contenido canónico, las direcciones stand-off, las capas de superficie y las decisiones de
> runtime. El estado de lo implementado lo dan los tests y `05-estado.md`; el anclaje y las
> declaraciones, `00-nucleo.md`, `14 §21` y los borradores de dirección.

---

## 2. Contenido canónico

### 2.1 Contenido canónico y hashing

El hash de un contenido es `H(canonical-bytes(contenido))`, con `H` = SHA-256 del host.

- `canonical-bytes` = serialización EDN canónica, definida como: (1) normalizar toda
  string a NFC; (2) imprimir con `pr-str` (sin `*print-meta*`, sin `*print-namespace-maps*`)
  donde cada mapa se imprime con sus entradas ordenadas por `compare` de la forma impresa
  de la clave, cada set como `#{...}` con sus elementos ordenados por `compare` de su forma
  canónica impresa, y cada vector/lista en su orden; un solo espacio entre elementos,
  ninguno junto a los delimitadores; (3) codificar el string resultante en UTF-8. Solo se
  admiten en contenido canónico: strings, enteros (impresos sin signo `+` ni ceros de
  relleno), booleanos, `nil`, keywords, símbolos, vectores, mapas y sets; **no** flotantes
  ni `#inst`/`#uuid`: el llamante debe convertirlos antes a string (un flotante como su
  representación decimal, p. ej. `"3.14"`; una fecha como ISO-8601; un uuid como sus 36
  caracteres) y `canonical-bytes` **rechaza** cualquier valor de otro tipo. Los
  **literales** de una proposición son solo los valores EDN atómicos: string
  NFC, entero, booleano, `nil`, keyword. Lo implementa `components/kernel` (`canon`) y lo verifica un oráculo independiente en Python
(`bb oracle`, `scripts/canon_oracle.py`).

## 4. Stand-off por debajo del párrafo

La hoja canónica de un documento es el **texto plano de cada párrafo** con offsets de
grafema. Sobre ella:

```
hoja (texto plano, hash)
 ├─ capa markup inline     spans {kind, range}            almacenada en el bloque padre (04 §4)
 ├─ capa oraciones         spans UAX #29                  determinista
 ├─ capa tokens/palabras   spans UAX #29                  determinista
 ├─ capa sintaxis          árbol de spans, por motor      proyección (motor, versión)
 └─ capa menciones         spans → binding a símbolos     proyección o transacción
```

- Las capas deterministas (UAX #29) se **derivan bajo demanda** y se cachean por hash de
  hoja; no son nodos del grafo hasta que algo las referencia. La capa de markup inline
  **no** es derivable del texto plano: se guarda como `:marks` en los `:attrs` del bloque
  padre (`04` §4) y entra en el hash de ese bloque, no en el de la hoja.
- Una dirección hasta el símbolo **existe** (`hoja#hash @ offset`) sin que exista un
  nodo: materialización perezosa. Un corpus de 10⁴ documentos tiene 10⁸ grafemas; no
  pueden ser nodos.
- El anclaje primitivo `(hoja, rango, hash)` unifica oración, sintagma, mención,
  argumento de un hecho y región opaca. Los ids de nodo del árbol de markup son el caso
  privilegiado donde además hay identidad estructural.

Una dirección es `[leaf-id inicio fin]` con offsets en grafemas (UAX #29) sobre el texto NFC de
la hoja; es **virtual** (se resuelve sin que exista un nodo) y solo se materializa cuando algo
la referencia.

## 7. Capas de superficie: CST y modelo estructural neutro

```
texto de cualquier formato
   │  parser de bloques por formato (hoy el segmentador propio, `04`; tree-sitter como pod, decisión 19)
   ▼
CST por formato                     invariante: concat(tokens) == texto
   │  mapeo estructural, lossy, explícito, por formato
   ▼
AST estructural neutro              invariante: parse_f(render_f(A)) == A  para A canónico
   │
   ▼
árbol-índice de documento (ownership) + hojas de texto plano
```

- El orden importa: **no se puede trocear en secciones antes de parsear** (un `# ` dentro
  de un fence o de un bloque HTML no es heading). El chunk es salida del parse de bloques;
  los sub-parsers se inyectan en los rangos resultantes.
- El modelo neutro es pequeño (referencia: pandoc, ~30 tipos) y tiene `Raw` como
  escotilla. Lo que no mapea se conserva como nodo `:opaque` con hash; sigue siendo
  idempotente, deja de ser direccionable por dentro.
- Lo que se pierde al canonicalizar (delimitador de énfasis, marcador de lista, estilo
  de heading, líneas en blanco) es pérdida de **estilo**, aceptable porque el kernel es
  dueño del formato (modelo `prettier`). Lo que se pierde en `Raw` es **direccionabilidad**,
  y es lo único que importa reportar.
- El emisor de cada formato debe ser inverso-correcto (escapes, colisión de fences,
  fusión de listas y énfasis adyacentes). Se verifica con property-based testing sobre
  ASTs generados, no con fixtures a mano.

## 8. Runtime

| Decisión | Elección | Nota |
|---|---|---|
| Lenguaje del kernel | **Clojure, `.cljc` puro** (datos + funciones, sin I/O) | el host es un adaptador |
| Host CLI | **Babashka** para el cliente; los comandos corren en un servicio en la **JVM** | el cliente arranca al instante; el usuario necesita Java (decisión 14, `08 §2`) |
| Pods y plugins nativos | **permitidos con frontera de proceso** | decisión 19: servicios portables y plugins en cualquier lenguaje, pocos y documentados. El pod tree-sitter (`pods/treesitter`, decisión 29) es el parser de código; `bb pod` lo construye |
| Scripting no confiable | **SCI** con allowlist de namespaces | las declaraciones son Clojure que corre sobre SCI |
| Hashing | **SHA-256** (`java.security.MessageDigest` en bb) | |
| NFC | `java.text.Normalizer/normalize` con `Form/NFC` | |
| Python | solo el oráculo `scripts/canon_oracle.py` (`bb oracle`) | no hay adaptadores ni cliente |
| Tests | `clojure.test` + `clojure.test.check` (incluido en Babashka) | |

## 10. Invariantes

```
1. concat(tokens(parse(s))) == s para todo CST.
2. parse_f(render_f(A)) == A para todo AST estructural canónico A y formato f.
3. Lo derivado se reconstruye desde las fuentes; no tiene autoridad.
4. Toda operación sobre un nodo :opaque es reemplazo del blob completo, o se rechaza.
5. Un efecto externo nunca muta lo declarado directamente.
```
