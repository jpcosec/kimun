import { EditorState } from 'prosemirror-state'
import { EditorView } from 'prosemirror-view'
import { baseKeymap, lift, toggleMark, wrapIn } from 'prosemirror-commands'
import { closeHistory, history, redo, undo } from 'prosemirror-history'
import { keymap } from 'prosemirror-keymap'
import { defaultMarkdownSerializer, schema } from 'prosemirror-markdown'
import { liftListItem, sinkListItem, splitListItem, wrapInList } from 'prosemirror-schema-list'
import { readMarkdown } from './model.js'

const { marks, nodes } = schema

function isIn(state, type) {
  for (let depth = state.selection.$from.depth; depth > 0; depth--) {
    if (state.selection.$from.node(depth).type === type) return true
  }
  return false
}

function markIsActive(state, mark) {
  const { empty, $from, from, to } = state.selection
  if (empty) return Boolean(mark.isInSet(state.storedMarks || $from.marks()))
  return state.doc.rangeHasMark(from, to, mark)
}

const formats = {
  bold: toggleMark(marks.strong),
  italic: toggleMark(marks.em),
  list: (state, dispatch) => isIn(state, nodes.bullet_list)
    ? liftListItem(nodes.list_item)(state, dispatch)
    : wrapInList(nodes.bullet_list)(state, dispatch),
  quote: (state, dispatch) => isIn(state, nodes.blockquote)
    ? lift(state, dispatch)
    : wrapIn(nodes.blockquote)(state, dispatch),
  undo,
  redo,
}

function editorState(doc) {
  return EditorState.create({
    doc,
    plugins: [
      history(),
      keymap({
        'Mod-z': undo,
        'Mod-Shift-z': redo,
        'Mod-y': redo,
        'Mod-b': formats.bold,
        'Mod-i': formats.italic,
        Enter: splitListItem(nodes.list_item),
        Tab: sinkListItem(nodes.list_item),
        'Shift-Tab': liftListItem(nodes.list_item),
      }),
      keymap(baseKeymap),
    ],
  })
}

export function mountEditor(onChange, openInternalLink) {
  const toolbar = [...document.querySelectorAll('[data-format]')]
  const source = document.querySelector('#markdown-editor')
  let selectionStarted = false
  const view = new EditorView(document.querySelector('#document-editor'), {
    state: editorState(readMarkdown('')),
    attributes: { role: 'textbox', 'aria-label': 'Contenido del documento', 'aria-multiline': 'true', spellcheck: 'true' },
    dispatchTransaction(transaction) {
      const state = view.state.apply(transaction)
      view.updateState(state)
      updateToolbar()
      if (transaction.docChanged) {
        const markdown = defaultMarkdownSerializer.serialize(state.doc)
        source.value = markdown
        onChange(markdown, state.doc)
      }
    },
    handleDOMEvents: {
      focus() {
        selectionStarted = true
        return false
      },
      click(_view, event) {
        const anchor = event.target.closest('a')
        if (!anchor) return false
        event.preventDefault()
        if (event.ctrlKey || event.metaKey) openInternalLink(anchor.getAttribute('href'))
        return true
      },
    },
  })

  function updateToolbar() {
    const state = view.state
    const active = {
      bold: markIsActive(state, marks.strong),
      italic: markIsActive(state, marks.em),
      list: isIn(state, nodes.bullet_list),
      quote: isIn(state, nodes.blockquote),
    }
    for (const control of toolbar) {
      const name = control.dataset.format
      control.disabled = !formats[name](state)
      if (name in active) control.setAttribute('aria-pressed', String(active[name]))
    }
  }

  for (const control of toolbar) {
    control.addEventListener('mousedown', event => event.preventDefault())
    control.addEventListener('click', () => {
      formats[control.dataset.format](view.state, view.dispatch)
      view.focus()
    })
  }

  function updateFromSource() {
    const doc = readMarkdown(source.value)
    view.updateState(editorState(doc))
    updateToolbar()
    onChange(source.value, doc)
  }
  source.addEventListener('input', updateFromSource)

  function load(markdown, keepUndo = false) {
    const doc = readMarkdown(markdown)
    const { state } = view
    const next = keepUndo
      ? state.apply(closeHistory(state.tr.replaceWith(0, state.doc.content.size, doc.content)))
      : editorState(doc)
    view.updateState(next)
    source.value = markdown
    source.setSelectionRange(markdown.length, markdown.length)
    selectionStarted = false
    updateToolbar()
    return doc
  }

  function insertLink(title, href, mode) {
    if (mode === 'markdown') {
      const { selectionStart, selectionEnd } = source
      const selectedText = source.value.slice(selectionStart, selectionEnd)
      const label = (selectedText || title).replace(/([\\\[\]])/g, '\\$1')
      const spacer = selectionStart === source.value.length && source.value.trim() ? '\n\n' : ''
      source.setRangeText(spacer + '[' + label + '](' + href + ')', selectionStart, selectionEnd, 'end')
      updateFromSource()
      source.focus()
      return
    }
    const { state } = view
    const { from, to, $from } = state.selection
    const mark = marks.link.create({ href })
    const transaction = state.tr
    if (!selectionStarted || !$from.parent.type.allowsMarkType(marks.link)) {
      transaction.insert(state.doc.content.size, nodes.paragraph.create(null, schema.text(title, [mark])))
    } else if (from !== to && state.doc.rangeHasMark(from, to, marks.link)) {
      transaction.removeMark(from, to, marks.link).addMark(from, to, mark)
    } else if (from !== to) {
      transaction.addMark(from, to, mark)
    } else {
      transaction.replaceSelectionWith(schema.text(title, [mark]), false)
    }
    view.dispatch(transaction.scrollIntoView())
    view.focus()
  }

  return { load, insertLink }
}
