import { useEffect, useState } from 'react'
import { findingApi, investigationApi, planApi, repositoryApi } from '../../lib/api'
import type { ApiFinding, EngineeringPlan, InvestigationSummary, Page, RepositoryInfo, RepositoryStatus } from '../../lib/types'

export function Overview({ repositoryId, repository, navigate }: { repositoryId?: number; repository?: RepositoryStatus; navigate: (page: Page) => void }) {
  const [details, setDetails] = useState<RepositoryInfo>()
  const [investigations, setInvestigations] = useState<InvestigationSummary[]>([])
  const [findings, setFindings] = useState<ApiFinding[]>([])
  const [plans, setPlans] = useState<EngineeringPlan[]>([])
  const [loadResult, setLoadResult] = useState<{ repositoryId: number; error?: string }>()
  const effectiveId = repository?.id ?? repositoryId
  const token = localStorage.getItem('jark.accessToken')
  const loading = Boolean(effectiveId && token && loadResult?.repositoryId !== effectiveId)
  const error = loadResult?.repositoryId === effectiveId
    ? loadResult?.error
    : effectiveId && !token ? 'Sign in to load repository data.' : undefined

  useEffect(() => {
    if (!effectiveId || !token) return
    let active = true
    void Promise.all([
      repositoryApi.get(effectiveId, token),
      investigationApi.list(effectiveId, token),
      findingApi.list(effectiveId, token),
      planApi.list(effectiveId, token),
    ]).then(([repositoryInfo, investigationItems, findingItems, planItems]) => {
      if (!active) return
      setDetails(repositoryInfo)
      setInvestigations([...investigationItems].sort((a, b) => Date.parse(b.startedAt) - Date.parse(a.startedAt)))
      setFindings(findingItems)
      setPlans(planItems)
      setLoadResult({ repositoryId: effectiveId })
    }).catch((reason: unknown) => {
      if (active) setLoadResult({ repositoryId: effectiveId, error: reason instanceof Error ? reason.message : 'Unable to load repository overview.' })
    })
    return () => { active = false }
  }, [effectiveId, token])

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
  const confirmedFindings = findings.filter((finding) => finding.validationStatus === 'CONFIRMED').length
  const approvalQueue = plans.filter((plan) => plan.status === 'PENDING_APPROVAL').length

  return <section className="page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">REPOSITORY</p>
        <h1>{name}</h1>
        <p>{technologies.length ? technologies.join(' · ') : 'Technologies not detected yet'}{details ? ` · ${details.branch}` : ''}</p>
      </div>
      <span className="status-pill"><i />{status}</span>
    </div>
    {error && <p className="notice" role="alert">{error}</p>}
    {details && <p className="mono muted">{details.url} · added {new Date(details.createdAt).toLocaleDateString()}</p>}
    {repository?.errorMessage && <p className="notice" role="alert">{repository.errorMessage}</p>}

    <div className="metric-grid">
      <article className="metric-card"><span>Investigations</span><strong>{loading ? '…' : error ? '—' : investigations.length}</strong></article>
      <article className="metric-card"><span>Confirmed findings</span><strong>{loading ? '…' : error ? '—' : confirmedFindings}</strong></article>
      <article className="metric-card"><span>Plans awaiting approval</span><strong>{loading ? '…' : error ? '—' : approvalQueue}</strong></article>
      <article className="metric-card"><span>Repository status</span><strong>{status}</strong></article>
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
          : <p className="muted">{loading ? 'Loading repository details…' : 'Repository details are unavailable.'}</p>}
      </section>
      <section className="panel">
        <h2>Recent investigations</h2>
        {loading ? <p className="muted">Loading investigations…</p> : error ? <p className="muted">Investigation data is unavailable.</p> : investigations.length
          ? investigations.slice(0, 4).map((item) => <p className="check" key={item.id}>{item.title}<span>{item.status}</span></p>)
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
