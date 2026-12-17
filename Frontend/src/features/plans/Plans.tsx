import { useEffect, useState } from 'react'
import { approvalApi, planApi } from '../../lib/api'
import type { EngineeringPlan } from '../../lib/types'

function parsePaths(value?: string) {
  if (!value) return []
  try { const parsed = JSON.parse(value); return Array.isArray(parsed) ? parsed.map(String) : [value] } catch { return [value] }
}

export function Plans({ repositoryId }: { repositoryId?: number }) {
  const [plans, setPlans] = useState<EngineeringPlan[]>([])
  const [message, setMessage] = useState<string>()
  const [loading, setLoading] = useState(false)
  const [loadResult, setLoadResult] = useState<{ repositoryId: number; token: string; error?: string }>()
  const token = localStorage.getItem('jark.accessToken')
  const currentLoad = loadResult?.repositoryId === repositoryId && loadResult?.token === token ? loadResult : undefined
  const loadingPlans = Boolean(repositoryId && token && !currentLoad)
  const loadError = currentLoad?.error
  useEffect(() => {
    if (!repositoryId || !token) return
    let active = true
    void planApi.list(repositoryId, token)
      .then((items) => {
        if (active) {
          setPlans(items)
          setLoadResult({ repositoryId, token })
        }
      })
      .catch((reason: unknown) => {
        if (active) setLoadResult({ repositoryId, token, error: reason instanceof Error ? reason.message : 'Unable to load plans.' })
      })
    return () => { active = false }
  }, [repositoryId, token])
  const decide = async (plan: EngineeringPlan, decision: 'approve' | 'reject') => {
    const token = localStorage.getItem('jark.accessToken')
    if (!token) { setMessage('Sign in is required to approve or reject a plan.'); return }
    try { setLoading(true); if (decision === 'approve') await approvalApi.approve(plan.id, token); else await approvalApi.reject(plan.id, token); setPlans((current) => current.map((item) => item.id === plan.id ? { ...item, status: decision === 'approve' ? 'APPROVED' : 'REJECTED' } : item)); setMessage(`Plan ${decision === 'approve' ? 'approved' : 'rejected'}.`) } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Unable to update approval.') } finally { setLoading(false) }
  }
  return <section className="page">
    <div className="page-heading"><div><p className="eyebrow">APPROVED REMEDIATION · REVIEW</p><h1>Plans & approval</h1><p>Review the proposed change, affected files, risk and verification approach. Approval is explicit and required before execution.</p></div></div>
    {message && <p className="notice" role="status">{message}</p>}
    {loadError && <p className="notice" role="alert">Unable to load engineering plans: {loadError}</p>}
    {!repositoryId ? <div className="empty-state"><h2>Connect a repository to review plans.</h2></div>
      : !token ? <div className="empty-state"><h2>Sign in to review engineering plans.</h2></div>
      : loadingPlans ? <p className="muted" role="status">Loading engineering plans…</p>
        : loadError ? null
        : plans.length ? <div className="finding-list">{plans.map((plan) => <article className="finding-card" key={plan.id}>
          <div>
            <p className="eyebrow">PLAN #{plan.id} · {plan.status}</p>
            <h2>{plan.title}</h2>
            <p>{plan.description}</p>
            <p className="mono">Risk: {plan.risk ?? 'Not recorded'}</p>
            <h3>Affected files</h3>
            {parsePaths(plan.affectedFiles).length
              ? parsePaths(plan.affectedFiles).map((path) => <p className="mono" key={path}>• {path}</p>)
              : <p className="muted">No file scope recorded.</p>}
            <h3>Proposed change</h3>
            <pre className="code-block">{plan.proposedChanges ?? 'No proposed change details recorded.'}</pre>
            <h3>Approved scope boundaries</h3>
            <pre className="code-block">{plan.scopeBoundaries ?? 'No explicit scope boundaries recorded.'}</pre>
          </div>
          <div>
            <h2>Verification strategy</h2>
            <p>{plan.verificationStrategy ?? 'Not recorded'}</p>
            <p className="ladder-label">Rollback: {plan.rollbackStrategy ?? 'Not recorded'}</p>
            {plan.status === 'PENDING_APPROVAL' && <div className="actions">
              <button className="button secondary" disabled={loading} onClick={() => decide(plan, 'reject')}>Reject</button>
              <button className="button primary" disabled={loading} onClick={() => decide(plan, 'approve')}>Approve plan</button>
            </div>}
            {plan.status === 'APPROVED' && <p className="notice">Approved. Run this plan from the Execution workspace to begin remediation.</p>}
            {plan.status === 'REJECTED' && <p className="muted">Rejected; execution is unavailable for this plan.</p>}
          </div>
        </article>)}</div>
          : <div className="empty-state"><h2>No engineering plans yet.</h2><p>Generate a plan from a confirmed finding. A reviewer must approve its scope before any changes can run.</p></div>}
  </section>
}
