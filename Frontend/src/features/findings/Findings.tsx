import { useEffect, useState } from 'react'
import { findingApi } from '../../lib/api'
import { filterFindings } from '../../lib/status'
import type { EvidenceItem, Finding, FindingSeverity } from '../../lib/types'

interface FindingWithEvidence extends Finding {
  evidenceItems?: EvidenceItem[]
  evidenceLoading?: boolean
}

export function Findings({ repositoryId }: { repositoryId?: number }) {
  const [severity, setSeverity] = useState<FindingSeverity | 'ALL'>('ALL')
  const [module, setModule] = useState<string | null>(null)
  const [realFindings, setRealFindings] = useState<FindingWithEvidence[]>()
  const [error, setError] = useState<string>()
  const token = localStorage.getItem('jark.accessToken')

  useEffect(() => {
    if (!repositoryId || !token) return
    void findingApi.list(repositoryId, token).then((items) => setRealFindings(items.map((item) => ({
      id: String(item.id),
      severity: item.severity === 'CRITICAL' ? 'HIGH' : item.severity,
      title: item.title,
      location: `${item.filePath}${item.lineRange ? `:${item.lineRange}` : ''}`, module: item.issueType.toLowerCase(),
      evidence: [],
      status: item.validationStatus === 'CONFIRMED'
        ? 'Evidence-backed'
        : item.validationStatus === 'PENDING_VALIDATION'
          ? 'Generated'
          : 'Investigated',
    })))).catch((reason: unknown) => setError(reason instanceof Error ? reason.message : 'Unable to load findings.'))
  }, [repositoryId, token])

  const loadEvidence = async (finding: FindingWithEvidence) => {
    if (finding.evidenceItems || finding.evidenceLoading || !repositoryId || !token) return
    setRealFindings((current) => current?.map((item) => item.id === finding.id ? { ...item, evidenceLoading: true } : item))
    try {
      const items = await findingApi.evidence(repositoryId, Number(finding.id), token)
      setRealFindings((current) => current?.map((item) => item.id === finding.id ? { ...item, evidenceItems: items, evidenceLoading: false } : item))
    } catch {
      setRealFindings((current) => current?.map((item) => item.id === finding.id ? { ...item, evidenceLoading: false } : item))
    }
  }

  const hasRepository = Boolean(repositoryId)
  const findings = filterFindings(realFindings ?? [], severity, module)
  return <section className="page">
    <div className="page-heading"><div><p className="eyebrow">{hasRepository ? 'REPOSITORY FINDINGS' : 'FINDINGS'}</p><h1>Findings</h1></div></div>
    <div className="filter-row" aria-label="Finding filters">{(['ALL', 'HIGH', 'MEDIUM', 'LOW'] as const).map((item) => <button key={item} className={severity === item ? 'selected' : ''} aria-pressed={severity === item} onClick={() => setSeverity(item)}>{item[0] + item.slice(1).toLowerCase()}</button>)}{module && <button className="selected" onClick={() => setModule(null)}>module: {module} ×</button>}</div>
    {error && <p className="notice" role="alert">{error}</p>}
    {findings.length ? <div className="finding-list">{findings.map((finding) => {
      const real = finding as FindingWithEvidence
      return <article className="finding-card" key={finding.id}>
        <div>
          <span className={`severity ${finding.severity.toLowerCase()}`}>{finding.severity}</span>
          <h2>{finding.title}</h2>
          <p className="mono">{finding.location}</p>
          <button className="module-chip" onClick={() => setModule(finding.module)}>{finding.module}</button>
        </div>
        {real.evidenceItems ? (
          <ul className="evidence-tree">
            {real.evidenceItems.map((item) => (
              <li key={item.id}>
                <span className="muted">[{item.type ?? item.source ?? 'evidence'}{item.filePath ? ` · ${item.filePath}${item.lineRange ? `:${item.lineRange}` : ''}` : ''}]</span>{' '}
                {item.content?.slice(0, 200)}
              </li>
            ))}
          </ul>
        ) : real.evidence.length > 0 ? (
          <ul className="evidence-tree">{finding.evidence.map((item) => <li key={item}>{item}</li>)}</ul>
        ) : repositoryId ? (
          <button className="button secondary" onClick={() => loadEvidence(real)}>
            {real.evidenceLoading ? 'Loading evidence…' : 'Load evidence'}
          </button>
        ) : null}
        <p className="ladder-label">Status: {finding.status}</p>
      </article>
    })}</div> : <div className="empty-state"><h2>No findings match these filters.</h2><p>{hasRepository ? 'No confirmed findings are available for this repository yet.' : 'Connect a repository to see its findings.'}</p><button className="button secondary" onClick={() => { setSeverity('ALL'); setModule(null) }}>Remove filters</button></div>}
  </section>
}
