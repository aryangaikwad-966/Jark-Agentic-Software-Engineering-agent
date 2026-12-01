import { describe, expect, it } from 'vitest'
import { demoFindings } from '../demo/fixtures'
import { filterFindings } from './status'

describe('filterFindings', () => {
  it('combines severity and module filters', () => {
    expect(filterFindings(demoFindings, 'HIGH', 'payments')).toHaveLength(1)
    expect(filterFindings(demoFindings, 'HIGH', 'refunds')).toEqual([])
  })

  it('returns all findings when no filters are applied', () => {
    expect(filterFindings(demoFindings, 'ALL', null)).toHaveLength(demoFindings.length)
  })
})
