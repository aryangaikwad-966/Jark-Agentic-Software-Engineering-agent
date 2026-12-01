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
  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) return
    void planApi.list(repositoryId, token).then(setPlans).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load plans.'))
  }, [repositoryId])
  const decide = async (plan: EngineeringPlan, decision: 'approve' | 'reject') => {
    const token = localStorage.getItem('jark.accessToken'); const userId = localStorage.getItem('jark.userId')
    if (!token || !userId) { setMessage('Sign in is required to approve or reject a plan.'); return }
    try { setLoading(true); if (decision === 'approve') await approvalApi.approve(plan.id, userId, token); else await approvalApi.reject(plan.id, userId, token); setPlans((current) => current.map((item) => item.id === plan.id ? { ...item, status: decision === 'approve' ? 'APPROVED' : 'REJECTED' } : item)); setMessage(`Plan ${decision === 'approve' ? 'approved' : 'rejected'}.`) } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Unable to update approval.') } finally { setLoading(false) }
  }
  return <section className="page"><div className="page-heading"><div><p className="eyebrow">ENGINEERING PLANS</p><h1>Plans & approval</h1><p>Approval is a safety gate; execution cannot start until a plan is explicitly approved.</p></div></div>{message && <p className="notice" role="status">{message}</p>}{!repositoryId ? <div className="empty-state"><h2>Connect a repository to review plans.</h2></div> : plans.length ? <div className="finding-list">{plans.map((plan) => <article className="finding-card" key={plan.id}><div><p className="eyebrow">{plan.status}</p><h2>{plan.title}</h2><p>{plan.description}</p><p className="mono">Risk: {plan.risk ?? 'Not recorded'}</p>{parsePaths(plan.affectedFiles).map((path) => <p className="mono" key={path}>✓ {path}</p>)}</div><div><h2>Verification strategy</h2><p>{plan.verificationStrategy ?? 'No verification strategy recorded.'}</p><p className="ladder-label">Rollback: {plan.rollbackStrategy ?? 'Not recorded'}</p>{plan.status === 'PENDING_APPROVAL' && <div className="actions"><button className="button secondary" disabled={loading} onClick={() => decide(plan, 'reject')}>Reject</button><button className="button primary" disabled={loading} onClick={() => decide(plan, 'approve')}>Approve & execute</button></div>}</div></article>)}</div> : <div className="empty-state"><h2>No engineering plans yet.</h2><p>Generate a plan from a confirmed finding after investigation.</p></div>}</section>
}
