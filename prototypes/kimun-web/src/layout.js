import { icon } from './icons.js'
import { types } from './demo.js'

export function button(name, glyph, attributes = '') {
  return '<button type="button" class="icon-button" aria-label="' + name + '" title="' + name + '" ' + attributes + '>' + icon(glyph) + '</button>'
}

export function layout() {
  const legend = Object.entries(types).map(([type, info]) =>
    '<span class="legend-item" data-type="' + type + '"><span></span>' + info.label + '</span>').join('')
  return `
    <div class="shell" data-workspace-view="graph" data-mobile-view="graph">
      <aside class="sidebar" aria-label="Explorador de documentos">
        <div class="brand"><img src="/kimun.svg" alt="" width="34" height="34"><span>kimun<span class="brand-period">.</span></span></div>
        <div class="sidebar-body">
          <div class="workspace">
            <span class="workspace-symbol">${icon('box')}</span>
            <div><strong>Espacio de demo</strong><small>Grafo de conocimiento</small></div>
          </div>
          <label class="search">${icon('search')}<input id="search" type="search" placeholder="Buscar…" autocomplete="off" aria-label="Buscar documento"><kbd>Ctrl K</kbd></label>
          <div class="explorer-title">Explorador <span id="explorer-count"></span></div>
          <nav id="document-list" aria-label="Documentos de demo"></nav>
        </div>
        <div class="sidebar-foot">${icon('lock-keyhole')}<span>Espacio privado</span></div>
      </aside>
      <header class="topbar">
        <div class="breadcrumbs">
          ${button('Mostrar explorador', 'menu', 'id="open-sidebar" aria-expanded="false"')}
          <span class="breadcrumb-base">Espacio de demo</span>
        </div>
        <nav class="workspace-nav" aria-label="Vistas de Kimun">
          <button type="button" data-workspace-tab="graph">${icon('network')}<span>Grafo</span></button>
          <button type="button" data-workspace-tab="anchors">${icon('anchor')}<span>Anchorings</span></button>
          <button type="button" data-workspace-tab="compositions">${icon('layers')}<span>Composiciones</span></button>
        </nav>
        <div class="topbar-right"><span class="local-label"><span></span>Datos de demo</span></div>
      </header>
      <div class="mobile-switch" aria-label="Vista principal">
        <button type="button" id="mobile-graph" aria-pressed="true">${icon('network')} Grafo</button>
        <button type="button" id="mobile-document" aria-pressed="false">${icon('file-text')} Editor</button>
      </div>
      <main class="workspace-main">
        <section class="graph-pane" aria-labelledby="graph-title">
          <div class="graph-header">
            <div><h1 id="graph-title">Grafo del espacio</h1><p id="graph-count"></p></div>
            <button type="button" class="neighborhood" id="neighborhood" aria-pressed="false">${icon('circle-dot')} Vecindad</button>
          </div>
          <div class="graph-canvas" id="graph-canvas" aria-label="Grafo interactivo de documentos">
            <div class="canvas-legend" aria-label="Tipos de nodo">${legend}</div>
            <div class="graph-focal" id="graph-focal">
              <div class="graph-stage" id="graph-stage">
                <svg class="edges" id="graph-edges" viewBox="0 0 612 501" aria-hidden="true"></svg>
                <div id="graph-nodes"></div>
              </div>
            </div>
            <div class="canvas-tools" aria-label="Controles del grafo">
              ${button('Acercar grafo','plus','id="zoom-in"')}
              ${button('Alejar grafo','minus','id="zoom-out"')}
              ${button('Centrar grafo','maximize','id="fit-graph"')}
            </div>
            <span class="canvas-tip">Arrastra para mover · Desplaza para acercar</span>
          </div>
          <section class="connections" aria-labelledby="connections-title">
            <div class="connections-heading"><h2 id="connections-title">Conexiones</h2><span id="connections-count"></span></div>
            <div id="connections-list" class="connections-list"></div>
          </section>
        </section>
        <section class="document-pane" aria-label="Editor del documento seleccionado">
          <div class="document-header">
            <div class="document-path">${icon('file-text')} <span id="document-path"></span></div>
            <button type="button" class="save-button" id="save-version" title="Guardar versión (Ctrl o ⌘ + S)">${icon('check')} <span>Guardar versión</span></button>
          </div>
          <div class="document-tabs" role="tablist" aria-label="Vistas del documento">
            <button type="button" role="tab" id="tab-document" aria-controls="panel-document" data-tab="document">${icon('file-text')} <span>Documento</span></button>
            <button type="button" role="tab" id="tab-markdown" aria-controls="panel-markdown" data-tab="markdown">${icon('code')} <span>Markdown</span></button>
            <button type="button" role="tab" id="tab-history" aria-controls="panel-history" data-tab="history">${icon('history')} <span>Historial</span></button>
          </div>
          <div class="editor-toolbar" id="editor-toolbar" role="group" aria-label="Herramientas de edición">
            <div class="format-controls" id="format-controls">
              ${button('Negrita', 'bold', 'data-format="bold" aria-pressed="false"')}
              ${button('Cursiva', 'italic', 'data-format="italic" aria-pressed="false"')}
              ${button('Lista', 'list', 'data-format="list" aria-pressed="false"')}
              ${button('Cita', 'quote', 'data-format="quote" aria-pressed="false"')}
              <span class="tool-divider" aria-hidden="true"></span>
            </div>
            <button type="button" class="link-tool" id="insert-link">${icon('link-2')} <span>Insertar enlace</span></button>
            <div class="format-controls toolbar-end" id="history-controls">
              ${button('Deshacer', 'undo-2', 'data-format="undo"')}
              ${button('Rehacer', 'redo-2', 'data-format="redo"')}
            </div>
          </div>
          <div class="document-content" role="tabpanel" id="panel-document" aria-labelledby="tab-document">
            <div class="document-sheet">
              <div class="document-type" id="document-type"></div>
              <div id="document-editor"></div>
            </div>
          </div>
          <div class="document-content source-panel" role="tabpanel" id="panel-markdown" aria-labelledby="tab-markdown" hidden>
            <textarea id="markdown-editor" aria-label="Fuente Markdown" spellcheck="false"></textarea>
          </div>
          <div class="document-content history-panel" role="tabpanel" id="panel-history" aria-labelledby="tab-history" hidden></div>
          <footer class="document-footer">
            <span id="document-status" role="status"></span><span id="word-count"></span>
          </footer>
        </section>
      </main>
      <main id="anchor-workbench" class="workbench" hidden aria-labelledby="anchor-heading"></main>
      <main id="composition-workbench" class="workbench" hidden aria-labelledby="composition-heading"></main>
    </div>
    <dialog id="link-dialog" aria-labelledby="link-title">
      <div class="dialog-heading"><h2 id="link-title">Enlazar documento</h2>${button('Cerrar', 'x', 'id="close-link-dialog"')}</div>
      <p>Elige el documento que quieres conectar con el actual.</p>
      <div id="link-options"></div>
    </dialog>
  `
}
