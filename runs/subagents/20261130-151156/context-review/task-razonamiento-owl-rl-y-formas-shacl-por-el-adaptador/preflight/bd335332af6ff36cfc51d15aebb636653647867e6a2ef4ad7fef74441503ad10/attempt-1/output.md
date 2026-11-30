REFORMULACION
Propósito: implementar razonamiento OWL RL y validación SHACL mediante el adaptador semántico, con deducciones registradas como `:calculated`. Resultado: operaciones `reason`/`validate`; SDK `reason`, `correct!`, `validate-shapes`; capa de vocabularios; jerarquía por puntos como `rdfs:subClassOf`; `def-type` como `sh:NodeShape`; rechazo por hook; docs y evidencia. Repo: worktree `/home/jp/proyectos/kimun-reason`, rama `feat/reason-shacl`, desde `main` con las tareas del compilador Turtle y nombres canónicos integradas. Límites: fuera proyección de modelos de documento, SPARQL, `domainIncludes`/`rangeIncludes`, persistir lo calculado y razonamiento DL.

AMBIGUEDADES
1. «docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §5.5 y §5.6» no se incluye: obligaría a inventar el diseño exacto.
2. «mecanismo de la tarea de vocabularios» no se define: obligaría a inventar cómo se generan términos anónimos por huella.
3. «un hook de Acción adoptado» no especifica contrato: obligaría a inventar la API real de hooks.
4. «sh/property como término anónimo por huella»: obligaría a inventar el algoritmo de huella.
5. «con declare-add! (correction prop:<id> "<reason>")»: obligaría a inventar sintaxis y semántica exactas.
6. «su ida y vuelta en la evidencia»: obligaría a inventar el criterio de ida y vuelta.
7. «unos veinte más»: obligaría a inventar qué namespaces ejecutar.
8. «la paridad está suspendida»: obligaría a inventar alcance y excepciones de la paridad.

DRY-RUN
Lecturas futuras: TaskDoc, docs citados, `AGENTS.md`, tareas dependientes. Cambios previstos: A vocabularios; B `reason`/`validate`; C SDK `reason`; D `correct!`; E regla `subclass*`; F formas SHACL; G hook de rechazo; H docs. Dependencias: compilador Turtle y nombres canónicos. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors`, pytest/vitest/build/playwright, pytest del adaptador y evidencia. Sin ejecutar.

FUTURO
El coordinador escribe `REPORT.md`; un humano resuelve las ambigüedades; las tareas dependientes aportan compilador y nombres; las validaciones confirman el resultado conjunto.
