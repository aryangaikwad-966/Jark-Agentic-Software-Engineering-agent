import type { Finding, FindingSeverity } from './types'

export function filterFindings(findings: Finding[], severity: FindingSeverity | 'ALL', module: string | null) {
  return findings.filter((finding) =>
    (severity === 'ALL' || finding.severity === severity) && (!module || finding.module === module),
  )
}
