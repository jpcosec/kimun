---
sldb:
  by: agent
  at: '2026-12-28T11:42:46Z'
  authority: generated
  via: create_document
id: atom-una-publicacion-es-lo-que-kimun-vio-del-proyecto-cada-vez-que-sus-fuentes-cambiaron
title: Una publicación es lo que kimun vio del proyecto cada vez que sus fuentes cambiaron
five_wh_one_plus: what
tags: []
pointers: []
---

# Una publicación es lo que kimun vio del proyecto cada vez que sus fuentes cambiaron

## Answer

kimun publications lista las publicaciones; publications show PUB dice lo que se afirmaba en una, y publications diff FROM TO lo que apareció, desapareció o cambió de fuentes entre dos, con --context y --about. Una publicación se nombra por número de orden, batch o prefijo de commit (4 caracteres o más); los tags de git no se resuelven. Cada publicación lleva el commit que kimun vio (HEAD al publicar), y un proyecto sin cambios no escribe una publicación nueva. En el SDK: (publications), (publication pub opts), (publication-diff from to opts).
