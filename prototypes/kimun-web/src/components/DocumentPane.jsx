import { useEffect, useMemo, useRef } from 'react'
import { DOMSerializer } from 'prosemirror-model'
import { schema } from 'prosemirror-markdown'
import { types } from '../demo.js'
import { readMarkdown } from '../model.js'
import { DOCUMENT_TABS } from '../state/navigationMachine.js'
import { CodeViewer } from './CodeViewer.jsx'
import { HistoryPanel } from './HistoryPanel.jsx'
import { Icon } from './Icon.jsx'
import { ProseMirrorHost } from './ProseMirrorHost.jsx'

function FormatButton({ label, glyph, format, pressed }) {
  const attributes = { 'data-format': format }
  if (pressed !== undefined) attributes['aria-pressed'] = String(pressed)
  return (
    <button type="button" className="icon-button" aria-label={label} title={label} {...attributes}>
      <Icon name={glyph} />
    </button>
  )
}

export function DocumentPane({
  node,
  documentState,
  documentTab,
  onDocumentTab,
  editorRef,
  onDraftChange,
  onOpenLink,
  onSave,
  saving,
  blocked,
  notice,
  activeVersion,
  onSelectVersion,
  onRestore,
  onOpenLinkDialog,
}) {
  const codeDocument = node.path.endsWith('.clj')
  const dirty = documentState.markdown !== documentState.versions[0].markdown
  const wordCount = useMemo(() => {
    if (codeDocument) {
      return documentState.markdown
        ? documentState.markdown.replace(/\r\n?/g, '\n').replace(/\n$/, '').split('\n').length
        : 0
    }
    const doc = readMarkdown(documentState.markdown)
    return doc.textBetween(0, doc.content.size, ' ').trim().split(/\s+/).filter(Boolean).length
  }, [documentState.markdown, codeDocument])
  const status = blocked
    ? 'El navegador no pudo guardar los cambios'
    : notice || (dirty ? 'Borrador local · Sin versionar' : 'Versión ' + documentState.versions.length + ' · Guardado local')

  function handleTabKeyDown(event, tab) {
    const offset = { ArrowLeft: -1, ArrowRight: 1 }[event.key]
    if (!offset) return
    event.preventDefault()
    const current = DOCUMENT_TABS.indexOf(tab)
    const next = DOCUMENT_TABS[(current + offset + DOCUMENT_TABS.length) % DOCUMENT_TABS.length]
    onDocumentTab(next)
    document.getElementById('tab-' + next)?.focus()
  }

  return (
    <section className="document-pane" aria-label="Editor del documento seleccionado">
      <div className="document-header">
        <div className="document-path">
          <Icon name="file-text" /> <span id="document-path" title={node.path}>{node.path}</span>
        </div>
        <button
          type="button"
          className="save-button"
          id="save-version"
          title="Guardar versión (Ctrl o ⌘ + S)"
          disabled={saving || (!dirty && !blocked)}
          onClick={onSave}
        >
          <Icon name="check" /> <span>{saving ? 'Guardando…' : 'Guardar versión'}</span>
        </button>
      </div>
      <div className="document-tabs" role="tablist" aria-label="Vistas del documento">
        {DOCUMENT_TABS.map(tab => (
          <button
            key={tab}
            type="button"
            role="tab"
            id={'tab-' + tab}
            aria-controls={'panel-' + tab}
            data-tab={tab}
            aria-selected={documentTab === tab}
            tabIndex={documentTab === tab ? 0 : -1}
            onClick={() => onDocumentTab(tab)}
            onKeyDown={event => handleTabKeyDown(event, tab)}
          >
            <Icon name={{ document: 'file-text', markdown: 'code', history: 'history' }[tab]} />
            <span>{{ document: 'Documento', markdown: 'Markdown', history: 'Historial' }[tab]}</span>
          </button>
        ))}
      </div>
      <div
        className="editor-toolbar"
        id="editor-toolbar"
        role="group"
        aria-label="Herramientas de edición"
        hidden={documentTab === 'history' || codeDocument}
      >
        <div className="format-controls" id="format-controls" hidden={documentTab !== 'document'}>
          <FormatButton label="Negrita" glyph="bold" format="bold" pressed={false} />
          <FormatButton label="Cursiva" glyph="italic" format="italic" pressed={false} />
          <FormatButton label="Lista" glyph="list" format="list" pressed={false} />
          <FormatButton label="Cita" glyph="quote" format="quote" pressed={false} />
          <span className="tool-divider" aria-hidden="true"></span>
        </div>
        <button
          type="button"
          className="link-tool"
          id="insert-link"
          onMouseDown={event => event.preventDefault()}
          onClick={onOpenLinkDialog}
        >
          <Icon name="link-2" /> <span>Insertar enlace</span>
        </button>
        <div className="format-controls toolbar-end" id="history-controls" hidden={documentTab !== 'document'}>
          <FormatButton label="Deshacer" glyph="undo-2" format="undo" />
          <FormatButton label="Rehacer" glyph="redo-2" format="redo" />
        </div>
      </div>
      <div
        className="document-content"
        role="tabpanel"
        id="panel-document"
        aria-labelledby="tab-document"
        hidden={documentTab !== 'document'}
      >
        <div className="document-sheet">
          <div className="document-type" id="document-type" data-type={node.type}>
            <Icon name={types[node.type].icon} />{types[node.type].label}
          </div>
          {codeDocument && (
            <CodeViewer
              source={documentState.markdown}
              path={node.path}
              label="Fuente Clojure"
              className="code-document"
            />
          )}
          <div hidden={codeDocument}>
            <ProseMirrorHost
              ref={editorRef}
              nodeId={node.id}
              markdown={documentState.markdown}
              onChange={markdown => onDraftChange(markdown)}
              onOpenLink={onOpenLink}
            />
          </div>
        </div>
      </div>
      <div
        className="document-content source-panel"
        role="tabpanel"
        id="panel-markdown"
        aria-labelledby="tab-markdown"
        hidden={documentTab !== 'markdown'}
      >
        <textarea
          id="markdown-editor"
          aria-label={codeDocument ? 'Fuente Clojure' : 'Fuente Markdown'}
          spellCheck="false"
          readOnly={codeDocument}
        ></textarea>
      </div>
      <div
        className="document-content history-panel"
        role="tabpanel"
        id="panel-history"
        aria-labelledby="tab-history"
        hidden={documentTab !== 'history'}
      >
        <HistoryPanel
          markdown={documentState.markdown}
          versions={documentState.versions}
          activeVersion={activeVersion}
          onSelectVersion={onSelectVersion}
          onRestore={onRestore}
        />
      </div>
      <footer className="document-footer">
        <span
          id="document-status"
          role="status"
          className={[dirty ? 'dirty' : '', blocked ? 'error' : ''].filter(Boolean).join(' ') || undefined}
        >
          {status}
        </span>
        <span id="word-count">
          {wordCount} {codeDocument
            ? (wordCount === 1 ? 'línea' : 'líneas')
            : (wordCount === 1 ? 'palabra' : 'palabras')}
        </span>
      </footer>
    </section>
  )
}

const markdownSerializer = DOMSerializer.fromSchema(schema)

function MarkdownDocument({ source }) {
  const container = useRef(null)
  useEffect(() => {
    const parsed = readMarkdown(source)
    container.current.replaceChildren(markdownSerializer.serializeFragment(parsed.content))
  }, [source])
  return <article ref={container} className="ProseMirror" />
}

export function BridgeDocumentPane({ file }) {
  return (
    <section className="workbench" aria-label="Documento de solo lectura">
      <header className="workbench-header"><h1 id="document-path">{file.path}</h1></header>
      <div className="document-content">
        {file.kind === 'clojure' ? <CodeViewer source={file.content} path={file.path} />
          : file.kind === 'markdown' ? <MarkdownDocument source={file.content} />
          : <pre className="workbench-code">{file.content}</pre>}
      </div>
    </section>
  )
}
