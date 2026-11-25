export function AnchorsWorkbench({ hidden, containerRef }) {
  return (
    <main
      id="anchor-workbench"
      ref={containerRef}
      className="workbench"
      hidden={hidden}
      aria-labelledby="anchor-heading"
    />
  )
}
