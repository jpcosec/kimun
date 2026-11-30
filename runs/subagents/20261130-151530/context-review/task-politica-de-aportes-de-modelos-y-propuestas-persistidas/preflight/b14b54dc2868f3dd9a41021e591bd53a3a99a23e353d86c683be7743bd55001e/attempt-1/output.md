REFORMULACION
Propósito: implementar en Kimun el mecanismo que permite recibir aportes de modelos, decidir con una política declarada si se aceptan, quedan como propuesta o se descartan, y persistir propuestas y decisiones. Resultado: operaciones SDK (`contribute!`, `replace-proposal`, `contribution-log`), registro versionado `kimun/contributions.edn` que sobrevive a `reload!`, evento `:contribution` y efecto `:decide` en hooks, puerto `Contributor` con adaptador falso y nota en §5.9. Repo: worktree `/home/jp/proyectos/kimun-contrib`, rama `feat/model-contributions` desde `main`. Límites: no llamar a Jev/TypeSafe ni a ningún LLM real; sin permisos por proyecto, aprendizaje automático de umbrales ni cara web.

AMBIGUEDADES
1. «un :when que no responde -> :propose»: no aclara si “no responde” es `nil`, `false` o excepción; obliga a inventar la semántica.
2. «declare-add! de (r a b) … por los hooks :before-write»: no da firma ni contrato de esos hooks; obliga a inventar aridad y orden.
3. «:id es el id de la proposición (r a b) como hoy»: “como hoy” remite a contexto ausente; obliga a inventar el algoritmo de id.
4. «Las propuestas de hoy (hooks :propose)»: no identifica dónde están ni su formato; obliga a inventar la migración.
5. «Ejecutar los namespaces nuevos junto con unos veinte más»: no lista cuáles; obliga a inventar la selección.
6. «(contribution-log {:by "<modelo>"})»: no define coincidencia exacta o por prefijo; obliga a inventar el filtro.
7. «Archivo ilegible -> action/bad-log con la línea»: un archivo ilegible no necesariamente tiene línea legible; obliga a inventar el diagnóstico.

DRY-RUN
Lecturas: TaskDoc, AGENTS.md, hooks, SDK, `projection/write`, pruebas existentes y §5.9. Cambios previstos: hooks (`:contribution`, `:decide`), registro y migración de propuestas, operaciones SDK, puerto/adaptador falso, docs. Dependencias: `declare-add!`, `write/save!`, `reload!`, `flock`/`memcap`, pod treesitter. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors`, pruebas web y `grep` sin clientes de red. Sin ejecutar nada.

FUTURO
El coordinador escribe `REPORT.md`; quedan para otro nodo o decisión humana el adaptador real, permisos por proyecto, aprendizaje de umbrales y cara web.
