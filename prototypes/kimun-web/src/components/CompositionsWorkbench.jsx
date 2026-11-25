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
