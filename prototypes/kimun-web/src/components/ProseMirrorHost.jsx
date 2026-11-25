import { forwardRef, useEffect, useImperativeHandle, useRef } from 'react'
import { mountEditor } from '../editor.js'

export const ProseMirrorHost = forwardRef(function ProseMirrorHost(
  { nodeId, markdown, onChange, onOpenLink },
  ref,
) {
  const editorRef = useRef(undefined)
  const loadedNodeRef = useRef(undefined)
  const markdownRef = useRef(markdown)
  const onChangeRef = useRef(onChange)
  const onOpenLinkRef = useRef(onOpenLink)

  markdownRef.current = markdown
  onChangeRef.current = onChange
  onOpenLinkRef.current = onOpenLink

  useImperativeHandle(ref, () => ({
    load(value, keepUndo) {
      return editorRef.current?.load(value, keepUndo)
    },
    insertLink(title, href, mode) {
      return editorRef.current?.insertLink(title, href, mode)
    },
  }), [])

  useEffect(() => {
    editorRef.current = mountEditor(
      (value, doc) => onChangeRef.current?.(value, doc),
      href => onOpenLinkRef.current?.(href),
    )
  }, [])

  useEffect(() => {
    if (!editorRef.current || loadedNodeRef.current === nodeId) return
    editorRef.current.load(markdownRef.current)
    loadedNodeRef.current = nodeId
  }, [nodeId])

  return <div id="document-editor"></div>
})
