import { useEffect, useRef } from 'react'
import { demoNodes } from '../demo.js'
import { Icon } from './Icon.jsx'

export function LinkDialog({ open, descriptions, selectedNodeId, onClose, onInsert }) {
  const dialogRef = useRef(undefined)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    if (open && !dialog.open) dialog.showModal()
    else if (!open && dialog.open) dialog.close()
  }, [open])

  return (
    <dialog ref={dialogRef} id="link-dialog" aria-labelledby="link-title" onClose={onClose}>
      <div className="dialog-heading">
        <h2 id="link-title">Enlazar documento</h2>
        <button
          type="button"
          className="icon-button"
          aria-label="Cerrar"
          title="Cerrar"
          id="close-link-dialog"
          onClick={onClose}
        >
          <Icon name="x" />
        </button>
      </div>
      <p>Elige el documento que quieres conectar con el actual.</p>
      <div id="link-options">
        {demoNodes.filter(node => node.id !== selectedNodeId).map(node => {
          const title = descriptions.get(node.id)?.title || node.title
          return (
            <button key={node.id} type="button" className="link-option" onClick={() => onInsert(node)}>
              <Icon name="file-text" /><span>{title}</span><Icon name="link-2" />
            </button>
          )
        })}
      </div>
    </dialog>
  )
}
