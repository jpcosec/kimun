---
sldb:
  by: agent
  at: '2026-12-28T11:42:59Z'
  authority: generated
  via: create_document
id: atom-la-ayuda-de-kimun-se-ordena-por-lo-que-se-quiere-hacer-y-dice-lo-que-todavia-no-se-puede
title: La ayuda de kimun se ordena por lo que se quiere hacer y dice lo que todavía
  no se puede
five_wh_one_plus: how
tags: []
pointers: []
---

# La ayuda de kimun se ordena por lo que se quiere hacer y dice lo que todavía no se puede

## Answer

kimun --help es una pantalla corta ordenada por tarea, con un comando para copiar en cada una y una sección «not yet» que nombra lo que ningún comando hace todavía. kimun help GROUP da la ayuda de un grupo con un ejemplo que corre; kimun help forms [WORD] lista las formas de eval; kimun help all es la referencia completa. bases/cli/test/kimun/cli/help_test.cljc corre cada comando de la primera pantalla y el ejemplo de cada grupo, así que la ayuda no puede quedar desactualizada sin que falle. Un comando nuevo entra ahí; una capacidad que falta se dice en «not yet».
