import { describe, expect, it } from 'vitest'
import { allows } from './business.ts'

describe('autorização de interface', () => {
  it('nega por padrão e não promove o papel pelo nome', () => {
    expect(allows(undefined, 'membership.read')).toBe(false)
    expect(allows(['context.read', 'pos.access'], 'membership.read')).toBe(false)
    expect(allows(['membership.read'], 'membership.read')).toBe(true)
  })
})
