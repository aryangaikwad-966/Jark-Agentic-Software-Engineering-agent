import { useState } from 'react'
import { demoFindings } from '../../demo/fixtures'
import { filterFindings } from '../../lib/status'
import type { FindingSeverity } from '../../lib/types'

export function Findings() {
  const [severity, setSeverity] = useState<FindingSeverity | 'ALL'>('ALL')
  const [module, setModule] = useState<string | null>(null)
  const findings = filterFindings(demoFindings, severity, module)
  return <section className="page"><div className="page-heading"><div><p className="eyebrow">DEMO DATA</p><h1>Findings</h1></div></div><div className="filter-row" aria-label="Finding filters">{(['ALL', 'HIGH', 'MEDIUM', 'LOW'] as const).map((item) => <button key={item} className={severity === item ? 'selected' : ''} aria-pressed={severity === item} onClick={() => setSeverity(item)}>{item[0] + item.slice(1).toLowerCase()}</button>)}{module && <button className="selected" onClick={() => setModule(null)}>module: {module} ×</button>}</div>{findings.length ? <div className="finding-list">{findings.map((finding) => <article className="finding-card" key={finding.id}><div><span className={`severity ${finding.severity.toLowerCase()}`}>{finding.severity}</span><h2>{finding.title}</h2><p className="mono">{finding.location}</p><button className="module-chip" onClick={() => setModule(finding.module)}>{finding.module}</button></div><ul className="evidence-tree">{finding.evidence.map((item) => <li key={item}>{item}</li>)}</ul><p className="ladder-label">Status: {finding.status}</p></article>)}</div> : <div className="empty-state"><h2>No findings match these filters.</h2><button className="button secondary" onClick={() => { setSeverity('ALL'); setModule(null) }}>Remove filters</button></div>}</section>
}
