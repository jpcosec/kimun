# Prototipo web portátil

El código del prototipo quedó en `prototypes/kimun-web/`. La demo tiene sus propios datos,
borradores y versiones en el navegador.

## Verificación

- `npm ci` desde el directorio del prototipo instaló las dependencias del lockfile.
- `npm run build` compiló 74 módulos y generó el HTML, CSS y JavaScript estáticos.
- La comparación con la compilación que pasó las pruebas en el navegador verificó igualdad de
  archivos.
- El chequeo de fixtures resolvió los diez selectores y las tres recetas. Cambiar el fragmento
  de restauración actualizó su captura en la composición. Cambiar el encabezado produjo una
  captura ausente.
