// Who said a proposition and how it is known (docs/v2/principios.md,
// principle 6): `how` is "declared", "observed", "proposed" or "calculated"
// (as the bridge sends it, with or without a leading ':'), `by` the author
// or, for an observed one, "reading <file>:<line>". Answers the Spanish line
// the inspector and the document hover show, or null when `how` is unknown.
export function provenanceLabel({ how, by } = {}) {
  const kind = typeof how === 'string' ? how.replace(/^:/, '') : null
  const author = typeof by === 'string' && by.trim() !== '' ? by.trim() : null
  switch (kind) {
    case 'declared':
      return author ? `declarada por ${author}` : 'declarada (sin autor)'
    case 'observed':
      return author ? `observada (${author.replace(/^reading /, 'lectura ')})` : 'observada'
    case 'proposed':
      return author ? `propuesta por ${author}` : 'propuesta'
    case 'calculated':
      return 'calculada'
    default:
      return null
  }
}
