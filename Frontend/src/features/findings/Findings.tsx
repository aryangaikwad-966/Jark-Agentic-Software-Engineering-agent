import { useEffect, useState } from 'react'
import { demoFindings } from '../../demo/fixtures'
import { findingApi } from '../../lib/api'
import { filterFindings } from '../../lib/status'
import type { Finding, FindingSeverity } from '../../lib/types'

export function Findings({ repositoryId }: { repositoryId?: number }) {
  const [severity, setSeverity] = useState<FindingSeverity | 'ALL'>('ALL')
  const [module, setModule] = useState<string | null>(null)
  const [realFindings, setRealFindings] = useState<Finding[]>()
  const [error, setError] = useState<string>()
  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) return
    void findingApi.list(repositoryId, token).then((items) => setRealFindings(items.map((item) => ({
      id: String(item.id), severity: item.severity === 'CRITICAL' ? 'HIGH' : item.severity, title: item.title,
      location: `${item.filePath}${item.lineRange ? `:${item.lineRange}` : ''}`, module: item.issueType.toLowerCase(),
      evidence: ['Use the evidence API to inspect repository-backed evidence.'],
      status: item.validationStatus === 'CONFIRMED' ? 'Evidence-backed' : 'Investigated',
    })))).catch((reason: unknown) => setError(reason instanceof Error ? reason.message : 'Unable to load findings.'))
  }, [repositoryId])
  const isDemo = !repositoryId
  const findings = filterFindings(realFindings ?? (isDemo ? demoFindings : []), severity, module)
  return <section className="page"><div className="page-heading"><div><p className="eyebrow">{isDemo ? 'DEMO DATA' : 'REPOSITORY FINDINGS'}</p><h1>Findings</h1></div></div><div className="filter-row" aria-label="Finding filters">{(['ALL', 'HIGH', 'MEDIUM', 'LOW'] as const).map((item) => <button key={item} className={severity === item ? 'selected' : ''} aria-pressed={severity === item} onClick={() => setSeverity(item)}>{item[0] + item.slice(1).toLowerCase()}</button>)}{module && <button className="selected" onClick={() => setModule(null)}>module: {module} ×</button>}</div>{error && <p className="notice" role="alert">{error}</p>}{findings.length ? <div className="finding-list">{findings.map((finding) => <article className="finding-card" key={finding.id}><div><span className={`severity ${finding.severity.toLowerCase()}`}>{finding.severity}</span><h2>{finding.title}</h2><p className="mono">{finding.location}</p><button className="module-chip" onClick={() => setModule(finding.module)}>{finding.module}</button></div><ul className="evidence-tree">{finding.evidence.map((item) => <li key={item}>{item}</li>)}</ul><p className="ladder-label">Status: {finding.status}</p></article>)}</div> : <div className="empty-state"><h2>No findings match these filters.</h2><p>{isDemo ? 'Remove a filter or start an investigation.' : 'No confirmed findings are available for this repository yet.'}</p><button className="button secondary" onClick={() => { setSeverity('ALL'); setModule(null) }}>Remove filters</button></div>}</section>
}
