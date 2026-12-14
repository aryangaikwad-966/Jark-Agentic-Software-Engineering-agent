import { useEffect, useState } from 'react'
import { investigationApi } from '../../lib/api'
import type { InvestigationSummary, Page } from '../../lib/types'

export function History({ repositoryId, navigate }: { repositoryId?: number; navigate: (page: Page) => void }) {
  const [investigations, setInvestigations] = useState<InvestigationSummary[]>()
  const [message, setMessage] = useState<string>()
  const token = localStorage.getItem('jark.accessToken')
  const loading = investigations === undefined && !message

  useEffect(() => {
    if (!repositoryId || !token) return
    void investigationApi.list(repositoryId, token)
      .then(setInvestigations)
      .catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load investigation history.'))
  }, [repositoryId, token])

  return <section className="page">
    <div className="page-heading">
      <div><p className="eyebrow">HISTORY</p><h1>Investigation history</h1><p>Every persisted investigation for the connected repository.</p></div>
    </div>
    {message && <p className="notice" role="alert">{message}</p>}
    {!repositoryId ? <div className="empty-state"><h2>Connect a repository to view history.</h2></div>
      : loading ? <p className="muted">Loading…</p>
      : investigations && investigations.length ? (
        <div className="finding-list">
          {investigations.map((item) => (
            <article className="finding-card" key={item.id}>
              <div>
                <p className="eyebrow">{item.status}</p>
                <h2>{item.title}</h2>
                <p className="mono">started {new Date(item.startedAt).toLocaleString()}{item.completedAt ? ` · completed ${new Date(item.completedAt).toLocaleString()}` : ''}</p>
              </div>
              <div className="actions">
                <button className="button secondary" onClick={() => navigate('reports')}>Report</button>
                <button className="button secondary" onClick={() => navigate('investigate')}>Open</button>
              </div>
            </article>
          ))}
        </div>
      ) : <div className="empty-state"><h2>No investigations yet.</h2><p>Start an investigation from the Investigate page.</p></div>}
  </section>
}
