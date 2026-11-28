import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { CodeBlock } from '@astryxdesign/core/CodeBlock'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import { RefLink } from './RefLink.jsx'
import { rowRef } from '../documents/documentModel.js'

// The canonical reference of a block origin: the backend's `ref`, else the
// one rebuilt from its JSON locator.
export function originRef(origin) {
  return origin ? rowRef({ ref: origin.ref, anchor: origin }) : null
}

// What a recipe produced (the text of `(preview)`) and, block by block, the
// anchor each block came from, as a RefLink (with its status). Shared by the
// catalog's compositions and the document view's «Qué lo generó».
// `onOpenOrigin(ref)`, when given, adds a «Ver anclaje» button to every block
// with an origin.
export function RecipeOrigins({ recipe, onOpenOrigin }) {
  if (!recipe) return null
  return (
    <VStack gap={3} data-testid="recipe-origins">
      <CodeBlock
        code={recipe.text}
        language="markdown"
        title={recipe.path}
        width="100%"
        size="sm"
        data-testid="composition-preview-text"
      />
      {recipe.blocks.length > 0 && (
        <VStack gap={2}>
          <Heading level={3}>Bloques con procedencia ({recipe.blocks.length})</Heading>
          {recipe.blocks.map(block => {
            const ref = originRef(block.origin)
            return (
              <Card key={block.id} padding={3} data-block-id={block.id}>
                <VStack gap={2}>
                  <HStack gap={2} vAlign="center" wrap="wrap">
                    <Badge label={block.id} variant="blue" />
                    {ref ? (
                      <>
                        <RefLink refId={ref} label={block.origin.path} />
                        {onOpenOrigin && (
                          <Button label="Ver anclaje" size="sm" variant="secondary" onClick={() => onOpenOrigin(ref)} />
                        )}
                      </>
                    ) : (
                      <Badge label="Sin origen" variant="neutral" />
                    )}
                  </HStack>
                  <CodeBlock code={block.text} language="plaintext" width="100%" size="sm" />
                </VStack>
              </Card>
            )
          })}
        </VStack>
      )}
    </VStack>
  )
}
