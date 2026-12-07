import { useEffect, useState } from 'react'
import { repositoryApi } from '../../lib/api'
import type { Page, RepositoryInfo, RepositoryStatus } from '../../lib/types'

const metrics = [['Modules', '36'], ['Java files', '1,296'], ['Lines of code', '125K'], ['Dependencies', '98']]
export function Overview({ repository, navigate }: { repository?: RepositoryStatus; navigate: (page: Page) => void }) {
  const [details, setDetails] = useState<RepositoryInfo>()
  const demo = !repository
  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!repository?.id || !token) return
    void repositoryApi.get(repository.id, token).then(setDetails).catch(() => setDetails(undefined))
  }, [repository?.id])
  return <section className="page"><div className="page-heading"><div><p className="eyebrow">{demo ? 'DEMO DATA' : 'REPOSITORY'}</p><h1>{repository?.name ?? details?.name ?? 'payment-service'}</h1><p>{repository?.detectedTechnologies.join(' · ') ?? 'Java · Spring Boot · Maven'}{details ? ` · ${details.branch}` : ' · main'}</p></div><span className="status-pill"><i />{repository?.status ?? 'Demo ready'}</span></div>{demo && <p className="demo-note">Metrics, architecture and finding below are demo data because the current backend does not expose this dashboard contract.</p>}{!demo && details && <p className="mono muted">{details.url} · added {new Date(details.createdAt).toLocaleDateString()}</p>}<div className="metric-grid">{metrics.map(([label, value]) => <article className="metric-card" key={label}><span>{label}</span><strong>{value}</strong></article>)}</div><div className="two-column"><section className="panel"><h2>Architecture</h2><div className="architecture">{['Controller', 'Service', 'Repository', 'Database'].map((node, index) => <span key={node}>{node}{index < 3 && <b>↓</b>}</span>)}</div></section><section className="panel"><h2>Intelligence status</h2>{['AST analysis', 'Dependency graph', 'RAG index', 'Agent'].map((item) => <p className="check" key={item}>✓ {item}<span>READY</span></p>)}</section></div><section className="panel finding-preview"><div><p className="eyebrow">TOP FINDING · DEMO DATA</p><h2>Missing authorization</h2><p className="mono">PaymentController.java:42</p><ul className="evidence-tree"><li>PaymentController.java</li><li>PaymentService.java</li><li>SecurityConfig.java</li></ul></div><div className="status-ladder">{['Generated', 'Investigated', 'Evidence-backed', 'Approved', 'Modified', 'Verified'].map((item, index) => <span className={index < 3 ? 'done' : ''} key={item}>{item}</span>)}</div><button className="button secondary" onClick={() => navigate('findings')}>View findings</button></section></section>
}
