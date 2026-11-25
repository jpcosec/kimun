import 'prosemirror-view/style/prosemirror.css'
import './style.css'
import { demoNodes, groups, types } from './demo.js'
import { byId, commitVersion, describe, loadWorkspace, persistDraft, readMarkdown, relativeLink, resolveLink } from './model.js'
import { icon } from './icons.js'
import { layout } from './layout.js'
import { mountEditor } from './editor.js'
import { mountGraph } from './graph.js'
import { mountWorkbenches } from './workbench.js'

const $ = selector => document.querySelector(selector)
const app = $('#app')
app.innerHTML = layout()

const documents = await loadWorkspace()
const descriptions = new Map(demoNodes.map(node => [node.id, describe(node, readMarkdown(documents.get(node.id).markdown))]))
const blocked = new Set()
const tabs = [...document.querySelectorAll('[data-tab]')]
const workspaceTabs = [...document.querySelectorAll('[data-workspace-tab]')]
const explorer = $('#document-list')
const search = $('#search')
const shell = $('.shell')
const saveButton = $('#save-version')
const linkDialog = $('#link-dialog')
let selected
let mode = 'document'
let workspaceView = 'graph'
let activeVersion
let saving = false
let notice = ''

const editor = mountEditor(updateDraft, href => {
  const linked = resolveLink(byId.get(selected), href)
  if (linked) openNode(linked)
})
const graph = mountGraph(openNode)
const workbenches = mountWorkbenches({
  documents,
  editSource: nodeId => setWorkspaceView('graph', { nodeId }),
  viewSource: (nodeId, anchorId) => setWorkspaceView('anchors', { nodeId, anchorId }),
  viewComposition: (recipeId, anchorId) => setWorkspaceView('compositions', { recipeId, anchorId }),
})

const navRows = new Map()
const navGroups = new Map()
for (const group of groups) {
  const section = document.createElement('div')
  section.className = 'nav-group'
  const heading = document.createElement('h2')
  heading.innerHTML = icon('folder-open') + group.label
  section.append(heading)
  navGroups.set(group.id, section)
  for (const node of demoNodes.filter(item => item.group === group.id)) {
    const row = document.createElement('button')
    row.type = 'button'
    row.className = 'nav-document'
    row.innerHTML = icon('file-text') + '<span></span>'
    row.addEventListener('click', () => setWorkspaceView(workspaceView, { nodeId: node.id }))
    navRows.set(node.id, row)
    section.append(row)
  }
  explorer.append(section)
}
const noResults = document.createElement('p')
noResults.textContent = 'Sin documentos para esa búsqueda.'
noResults.className = 'empty-search'
explorer.append(noResults)

function fold(text) {
  return text.toLocaleLowerCase('es').normalize('NFD').replace(/\p{Diacritic}/gu, '')
}

function renderExplorer() {
  const term = fold(search.value.trim())
  const shown = new Set()
  let count = 0
  for (const node of demoNodes) {
    const title = descriptions.get(node.id).title
    const row = navRows.get(node.id)
    row.querySelector('span:last-child').textContent = title
    row.title = title
    row.hidden = term && !fold(title + ' ' + node.path).includes(term)
    row.setAttribute('aria-current', node.id === selected ? 'true' : 'false')
    if (!row.hidden) {
      shown.add(node.group)
      count++
    }
  }
  for (const [id, group] of navGroups) group.hidden = !shown.has(id)
  $('#explorer-count').textContent = count
  noResults.hidden = count > 0
}

function setMobileView(view) {
  shell.dataset.mobileView = view
  $('#mobile-graph').setAttribute('aria-pressed', String(view === 'graph'))
  $('#mobile-document').setAttribute('aria-pressed', String(view === 'document'))
}

function setSidebar(open) {
  shell.classList.toggle('sidebar-open', open)
  $('#open-sidebar').setAttribute('aria-expanded', String(open))
}

function setTab(tab) {
  mode = tab
  for (const button of tabs) {
    const active = button.dataset.tab === mode
    button.setAttribute('aria-selected', String(active))
    button.tabIndex = active ? 0 : -1
    $('#' + button.getAttribute('aria-controls')).hidden = !active
  }
  $('#editor-toolbar').hidden = mode === 'history'
  $('#format-controls').hidden = mode !== 'document'
  $('#history-controls').hidden = mode !== 'document'
  if (mode === 'history') renderHistory()
}

function openNode(id, showDocument = true) {
  if (!byId.has(id)) return
  if (id !== selected) {
    selected = id
    activeVersion = undefined
    notice = ''
    const node = byId.get(id)
    const doc = editor.load(documents.get(id).markdown)
    descriptions.set(id, describe(node, doc))
    $('#document-path').textContent = node.path
    $('#document-path').title = node.path
    const type = $('#document-type')
    type.dataset.type = node.type
    type.innerHTML = icon(types[node.type].icon) + types[node.type].label
    $('#panel-document').scrollTop = 0
    renderExplorer()
    graph.render(descriptions, selected)
    renderStatus(doc)
    setTab('document')
    const target = new URL(location.href)
    target.hash = id
    if (target.href !== location.href) window.history.replaceState(null, '', target)
  } else if (showDocument) {
    setTab('document')
  }
  if (showDocument) setMobileView('document')
  setSidebar(false)
}

function setWorkspaceView(view, { nodeId, anchorId, recipeId } = {}) {
  if (nodeId) openNode(nodeId, view === 'graph')
  workspaceView = view
  shell.dataset.workspaceView = view
  for (const button of workspaceTabs) {
    const isCurrent = button.dataset.workspaceTab === view
    if (isCurrent) button.setAttribute('aria-current', 'page')
    else button.removeAttribute('aria-current')
  }
  $('.workspace-main').hidden = view !== 'graph'
  $('#anchor-workbench').hidden = view !== 'anchors'
  $('#composition-workbench').hidden = view !== 'compositions'
  if (view === 'anchors') workbenches.renderAnchors(selected, anchorId)
  if (view === 'compositions') workbenches.renderCompositions(selected, recipeId, anchorId)
}

function writeDocument(id) {
  try {
    persistDraft(id, documents.get(id).markdown)
    blocked.delete(id)
  } catch {
    blocked.add(id)
  }
}

function updateDraft(markdown, doc) {
  const state = documents.get(selected)
  state.markdown = markdown
  notice = ''
  writeDocument(selected)
  descriptions.set(selected, describe(byId.get(selected), doc))
  renderExplorer()
  graph.render(descriptions, selected)
  renderStatus(doc)
}

function renderStatus(doc) {
  const state = documents.get(selected)
  const dirty = state.markdown !== state.versions[0].markdown
  const status = $('#document-status')
  status.classList.toggle('dirty', dirty)
  status.classList.toggle('error', blocked.has(selected))
  status.textContent = blocked.has(selected)
    ? 'El navegador no pudo guardar los cambios'
    : notice || (dirty ? 'Borrador local · Sin versionar' : 'Versión ' + state.versions.length + ' · Guardado local')
  saveButton.disabled = saving || (!dirty && !blocked.has(selected))
  saveButton.querySelector('span:last-child').textContent = saving ? 'Guardando…' : 'Guardar versión'
  if (!doc) doc = readMarkdown(state.markdown)
  const count = doc.textBetween(0, doc.content.size, ' ').trim().split(/\s+/).filter(Boolean).length
  $('#word-count').textContent = count + (count === 1 ? ' palabra' : ' palabras')
}

async function saveVersion() {
  if (saving) return
  const id = selected
  const state = documents.get(id)
  const { markdown, versions } = state
  if (markdown === versions[0].markdown) {
    if (blocked.has(id)) writeDocument(id)
    notice = 'Versión al día'
    renderStatus()
    return
  }
  saving = true
  renderStatus()
  try {
    state.versions = await commitVersion(id, markdown, versions)
    if (selected === id) {
      activeVersion = state.versions[0].id
      notice = 'Versión guardada'
    }
  } catch {
    if (selected === id) notice = 'No se pudo crear la versión'
  } finally {
    saving = false
    renderStatus()
    if (mode === 'history') renderHistory()
  }
}

const dateFormat = new Intl.DateTimeFormat('es-CL', { dateStyle: 'medium', timeStyle: 'short' })

function renderHistory() {
  const panel = $('#panel-history')
  const state = documents.get(selected)
  const shown = state.versions.find(version => version.id === activeVersion) || state.versions[0]
  panel.innerHTML = '<div class="history-body"><h2>Historial de versiones</h2><p>Versiones guardadas en este navegador.</p><div class="version-list"></div><div class="version-preview"><div class="version-preview-heading"><strong></strong><button type="button" class="restore-button">Cargar como borrador</button></div><pre></pre></div></div>'
  const versionList = panel.querySelector('.version-list')
  state.versions.forEach((version, index) => {
    const row = document.createElement('button')
    row.type = 'button'
    row.className = 'version-row'
    row.setAttribute('aria-pressed', String(version.id === shown.id))
    row.innerHTML = icon('git-commit-horizontal') + '<span><strong></strong><small></small></span><code></code>'
    row.querySelector('strong').textContent = 'Versión ' + (state.versions.length - index) + (index === 0 ? ' · Actual' : '')
    row.querySelector('small').textContent = dateFormat.format(new Date(version.date))
    row.querySelector('code').textContent = version.id.slice(0, 8)
    row.addEventListener('click', () => {
      activeVersion = version.id
      renderHistory()
      panel.querySelectorAll('.version-row')[index]?.focus()
    })
    versionList.append(row)
  })
  panel.querySelector('.version-preview-heading strong').textContent = 'Markdown de la versión'
  panel.querySelector('pre').textContent = shown.markdown
  const restore = panel.querySelector('.restore-button')
  restore.disabled = shown.markdown === state.markdown
  restore.addEventListener('click', () => {
    const doc = editor.load(shown.markdown, true)
    updateDraft(shown.markdown, doc)
    notice = 'Versión cargada como borrador'
    renderStatus(doc)
    setTab('document')
    $('#tab-document').focus()
  })
}

search.addEventListener('input', renderExplorer)
for (const button of tabs) {
  button.addEventListener('click', () => setTab(button.dataset.tab))
  button.addEventListener('keydown', event => {
    const current = tabs.indexOf(button)
    const offset = { ArrowLeft: -1, ArrowRight: 1 }[event.key]
    if (!offset) return
    event.preventDefault()
    const next = tabs[(current + offset + tabs.length) % tabs.length]
    setTab(next.dataset.tab)
    next.focus()
  })
}
for (const button of workspaceTabs) {
  button.addEventListener('click', () => setWorkspaceView(button.dataset.workspaceTab))
}
saveButton.addEventListener('click', saveVersion)
$('#open-sidebar').addEventListener('click', () => setSidebar(!shell.classList.contains('sidebar-open')))
$('#mobile-graph').addEventListener('click', () => setMobileView('graph'))
$('#mobile-document').addEventListener('click', () => setMobileView('document'))
$('#close-link-dialog').addEventListener('click', () => linkDialog.close())
$('#insert-link').addEventListener('mousedown', event => event.preventDefault())
$('#insert-link').addEventListener('click', () => {
  const options = demoNodes.filter(node => node.id !== selected).map(node => {
    const option = document.createElement('button')
    option.type = 'button'
    option.className = 'link-option'
    option.innerHTML = icon('file-text') + '<span></span>' + icon('link-2')
    option.querySelector('span:nth-child(2)').textContent = descriptions.get(node.id).title
    option.addEventListener('click', () => {
      linkDialog.close()
      editor.insertLink(descriptions.get(node.id).title, relativeLink(byId.get(selected), node), mode)
    })
    return option
  })
  $('#link-options').replaceChildren(...options)
  linkDialog.showModal()
})
window.addEventListener('keydown', event => {
  if (event.key === 'Escape' && !linkDialog.open) setSidebar(false)
  if (!(event.ctrlKey || event.metaKey)) return
  if (event.key.toLowerCase() === 'k' && !linkDialog.open) {
    event.preventDefault()
    if (window.matchMedia('(max-width: 760px)').matches) setSidebar(true)
    search.focus()
  }
  if (event.key.toLowerCase() === 's') {
    event.preventDefault()
    if (workspaceView === 'graph') saveVersion()
  }
})
window.addEventListener('hashchange', () => {
  const id = location.hash.slice(1)
  if (byId.has(id)) setWorkspaceView(workspaceView, { nodeId: id })
})
openNode(byId.has(location.hash.slice(1)) ? location.hash.slice(1) : 'mapa', false)
setWorkspaceView('graph')
