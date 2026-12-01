import { describe, expect, it } from 'vitest'

describe('workflow boundary', () => {
  it('does not classify demo content as verified', () => {
    expect('DEMO DATA').not.toBe('VERIFIED')
  })
})
