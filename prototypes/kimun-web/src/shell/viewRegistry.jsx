import { useCallback, useMemo } from 'react'
import { IdeWorkspace } from '../views/IdeWorkspace.jsx'
import { GraphView } from '../views/GraphView.jsx'
import { NotationView } from '../views/NotationView.jsx'
import { AuthorWorkspace } from '../views/AuthorWorkspace.jsx'
import { CatalogWorkspace } from '../views/CatalogWorkspace.jsx'
import { DocumentView } from '../views/DocumentView.jsx'
import { RefLink } from '../components/RefLink.jsx'
import { useShell } from './ShellContext.js'
import { anchorRef, parseAnchorRef, refKind, refPath } from './refs.js'

// Every view is opened with a reference: it receives {ref, open} (React 19
// passes `ref` to function components as a plain prop) and reads
// the shared session (client, files, health) from the shell context.

function defaultPath(files) {
  return (files.find(f => f.kind === 'clojure') ?? files[0])?.path
}

function IdeView({ ref, open }) {
  const { client, health, files, replInbox } = useShell()
  const kind = refKind(ref)
  const path = (kind === 'doc' || kind === 'anchor') ? refPath(ref) : defaultPath(files)
  const focusLocator = useMemo(() => parseAnchorRef(ref)?.locator ?? null, [ref])
  const onSelectPath = useCallback(p => open('ide', 'doc:' + p, { where: 'here' }), [open])
  return (
    <IdeWorkspace
      client={client}
      health={health}
      files={files}
      selectedPath={path}
      onSelectPath={onSelectPath}
      focusLocator={focusLocator}
      replInbox={replInbox}
      onOpenAuthor={p => open('author', 'doc:' + p, { where: 'here' })}
      onOpenGraph={() => open('graph', path ? 'doc:' + path : '', { where: 'side' })}
      fileLink={path ? <RefLink refId={'doc:' + path} open={open} /> : null}
    />
  )
}

function AuthorView({ ref, open }) {
  const { client, health, files, refresh } = useShell()
  const path = refKind(ref) === 'doc' ? refPath(ref) : undefined
  return (
    <AuthorWorkspace
      client={client}
      health={health}
      files={files}
      selectedPath={path}
      onSelectPath={p => open('author', 'doc:' + p, { where: 'here' })}
      onDataChanged={refresh}
    />
  )
}

function CatalogView({ open }) {
  const { client, sendToRepl } = useShell()
  return (
    <CatalogWorkspace
      client={client}
      onOpenIde={(path, locator) => open('ide', anchorRef(path, locator), { where: 'here' })}
      onOpenOrigin={ref => open('ide', ref, { where: 'here' })}
      onSendToRepl={sendToRepl}
    />
  )
}

// accepts(kind): kind is one of kimun.kernel.base.ref's kinds, or null for a view
// opened on no reference (the views that have their own picker). natural(kind),
// when present, narrows the kinds the view is the natural view of (default:
// every kind it accepts).
export const VIEWS = [
  {
    id: 'document',
    title: 'Documentos',
    // The browser on no reference; a document or anchor read with its
    // marking; a generated file's recipe. The natural view of documents only:
    // an anchor still opens in the IDE and a generated file in the graph.
    accepts: kind => kind === 'doc' || kind === 'anchor' || kind === 'generated' || kind === null,
    natural: kind => kind === 'doc',
    Component: DocumentView,
  },
  {
    id: 'ide',
    title: 'IDE & S-Expr',
    accepts: kind => kind === 'doc' || kind === 'anchor' || kind === null,
    Component: IdeView,
  },
  {
    id: 'graph',
    title: 'Grafo por foco',
    // Any reference is a focus (or a declared view); none shows the start.
    accepts: () => true,
    Component: GraphView,
  },
  {
    id: 'notation',
    title: 'Notación',
    // The same references as the graph (a focus or a declared view), drawn
    // with a notation. After the graph, so the graph stays the natural view.
    accepts: () => true,
    Component: NotationView,
  },
  {
    id: 'author',
    title: 'Autoría & Bloques',
    accepts: kind => kind === 'doc' || kind === null,
    Component: AuthorView,
  },
  {
    id: 'catalog',
    title: 'Tipos, Plugins & Recetas',
    accepts: kind => kind === null,
    Component: CatalogView,
  },
]

export function findView(id, views = VIEWS) {
  return views.find(v => v.id === id)
}

// The view a reference opens in by default: the first registered view that
// is natural for its kind (documents for doc:, the IDE for anchors and an
// empty reference, the graph for the rest).
export function naturalView(ref, views = VIEWS) {
  const kind = refKind(ref)
  return views.find(v => (v.natural ?? v.accepts)(kind)) ?? views[0]
}

// The view `viewId` when it accepts `ref`, else the natural view of `ref`.
export function viewFor(viewId, ref, views = VIEWS) {
  const view = viewId ? findView(viewId, views) : null
  return view && view.accepts(refKind(ref)) ? view : naturalView(ref, views)
}
