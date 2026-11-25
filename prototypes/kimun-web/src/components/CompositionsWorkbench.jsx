import { useState } from 'react'

export function CompositionsWorkbench({ hidden, containerRef }) {
  return (
    <main
      id="composition-workbench"
      ref={containerRef}
      className="workbench"
      hidden={hidden}
      aria-labelledby="composition-heading"
    />
  )
}

function PreviewRecipe({ recipe, onOpenOrigin }) {
  const [selectedBlockId, setSelectedBlockId] = useState(recipe.blocks[0]?.id)

  return (
    <section className="workbench-panel composition-output">
      <header className="workbench-panel-header"><h2>Vista previa</h2><code>{recipe.path}</code></header>
      <div className="composition-sheet">
        <pre className="workbench-code" aria-label="Texto generado">{recipe.text}</pre>
        {recipe.blocks.length > 0 && (
          <section aria-label="Bloques de la receta" className="capture-card">
            <h3>Bloques</h3>
            {recipe.blocks.map(block => (
              <article key={block.id} data-block-id={block.id}
                className={'output-section' + (selectedBlockId === block.id ? ' is-selected' : '')}>
                <div className="output-section-heading">
                  <button type="button" className="workbench-action"
                    aria-pressed={selectedBlockId === block.id}
                    onClick={() => setSelectedBlockId(block.id)}>{block.id}</button>
                  {block.origin
                    ? <button type="button" className="inline-origin" onClick={() => onOpenOrigin(block.origin)}>
                        Ver anclaje
                      </button>
                    : <span className="workbench-note">Sin origen</span>}
                </div>
                {block.origin && <p className="workbench-note"><code>{block.origin.path}</code></p>}
                <pre className="workbench-code">{block.text}</pre>
              </article>
            ))}
          </section>
        )}
      </div>
    </section>
  )
}

export function BridgeCompositionsWorkbench({ recipes, onOpenOrigin }) {
  const [selectedPath, setSelectedPath] = useState(undefined)
  const recipe = recipes.find(item => item.path === selectedPath) ?? recipes[0]

  return (
    <main className="workbench" aria-labelledby="composition-heading">
      <header className="workbench-header"><h1 id="composition-heading">Composiciones</h1></header>
      <div className="workbench-grid composition-grid">
        <section className="workbench-panel">
          <header className="workbench-panel-header"><h2>Recetas</h2></header>
          <div className="workbench-panel-content workbench-rows">
            {recipes.length === 0 && <p>Este proyecto no tiene recetas.</p>}
            {recipes.map(item => (
              <button key={item.path} type="button" className="workbench-row"
                aria-pressed={item.path === recipe?.path}
                onClick={() => setSelectedPath(item.path)}>{item.path}</button>
            ))}
          </div>
        </section>
        {recipe && <PreviewRecipe key={recipe.path} recipe={recipe} onOpenOrigin={onOpenOrigin} />}
      </div>
    </main>
  )
}
