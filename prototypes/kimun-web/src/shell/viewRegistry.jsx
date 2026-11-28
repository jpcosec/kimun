import { useCallback, useMemo } from 'react'
import { IdeWorkspace } from '../views/IdeWorkspace.jsx'
import { GraphWorkspace } from '../views/GraphWorkspace.jsx'
import { AuthorWorkspace } from '../views/AuthorWorkspace.jsx'
import { CatalogWorkspace } from '../views/CatalogWorkspace.jsx'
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

function GraphView({ ref, open }) {
  const { client, sendToRepl } = useShell()
  const kind = refKind(ref)
  const focusId = kind === 'doc' ? 'at:' + refPath(ref) : (ref || undefined)
  return (
    <GraphWorkspace
      client={client}
      focusId={focusId}
      onOpenIde={p => open('ide', 'doc:' + p, { where: 'here' })}
      onOpenAuthor={p => open('author', 'doc:' + p, { where: 'here' })}
      onSendToRepl={sendToRepl}
      renderRef={id => <RefLink refId={id} open={open} />}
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
      onSendToRepl={sendToRepl}
    />
  )
}

// accepts(kind): kind is one of kimun.kernel.ref's kinds, or null for a view
// opened on no reference (the views that have their own picker).
export const VIEWS = [
  {
    id: 'ide',
    title: 'IDE & S-Expr',
    accepts: kind => kind === 'doc' || kind === 'anchor' || kind === null,
    Component: IdeView,
  },
  {
    id: 'graph',
    title: 'Grafo BD',
    accepts: () => true,
    Component: GraphView,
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
// accepts its kind (IDE for documents and anchors, the graph for the rest).
export function naturalView(ref, views = VIEWS) {
  const kind = refKind(ref)
  return views.find(v => v.accepts(kind)) ?? views[0]
}

// The view `viewId` when it accepts `ref`, else the natural view of `ref`.
export function viewFor(viewId, ref, views = VIEWS) {
  const view = viewId ? findView(viewId, views) : null
  return view && view.accepts(refKind(ref)) ? view : naturalView(ref, views)
}
