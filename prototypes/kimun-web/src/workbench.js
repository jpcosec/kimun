import { DOMSerializer } from 'prosemirror-model'
import { defaultMarkdownSerializer, schema } from 'prosemirror-markdown'
import { splitSourceLines, tokenizeClojure, tokenizeClojureLines } from './code/clojureHighlight.js'
import { icon } from './icons.js'
import { byId, readMarkdown, resolveLink } from './model.js'
import { anchoringRules, compositions, contexts, recipesUsing, resolveAnchor, resolveComposition, rulesById, sourceStructure } from './projections.js'

const statusNames = {
  anchored: 'Vigente',
  mutated: 'Cambió',
  ambiguous: 'Ambiguo',
  missing: 'Sin coincidencia',
}
const blockNames = { paragraph: 'Párrafo', bullet_list: 'Lista', ordered_list: 'Lista numerada', code_block: 'Bloque de código', code_range: 'Rango de código' }
const outputSource = { path: 'composicion.md' }
const serializer = DOMSerializer.fromSchema(schema)

function element(tag, className, content) {
  const result = document.createElement(tag)
  result.className = className
  if (content !== undefined) result.textContent = content
  return result
}

function appendCodeTokens(target, tokens) {
  if (!tokens.length) {
    target.textContent = ' '
    return
  }
  for (const token of tokens) {
    const span = element('span', 'code-token code-token--' + token.type, token.value)
    target.append(span)
  }
}

function statusBadge(status) {
  const badge = element('span', 'anchor-status', statusNames[status])
  badge.dataset.status = status
  return badge
}

function row(title, subtitle, badge) {
  const button = element('button', 'workbench-row')
  button.type = 'button'
  const text = element('span', 'workbench-row-text')
  text.append(element('strong', '', title), element('small', '', subtitle))
  button.append(text)
  if (badge) button.append(badge)
  return button
}

function lineRange(block) {
  return block.start + 1 === block.end
    ? 'Línea ' + block.end
    : 'Líneas ' + (block.start + 1) + '–' + block.end
}

// Keep internal links navigable from the root of a generated document.
function projectLinks(node, source) {
  const marks = node.marks.map(mark => {
    if (mark.type.name !== 'link') return mark
    const linked = resolveLink(source, mark.attrs.href)
    return linked ? mark.type.create({ ...mark.attrs, href: byId.get(linked).path }) : mark
  })
  if (node.isText || node.isLeaf) return node.mark(marks)
  const children = []
  node.forEach(child => children.push(projectLinks(child, source)))
  return node.type.create(node.attrs, children, marks)
}

export function mountWorkbenches({ documents, getDocuments, editSource, viewSource, viewComposition, onAnchorSelect, onRecipeSelect }) {
  const currentDocuments = () => getDocuments ? getDocuments() : documents
  const anchor = document.querySelector('#anchor-workbench')
  const composition = document.querySelector('#composition-workbench')
  let sourceId
  let activeAnchor
  let activeRecipe
  let recipeSource
  let activeBlock
  let currentContext = ''
  let showMarkdown = false

  function renderAnchors(nodeId, anchorId) {
    if (nodeId !== sourceId) activeAnchor = undefined
    sourceId = nodeId
    const source = byId.get(nodeId)
    const markdown = currentDocuments().get(nodeId).markdown
    const isCodeSource = source.path.endsWith('.clj')
    const structure = isCodeSource
      ? { lines: splitSourceLines(markdown), blocks: [] }
      : sourceStructure(markdown)
    const codeLines = isCodeSource ? tokenizeClojureLines(markdown) : undefined
    const resolved = anchoringRules.filter(rule => rule.node === nodeId).map(rule => resolveAnchor(structure, rule))
    const initial = resolved.find(item => item.rule.id === (anchorId || activeAnchor)) || resolved[0]
    anchor.innerHTML = `
      <header class="workbench-header">
        <div class="workbench-heading"><span class="workbench-symbol">${icon('anchor')}</span>
          <div><h1 id="anchor-heading">Anchorings</h1><p>Fragmentos de la fuente que Kimun captura para el grafo.</p></div>
        </div>
        <button class="workbench-action" type="button" data-edit-source>${icon('file-text')} Editar fuente</button>
      </header>
      <div class="workbench-grid anchor-grid">
        <section class="workbench-panel anchor-source" aria-labelledby="anchor-source-title">
          <header class="workbench-panel-header"><h2 id="anchor-source-title">Fuente ${isCodeSource ? 'Clojure' : 'Markdown'}</h2><code data-source-path></code></header>
          <div class="source-lines" aria-label="${isCodeSource ? 'Clojure' : 'Markdown'} con anclajes resaltados" tabindex="0"></div>
        </section>
        <section class="workbench-panel workbench-details" aria-labelledby="anchor-index-title">
          <header class="workbench-panel-header"><h2 id="anchor-index-title">Anclajes del documento</h2><span data-anchor-count></span></header>
          <div class="workbench-panel-content"><div class="workbench-rows" data-anchor-list></div><div data-capture aria-live="polite"></div></div>
        </section>
      </div>
    `
    anchor.querySelector('[data-source-path]').textContent = source.path
    anchor.querySelector('[data-anchor-count]').textContent = resolved.length
    anchor.querySelector('[data-edit-source]').addEventListener('click', () => editSource(nodeId))
    const index = anchor.querySelector('[data-anchor-list]')
    const code = anchor.querySelector('.source-lines')
    const detail = anchor.querySelector('[data-capture]')
    if (!initial) index.append(element('p', 'workbench-note', 'Este documento no tiene selectores de demo.'))
    const rows = new Map()

    function select(item, scroll) {
      const previousAnchor = activeAnchor
      activeAnchor = item?.rule.id
      if (activeAnchor !== previousAnchor) onAnchorSelect?.(activeAnchor)
      for (const [id, button] of rows) button.setAttribute('aria-pressed', String(id === activeAnchor))
      const firstByLine = new Map()
      for (const other of resolved) {
        for (const candidate of other.candidates) {
          for (let n = candidate.start; n < candidate.end; n++) {
            if (!firstByLine.has(n) || other === item) firstByLine.set(n, other)
          }
        }
      }
      const lines = structure.lines.map((text, n) => {
        const anchored = firstByLine.get(n)
        const line = anchored ? element('button', 'source-line is-anchored') : element('div', 'source-line')
        if (anchored) {
          line.type = 'button'
          line.dataset.status = anchored.status
          if (anchored === item) line.classList.add('is-selected')
          line.setAttribute('aria-label', 'Línea ' + (n + 1) + ' · ' + anchored.rule.label)
          line.addEventListener('click', () => {
            select(anchored, false)
            rows.get(anchored.rule.id)?.focus({ preventScroll: true })
          })
        }
        const number = element('span', 'line-number', n + 1)
        number.setAttribute('aria-hidden', 'true')
        const codeLine = element('code', 'line-code')
        if (codeLines) appendCodeTokens(codeLine, codeLines[n]?.tokens ?? [])
        else codeLine.textContent = text || ' '
        line.append(number, codeLine)
        return line
      })
      const previousScroll = code.scrollTop
      code.replaceChildren(...lines)
      code.scrollTop = previousScroll
      if (scroll && item?.candidates[0]) {
        code.scrollTop = Math.max(0, lines[item.candidates[0].start].offsetTop - 54)
      }
      if (!item) return

      const { rule, candidates, reference, status } = item
      detail.replaceChildren()
      const selector = element('section', 'capture-card')
      const path = rule.path.map(part => JSON.stringify(part)).join(' ')
      const occurrence = rule.occurrence ? ' :occurrence ' + rule.occurrence : ''
      selector.append(
        element('h3', '', 'Selector'),
        element('pre', 'workbench-code', rule.lines
          ? '{:lines [' + rule.lines[0] + ' ' + rule.lines[1] + ']}'
          : '{:heading-path [' + path + ']\n :block :' + rule.block + occurrence + '}'),
      )
      const capture = element('section', 'capture-card')
      const summary = element('div', 'capture-heading')
      summary.append(element('h3', '', 'Captura'), statusBadge(status))
      capture.append(summary)
      if (candidates.length === 1) {
        const [value] = candidates
        capture.append(element('p', 'workbench-note', lineRange(value)), element('pre', 'workbench-code capture-value', value.markdown))
      } else {
        const message = candidates.length
          ? 'El selector coincide con ' + candidates.length + ' fragmentos en ' + candidates.map(lineRange).join(', ') + '.'
          : 'El selector no encontró su fragmento en el borrador actual.'
        capture.append(element('p', 'workbench-note', message))
      }
      if (status !== 'anchored' && reference) {
        const before = element('details', 'capture-reference')
        before.append(element('summary', '', 'Captura de referencia'), element('pre', 'workbench-code', reference.markdown))
        capture.append(before)
      }
      const used = recipesUsing(rule.id)
      const uses = element('section', 'capture-card')
      uses.append(element('h3', '', 'Composiciones que lo usan'))
      if (!used.length) uses.append(element('p', 'workbench-note', 'Este fragmento aún no se usa en una composición de demo.'))
      for (const recipe of used) {
        const link = row(recipe.title, contexts[recipe.context])
        link.addEventListener('click', () => viewComposition(recipe.id, rule.id))
        uses.append(link)
      }
      detail.append(selector, capture, uses)
    }

    for (const item of resolved) {
      const button = row(item.rule.label, blockNames[item.rule.block], statusBadge(item.status))
      button.addEventListener('click', () => select(item, true))
      rows.set(item.rule.id, button)
      index.append(button)
    }
    select(initial, Boolean(anchorId))
  }

  function renderCompositions(nodeId, requestedRecipe, anchorId) {
    if (requestedRecipe) {
      const target = compositions.find(recipe => recipe.id === requestedRecipe)
      if (target && currentContext && target.context !== currentContext) currentContext = target.context
    }
    const available = compositions.filter(recipe => !currentContext || recipe.context === currentContext)
    const current = available.find(item => item.id === activeRecipe)
    const relevant = available.find(item => item.blocks.some(block => rulesById.get(block.anchor).node === nodeId))
    const recipe = available.find(item => item.id === requestedRecipe) ||
      (recipeSource === nodeId ? current || relevant : relevant || current) || available[0]
    recipeSource = nodeId
    const previousRecipe = activeRecipe
    activeBlock = anchorId || (activeRecipe === recipe.id && activeBlock) || recipe.blocks[0].anchor
    activeRecipe = recipe.id
    if (activeRecipe !== previousRecipe) onRecipeSelect?.(activeRecipe)

    const sections = resolveComposition(recipe, currentDocuments()).map(section => {
      const isCode = Boolean(section.rule.lines)
      const content = !isCode && section.candidates.length === 1
        ? projectLinks(readMarkdown(section.candidates[0].markdown), byId.get(section.rule.node))
        : null
      return { ...section, content, isCode, available: isCode ? section.candidates.length === 1 : Boolean(content) }
    })
    const renderedCount = sections.filter(section => section.available).length
    composition.innerHTML = `
      <header class="workbench-header">
        <div class="workbench-heading"><span class="workbench-symbol">${icon('layers')}</span>
          <div><h1 id="composition-heading">Composiciones</h1><p>Documentos generados a partir de fragmentos anclados.</p></div>
        </div>
        <label class="context-filter">Contexto <select aria-label="Contexto de composiciones"></select></label>
      </header>
      <div class="workbench-grid composition-grid">
        <section class="workbench-panel workbench-details" aria-labelledby="composition-recipes-title">
          <header class="workbench-panel-header"><h2 id="composition-recipes-title">Recetas</h2><span data-recipe-count></span></header>
          <div class="workbench-panel-content">
            <div class="workbench-rows" data-recipe-list></div>
            <section class="capture-card recipe-blocks" aria-labelledby="recipe-blocks-heading">
              <h3 id="recipe-blocks-heading">Bloques de la receta</h3>
              <div class="workbench-rows" data-block-list></div>
              <div data-block-detail></div>
            </section>
          </div>
        </section>
        <section class="workbench-panel composition-output" aria-labelledby="composition-preview-title">
          <header class="workbench-panel-header">
            <div><h2 id="composition-preview-title">Vista previa</h2><span class="preview-status" data-preview-status></span></div>
            <button class="workbench-action" type="button" aria-pressed="false" data-show-markdown>${icon('code')} Markdown</button>
          </header>
          <div class="composition-sheet"></div><pre class="workbench-code composition-markdown" hidden></pre>
        </section>
      </div>
    `
    const chooseContext = composition.querySelector('select')
    for (const [value, name] of [['', 'Todos'], ...Object.entries(contexts)]) {
      const option = new Option(name, value, false, value === currentContext)
      chooseContext.add(option)
    }
    chooseContext.addEventListener('change', () => {
      currentContext = chooseContext.value
      renderCompositions(nodeId)
      composition.querySelector('select').focus()
    })
    composition.querySelector('[data-recipe-count]').textContent = available.length
    const recipeList = composition.querySelector('[data-recipe-list]')
    for (const item of available) {
      const button = row(item.title, contexts[item.context])
      button.setAttribute('aria-pressed', String(item === recipe))
      button.dataset.recipe = item.id
      button.addEventListener('click', () => {
        renderCompositions(nodeId, item.id)
        composition.querySelector('[data-recipe= + item.id + ]')?.focus()
      })
      recipeList.append(button)
    }
    composition.querySelector('[data-preview-status]').textContent = renderedCount < sections.length
      ? 'Vista parcial · ' + renderedCount + ' de ' + sections.length + ' bloques disponibles'
      : renderedCount + ' bloques generados'
    const sheet = composition.querySelector('.composition-sheet')
    const markdown = composition.querySelector('.composition-markdown')
    const toggle = composition.querySelector('[data-show-markdown]')
    const blockIndex = composition.querySelector('[data-block-list]')
    const blockDetail = composition.querySelector('[data-block-detail]')
    const views = new Map()
    const output = sections.filter(section => section.available).map(section =>
      '## ' + section.title + '\n\n' + (section.isCode
        ? '```clojure\n' + section.candidates[0].markdown + '\n```'
        : defaultMarkdownSerializer.serialize(section.content)))
    markdown.textContent = ['# ' + recipe.title, ...output].join('\n\n')
    sheet.append(element('h2', '', recipe.title))
    for (const section of sections) {
      const source = byId.get(section.rule.node)
      const button = row(section.title, source.path, statusBadge(section.status))
      const frame = element('section', 'output-section')
      const heading = element('header', 'output-section-heading')
      heading.append(element('h3', '', section.title))
      const from = element('button', 'inline-origin', 'Ver anclaje')
      from.type = 'button'
      from.setAttribute('aria-label', 'Ver anclaje de ' + section.title)
      from.addEventListener('click', () => viewSource(source.id, section.anchor))
      heading.append(from)
      frame.append(heading)
      const body = element('div', 'projection-content')
      if (section.isCode && section.available) {
        const preview = element('pre', 'workbench-code code-preview')
        appendCodeTokens(preview, section.candidates[0].markdown ? tokenizeClojure(section.candidates[0].markdown) : [])
        body.append(preview)
      } else if (section.content) {
        body.append(serializer.serializeFragment(section.content.content))
        body.addEventListener('click', event => {
          const link = event.target.closest('a')
          if (!link) return
          const target = resolveLink(outputSource, link.getAttribute('href'))
          if (target) {
            event.preventDefault()
            editSource(target)
          }
        })
      } else {
        body.append(element('p', 'workbench-note', statusNames[section.status] + ' en ' + source.path + '.'))
      }
      frame.append(body)
      views.set(section.anchor, { button, frame })
      button.addEventListener('click', () => selectBlock(section.anchor, true))
      blockIndex.append(button)
      sheet.append(frame)
    }

    function selectBlock(id, scroll = false) {
      const previousBlock = activeBlock
      activeBlock = id
      if (activeBlock !== previousBlock) onAnchorSelect?.(activeBlock)
      for (const [key, view] of views) {
        view.button.setAttribute('aria-pressed', String(key === id))
        view.frame.classList.toggle('is-selected', key === id)
      }
      const section = sections.find(item => item.anchor === id)
      const source = byId.get(section.rule.node)
      const origin = element('button', 'workbench-action origin-action')
      origin.type = 'button'
      origin.innerHTML = icon('anchor') + 'Abrir anclaje en la fuente'
      origin.addEventListener('click', () => viewSource(source.id, id))
      blockDetail.replaceChildren(origin)
      if (scroll && !showMarkdown) views.get(id).frame.scrollIntoView({ block: 'nearest' })
    }

    function setOutput() {
      toggle.setAttribute('aria-pressed', String(showMarkdown))
      sheet.hidden = showMarkdown
      markdown.hidden = !showMarkdown
    }
    toggle.addEventListener('click', () => {
      showMarkdown = !showMarkdown
      setOutput()
    })
    selectBlock(activeBlock)
    setOutput()
  }

  return { renderAnchors, renderCompositions }
}
