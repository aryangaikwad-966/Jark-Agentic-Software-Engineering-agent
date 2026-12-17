import { useEffect, useState } from 'react'
import { findingApi, planApi } from '../../lib/api'
import { filterFindings } from '../../lib/status'
import type { EvidenceItem, Finding, FindingSeverity, Page } from '../../lib/types'

interface FindingWithEvidence extends Finding {
  evidenceItems?: EvidenceItem[]
  evidenceLoading?: boolean
  evidenceError?: string
}

export function Findings({ repositoryId, navigate }: { repositoryId?: number; navigate: (page: Page) => void }) {
  const [severity, setSeverity] = useState<FindingSeverity | 'ALL'>('ALL')
  const [module, setModule] = useState<string | null>(null)
  const [realFindings, setRealFindings] = useState<FindingWithEvidence[]>()
  const [loadingFindings, setLoadingFindings] = useState(true)
  const [plannedFindingIds, setPlannedFindingIds] = useState<Set<number>>(new Set())
  const [planningFindingId, setPlanningFindingId] = useState<number>()
  const [error, setError] = useState<string>()
  const [findingsLoadError, setFindingsLoadError] = useState<string>()
  const [planLoadError, setPlanLoadError] = useState<string>()
  const token = localStorage.getItem('jark.accessToken')

  useEffect(() => {
    if (!repositoryId || !token) {
      setLoadingFindings(false)
      return
    }
    let active = true
    setLoadingFindings(true)
    void Promise.allSettled([findingApi.list(repositoryId, token), planApi.list(repositoryId, token)])
      .then(([findingsResult, plansResult]) => {
        if (!active) return
        if (findingsResult.status === 'fulfilled') {
          setFindingsLoadError(undefined)
          setRealFindings(findingsResult.value.map((item) => ({
            id: String(item.id),
            severity: item.severity,
            title: item.title,
            description: item.description,
            location: `${item.filePath}${item.lineRange ? `:${item.lineRange}` : ''}`,
            module: item.issueType.toLowerCase(),
            evidence: [],
            validationStatus: item.validationStatus,
            status: item.validationStatus === 'CONFIRMED'
              ? 'Evidence-backed'
              : item.validationStatus === 'PENDING_VALIDATION'
                ? 'Generated'
                : 'Investigated',
          })))
        } else {
          setFindingsLoadError(findingsResult.reason instanceof Error ? findingsResult.reason.message : 'Unable to load findings.')
        }
        if (plansResult.status === 'fulfilled') {
          setPlanLoadError(undefined)
          setPlannedFindingIds(new Set(plansResult.value.map((plan) => plan.findingId)))
        } else {
          setPlanLoadError(plansResult.reason instanceof Error ? plansResult.reason.message : 'Unable to check existing plans.')
        }
      })
      .finally(() => { if (active) setLoadingFindings(false) })
    return () => { active = false }
  }, [repositoryId, token])

  const loadEvidence = async (finding: FindingWithEvidence) => {
    if (finding.evidenceItems || finding.evidenceLoading || !repositoryId || !token) return
    setRealFindings((current) => current?.map((item) => item.id === finding.id ? { ...item, evidenceLoading: true } : item))
    try {
      const items = await findingApi.evidence(repositoryId, Number(finding.id), token)
      setRealFindings((current) => current?.map((item) => item.id === finding.id ? { ...item, evidenceItems: items, evidenceLoading: false } : item))
    } catch (reason) {
      setRealFindings((current) => current?.map((item) => item.id === finding.id
        ? { ...item, evidenceLoading: false, evidenceError: reason instanceof Error ? reason.message : 'Unable to load evidence for this finding.' }
        : item))
    }
  }

  const createPlan = async (findingId: number) => {
    if (!repositoryId || !token) return
    try {
      setPlanningFindingId(findingId)
      setError(undefined)
      await planApi.generate(repositoryId, findingId, token)
      setPlannedFindingIds((current) => new Set(current).add(findingId))
      navigate('plans')
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Unable to generate an engineering plan.')
    } finally {
      setPlanningFindingId(undefined)
    }
  }

  const hasRepository = Boolean(repositoryId)
  const findings = filterFindings(realFindings ?? [], severity, module)
  return <section className="page">
    <div className="page-heading"><div><p className="eyebrow">{hasRepository ? 'REPOSITORY FINDINGS' : 'FINDINGS'}</p><h1>Findings</h1></div></div>
    <div className="filter-row" aria-label="Finding filters">{(['ALL', 'CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const).map((item) => <button key={item} className={severity === item ? 'selected' : ''} aria-pressed={severity === item} onClick={() => setSeverity(item)}>{item[0] + item.slice(1).toLowerCase()}</button>)}{module && <button className="selected" onClick={() => setModule(null)}>module: {module} ×</button>}</div>
    {error && <p className="notice" role="alert">{error}</p>}
    {planLoadError && <p className="notice" role="alert">Existing plans could not be checked. Plan creation is disabled to avoid duplicates: {planLoadError}</p>}
    {!repositoryId ? <div className="empty-state"><h2>Connect a repository to see findings.</h2></div>
      : !token ? <div className="empty-state"><h2>Sign in to load repository findings.</h2></div>
      : loadingFindings ? <p className="muted" role="status">Loading validated findings…</p>
        : findingsLoadError ? <p className="notice" role="alert">Unable to load findings: {findingsLoadError}</p>
        : findings.length ? <div className="finding-list">{findings.map((finding) => {
      const real = finding as FindingWithEvidence
      return <article className="finding-card" key={finding.id}>
        <div>
          <span className={`severity ${finding.severity.toLowerCase()}`}>{finding.severity}</span>
          <h2>{finding.title}</h2>
          {finding.description && finding.description !== finding.title && <p>{finding.description}</p>}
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
          <div>
          <button className="button secondary" onClick={() => loadEvidence(real)}>
            {real.evidenceLoading ? 'Loading evidence…' : 'Load evidence'}
          </button>
          {real.evidenceError && <p className="notice" role="alert">{real.evidenceError}</p>}
          </div>
        ) : null}
        {real.validationStatus === 'CONFIRMED' && (
          <button
            className={plannedFindingIds.has(Number(real.id)) ? 'button secondary' : 'button primary'}
            disabled={(Boolean(planningFindingId) && planningFindingId !== Number(real.id)) || Boolean(planLoadError)}
            onClick={() => plannedFindingIds.has(Number(real.id)) ? navigate('plans') : void createPlan(Number(real.id))}
          >
            {planLoadError ? 'Plan status unavailable' : plannedFindingIds.has(Number(real.id)) ? 'View remediation plan' : planningFindingId === Number(real.id) ? 'Preparing plan…' : 'Prepare remediation plan'}
          </button>
        )}
        <p className="ladder-label">Status: {finding.status}</p>
      </article>
    })}</div> : <div className="empty-state"><h2>{realFindings?.length ? 'No findings match these filters.' : 'No findings recorded yet.'}</h2><p>{realFindings?.length ? 'Adjust the severity or module filters.' : 'Findings appear after repository evidence is validated; model hypotheses alone are not shown as confirmed findings.'}</p>{realFindings?.length ? <button className="button secondary" onClick={() => { setSeverity('ALL'); setModule(null) }}>Clear filters</button> : null}</div>}
  </section>
}
