import { useEffect, useState } from 'react'
import { planApi, remediationApi } from '../../lib/api'
import type { EngineeringPlan, Remediation, VerificationResult } from '../../lib/types'

export function Execution({ repositoryId }: { repositoryId?: number }) {
  const [plans, setPlans] = useState<EngineeringPlan[]>([])
  const [selectedPlan, setSelectedPlan] = useState<EngineeringPlan>()
  const [remediations, setRemediations] = useState<Remediation[]>([])
  const [verification, setVerification] = useState<VerificationResult>()
  const [message, setMessage] = useState<string>()
  const [running, setRunning] = useState(false)
  const token = localStorage.getItem('jark.accessToken')
  useEffect(() => {
    if (!repositoryId || !token) return
    void planApi.list(repositoryId, token).then((items) => { setPlans(items); setSelectedPlan(items.find((item) => item.status === 'APPROVED')) }).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load execution plans.'))
  }, [repositoryId, token])
  useEffect(() => {
    if (!repositoryId || !token || !selectedPlan) return
    void remediationApi.list(repositoryId, selectedPlan.id, token).then(setRemediations).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load remediation history.'))
  }, [repositoryId, selectedPlan, token])
  const run = async () => {
    if (!repositoryId || !selectedPlan || !token) return
    try { setRunning(true); setMessage(undefined); const remediation = await remediationApi.start(repositoryId, selectedPlan.id, token); setRemediations((current) => [remediation, ...current]); setVerification(await remediationApi.verification(repositoryId, selectedPlan.id, remediation.id, token)) } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Remediation failed.') } finally { setRunning(false) }
  }
  const rollback = async (remediation: Remediation) => {
    if (!repositoryId || !selectedPlan || !token) return
    try { setRunning(true); const rolledBack = await remediationApi.rollback(repositoryId, selectedPlan.id, remediation.id, token); setRemediations((current) => current.map((item) => item.id === rolledBack.id ? rolledBack : item)); setMessage('Rollback completed.') } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Rollback failed.') } finally { setRunning(false) }
  }
  return <section className="page"><div className="page-heading"><div><p className="eyebrow">EXECUTION</p><h1>Approved remediation</h1><p>Only approved, confirmed plans can run. Every diff and failure remains visible.</p></div></div>{message && <p className="notice" role="alert">{message}</p>}{!repositoryId ? <div className="empty-state"><h2>Connect a repository to execute an approved plan.</h2></div> : <><div className="filter-row">{plans.map((plan) => <button key={plan.id} className={plan.id === selectedPlan?.id ? 'selected' : ''} onClick={() => setSelectedPlan(plan)}>{plan.title}</button>)}</div>{selectedPlan ? <section className="panel"><h2>{selectedPlan.title}</h2><p className="mono">Plan status: {selectedPlan.status}</p>{selectedPlan.status === 'APPROVED' ? <button className="button primary" disabled={running} onClick={run}>{running ? 'Running isolated remediation…' : 'Run approved remediation'}</button> : <p className="notice">This plan must be approved before execution.</p>}</section> : <div className="empty-state"><h2>No approved plan is available.</h2><p>Create and approve a plan from a confirmed finding first.</p></div>}{verification && <section className="panel"><p className="eyebrow">VERIFICATION · {verification.status}</p><h2>{verification.status === 'PASSED' ? 'Verified with evidence' : 'Verification did not pass'}</h2>{[['Intended files', verification.intendedFilesModified], ['No unauthorized files', !verification.unauthorizedFilesDetected], ['Diff matches plan', verification.diffMatchesPlan], ['Build', verification.buildStatus === 'SUCCESS'], ['Tests', verification.testStatus === 'PASSED'], ['Static analysis', verification.staticAnalysisStatus === 'PASSED'], ['No unexpected modifications', !verification.unexpectedModifications]].map(([label, passed]) => <p className="check" key={String(label)}>{passed ? '✓' : '✕'} {label}<span>{passed ? 'PASSED' : 'FAILED'}</span></p>)}</section>}<div className="finding-list">{remediations.map((remediation) => <article className="finding-card" key={remediation.id}><div><p className="eyebrow">{remediation.status}</p><h2>Remediation #{remediation.id}</h2><p className="mono">Strategy: {remediation.strategy}</p><p>Scope: {remediation.withinScope ? 'within approved scope' : 'scope violation detected'}</p>{remediation.status === 'COMPLETED' && <button className="button secondary" disabled={running} onClick={() => rollback(remediation)}>Rollback</button>}</div><pre className="code-block">{remediation.diff ?? remediation.errorMessage ?? 'No diff is available yet.'}</pre></article>)}</div></>}</section>
}
