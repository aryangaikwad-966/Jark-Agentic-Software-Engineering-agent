import { useEffect, useState } from 'react'
import { investigationApi, repositoryApi } from '../../lib/api'
import type { InvestigationSummary, Page, RepositoryInfo, RepositoryStatus } from '../../lib/types'

export function Overview({ repositoryId, repository, navigate }: { repositoryId?: number; repository?: RepositoryStatus; navigate: (page: Page) => void }) {
  const [details, setDetails] = useState<RepositoryInfo>()
  const [investigations, setInvestigations] = useState<InvestigationSummary[]>([])
  const effectiveId = repository?.id ?? repositoryId

  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!effectiveId || !token) return
    void repositoryApi.get(effectiveId, token).then(setDetails).catch(() => setDetails(undefined))
    void investigationApi.list(effectiveId, token).then(setInvestigations).catch(() => setInvestigations([]))
  }, [effectiveId])

  if (!effectiveId) {
    return <section className="page">
      <div className="empty-state">
        <h2>No repository connected</h2>
        <p>Connect a repository to see its overview, investigations and findings.</p>
        <button className="button primary" onClick={() => navigate('connect')}>Connect a repository</button>
      </div>
    </section>
  }

  const name = repository?.name ?? details?.name ?? `Repository ${effectiveId}`
  const status = repository?.status ?? details?.status ?? 'UNKNOWN'
  const technologies = repository?.detectedTechnologies ?? []
  const latestInvestigation = investigations[0]

  return <section className="page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">REPOSITORY</p>
        <h1>{name}</h1>
        <p>{technologies.length ? technologies.join(' · ') : 'Technologies not detected yet'}{details ? ` · ${details.branch}` : ''}</p>
      </div>
      <span className="status-pill"><i />{status}</span>
    </div>
    {details && <p className="mono muted">{details.url} · added {new Date(details.createdAt).toLocaleDateString()}</p>}
    {repository?.errorMessage && <p className="notice" role="alert">{repository.errorMessage}</p>}

    <div className="metric-grid">
      <article className="metric-card"><span>Investigations</span><strong>{investigations.length}</strong></article>
      <article className="metric-card"><span>Latest investigation</span><strong>{latestInvestigation ? latestInvestigation.status : 'None'}</strong></article>
      <article className="metric-card"><span>Repository status</span><strong>{status}</strong></article>
      <article className="metric-card"><span>Branch</span><strong>{details?.branch ?? '—'}</strong></article>
    </div>

    <div className="two-column">
      <section className="panel">
        <h2>Repository details</h2>
        {details
          ? <dl className="mono muted">
              <p>URL: {details.url}</p>
              <p>Branch: {details.branch}</p>
              <p>Created: {new Date(details.createdAt).toLocaleString()}</p>
              <p>Updated: {new Date(details.updatedAt).toLocaleString()}</p>
            </dl>
          : <p className="muted">Repository details are unavailable.</p>}
      </section>
      <section className="panel">
        <h2>Recent investigations</h2>
        {latestInvestigation
          ? <p className="check">{latestInvestigation.title}<span>{latestInvestigation.status}</span></p>
          : <p className="muted">No investigations have been run for this repository yet.</p>}
      </section>
    </div>

    <section className="panel">
      <h2>Next steps</h2>
      <div className="actions">
        <button className="button primary" onClick={() => navigate('investigate')}>Start an investigation</button>
        <button className="button secondary" onClick={() => navigate('findings')}>View findings</button>
        <button className="button secondary" onClick={() => navigate('plans')}>View plans</button>
      </div>
    </section>
  </section>
}
