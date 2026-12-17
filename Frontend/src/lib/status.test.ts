import { describe, expect, it } from 'vitest'
import { filterFindings } from './status'
import type { Finding } from './types'

const findings: Finding[] = [
  { id: 'f1', severity: 'HIGH', title: 'Missing authorization', location: 'PaymentController.java:42', module: 'payments', evidence: [], status: 'Evidence-backed' },
  { id: 'f2', severity: 'MEDIUM', title: 'Transaction boundary unclear', location: 'RefundService.java:88', module: 'refunds', evidence: [], status: 'Investigated' },
]

describe('filterFindings', () => {
  it('combines severity and module filters', () => {
    expect(filterFindings(findings, 'HIGH', 'payments')).toHaveLength(1)
    expect(filterFindings(findings, 'HIGH', 'refunds')).toEqual([])
  })

  it('returns all findings when no filters are applied', () => {
    expect(filterFindings(findings, 'ALL', null)).toHaveLength(findings.length)
  })
})
