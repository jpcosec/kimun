// @vitest-environment node
// Migrated from graph_ui: /home/jp/proyectos/SLDB_1/UIs/graph_ui/tests/mindmap-notation-style.test.mjs (node:test -> vitest; assertions unchanged, only imports adapted).
// Estilo de notación (spec2viz §13) en la vista Specs: lógica pura de notation-style.mjs y el tamaño
// que el layout reserva para el ícono y las formas dibujadas como contorno.
import {test} from 'vitest';
import assert from 'node:assert/strict';
import {themed, paletteInk, glyphVars, readableInk, luminance, iconKey, OUTLINE_SHAPES, OUTLINES, SHAPE_INNER, shapeBox, innerVars,
  CONTOURS, clipToContour} from '../notation-style.mjs';
import {sizeGlyph} from '../notation-layout.mjs';
import {buildScene} from '../notation.mjs';

const measure = (text, size) => (text || '').length * size * 0.5;

test('themed elige el color del tema activo; un string vale para los dos', () => {
  assert.equal(themed({light: '#fff', dark: '#000'}, 'dark'), '#000');
  assert.equal(themed({light: '#fff', dark: '#000'}, 'light'), '#fff');
  assert.equal(themed({light: '#fff'}, 'dark'), '#fff');
  assert.equal(themed('#0072b2', 'dark'), '#0072b2');
  assert.equal(themed(null), null);
});

const INKS = {light: '#1f2328', dark: '#e6edf3'};

test('glyphVars: sin estilo no hay variables; con relleno el texto toma el ink de la paleta que contrasta', () => {
  assert.deepEqual(glyphVars(null), {});
  assert.deepEqual(glyphVars({icon: 'cpu'}), {});
  const vars = glyphVars({fill: {light: '#e8f4e8', dark: '#1f3a1f'}, stroke: {light: '#2e7d32', dark: '#81c784'}}, 'dark', INKS);
  assert.deepEqual(vars, {'--glyph-fill': '#1f3a1f', '--glyph-stroke': '#81c784', '--glyph-ink': INKS.dark});
  assert.equal(glyphVars({stroke: '#b35900'}, 'light', INKS)['--glyph-ink'], undefined);
});

test('readableInk: un relleno literal claro conserva el texto oscuro también en el tema oscuro', () => {
  assert.equal(glyphVars({fill: {light: '#fff1c2', dark: '#fff1c2'}}, 'dark', INKS)['--glyph-ink'], INKS.light);
  assert.equal(readableInk('#092c42', INKS), INKS.dark);
  assert.equal(readableInk('#dbebf4', INKS), INKS.light);
  assert.equal(readableInk('#fff', null), '#1f2328');
  assert.equal(readableInk('var(--x)', INKS), null);
  assert.ok(luminance('#ffffff') > 0.99 && luminance('#000') === 0);
});

test('paletteInk lee los dos inks del PaletteDoc que nombra la vista', () => {
  const documents = [{model_name: 'PaletteDoc', id: 'default', payload: {name: 'default', ink: {light: '#1a1a1a', dark: '#f0f0f0'}}}];
  assert.deepEqual(paletteInk(documents, 'default'), {light: '#1a1a1a', dark: '#f0f0f0'});
  assert.deepEqual(paletteInk(documents, 'PaletteDoc:default'), {light: '#1a1a1a', dark: '#f0f0f0'});
  assert.equal(paletteInk(documents, 'otra'), null);
  assert.equal(paletteInk(documents, null), null);
});

test('iconKey pasa el nombre kebab-case de lucide a la clave del objeto icons', () => {
  assert.equal(iconKey('app-window'), 'AppWindow');
  assert.equal(iconKey('database'), 'Database');
  assert.equal(iconKey('key-round'), 'KeyRound');
});

test('cada forma de contorno tiene trazo y área interior', () => {
  for (const shape of OUTLINE_SHAPES) {
    assert.ok(OUTLINES[shape], shape);
    const [t, r, b, l] = SHAPE_INNER[shape];
    assert.ok(t + b < 1 && l + r < 1, shape);
    assert.deepEqual(Object.keys(innerVars(shape)), ['--inner-top', '--inner-right', '--inner-bottom', '--inner-left']);
  }
  assert.deepEqual(innerVars('box'), {});
  assert.deepEqual(shapeBox('box', 100, 40), [100, 40]);
});

test('el layout reserva sitio para el ícono, y una forma de contorno crece hasta que el texto quepa en su área interior', () => {
  const plain = sizeGlyph({shape: 'box', label: 'Orders database'}, {measure, wrapWidth: 200});
  const icon = sizeGlyph({shape: 'box', label: 'Orders database', style: {icon: 'database'}}, {measure, wrapWidth: 200});
  assert.ok(icon.width >= plain.width + 20, [plain.width, icon.width]);
  for (const shape of OUTLINE_SHAPES) {
    const glyph = {shape, label: 'Orders database with a long name', keyword: '«external»', style: {icon: 'database'}};
    const size = sizeGlyph(glyph, {measure, wrapWidth: 200});
    const [t, r, b, l] = SHAPE_INNER[shape];
    const textW = Math.max(...size.lines.map(line => measure(line, 12.5))) + 20;
    assert.ok(size.width * (1 - l - r) >= textW, [shape, size.width, textW]);
    assert.ok(size.height * (1 - t - b) >= size.lines.length * 16 + 15, [shape, size.height]);
  }
});

test('buildScene pasa el color resuelto de cada relación y el estilo de cada elemento', () => {
  const view = {notation: 'infra', layout: {kind: 'graph', direction: 'TB'},
    nodes: [{doc: 'a', label: 'A', glyph: 'g.box', shape: 'box', style: {fill: {light: '#fff1c2'}, icon: 'workflow', source: 'glyph'}},
            {doc: 'b', label: 'B', glyph: 'g.box', shape: 'box'}],
    links: [{doc: 'r', source: 'a', target: 'b', relation: 'reads', draw: 'line', label: 'reads', color: {light: '#0072b2', dark: '#56b4e9'}}]};
  const scene = buildScene(view);
  assert.deepEqual(scene.edges.find(e => e.id === 'r').color, {light: '#0072b2', dark: '#56b4e9'});
  assert.equal(scene.nodes.find(n => n.id === 'a').glyph.style.icon, 'workflow');
});

test('clipToContour lleva el extremo de una arista al contorno real, siguiendo su último tramo', () => {
  const box = {x: 100, y: 100, width: 200, height: 100};
  // Nube: una arista que baja al centro llega a la nube más abajo que el borde de la caja.
  const down = clipToContour([{x: 200, y: 0}, {x: 200, y: 100}], box, 'cloud');
  assert.equal(down[1].x, 200);
  assert.ok(down[1].y > 110 && down[1].y < 130, down[1]);
  // Cola: entrando por la derecha, se detiene en la tapa (más adentro que el borde de la caja).
  const left = clipToContour([{x: 400, y: 150}, {x: 300, y: 150}], box, 'queue');
  assert.equal(left[1].y, 150);
  assert.ok(left[1].x <= 300 && left[1].x > 290, left[1]);
  // Paquete: entrando por arriba a la derecha de la pestaña, toca el cuerpo, no la caja.
  const tab = clipToContour([{x: 280, y: 0}, {x: 280, y: 100}], box, 'package');
  assert.ok(Math.abs(tab[1].y - 114) < 0.01, tab[1]);
  // Rombo: entrando por un costado, a mitad de altura, toca el vértice.
  const side = clipToContour([{x: 0, y: 150}, {x: 100, y: 150}], box, 'diamond');
  assert.deepEqual(side[1], {x: 100, y: 150});
  // Desde el origen (atStart) y con una caja normal no cambia nada que no deba.
  const out = clipToContour([{x: 200, y: 200}, {x: 200, y: 300}], box, 'cylinder', true);
  assert.ok(Math.abs(out[0].y - 200) < 0.6 && out[1].y === 300, out);
  const plain = [{x: 200, y: 0}, {x: 200, y: 100}];
  assert.deepEqual(clipToContour(plain, box, 'box'), plain);
  for (const shape of [...OUTLINE_SHAPES, 'diamond']) assert.ok(CONTOURS[shape].length >= 4, shape);
});
