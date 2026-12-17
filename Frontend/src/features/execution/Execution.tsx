import { useCallback, useEffect, useMemo, useState } from 'react'
import { investigationApi, planApi, remediationApi, reportApi, subscribeToExecutionEvents } from '../../lib/api'
import { IdeRemediation } from '../ide/IdeRemediation'
import type { EngineeringPlan, EngineeringReport, InvestigationSummary, Remediation, VerificationResult } from '../../lib/types'

export type WorkspaceTab = 'plan' | 'diff' | 'ide' | 'verification' | 'repairs' | 'report'
type EventMessage = { id: number; text: string; tone: 'info' | 'success' | 'error' }

function parsePaths(value?: string) {
  if (!value) return []
  try {
    const parsed = JSON.parse(value)
    return Array.isArray(parsed) ? parsed.map(String) : [value]
  } catch { return [value] }
}

function parseJson(value?: string) {
  if (!value) return undefined
  try { return JSON.stringify(JSON.parse(value), null, 2) } catch { return value }
}

function statusTone(status?: string) {
  if (status === 'PASSED' || status === 'COMPLETED' || status === 'APPROVED') return 'success'
  if (status === 'FAILED' || status === 'REJECTED' || status === 'ROLLED_BACK') return 'error'
  return 'info'
}

function gates(verification?: VerificationResult) {
  if (!verification) return []
  return [
    ['Intended files modified', verification.intendedFilesModified],
    ['No unauthorized files', !verification.unauthorizedFilesDetected],
    ['Diff matches approved plan', verification.diffMatchesPlan],
    ['Build', verification.buildStatus === 'SUCCESS'],
    ['Tests', verification.testStatus === 'PASSED'],
    ['Static analysis', verification.staticAnalysisStatus === 'PASSED'],
    ['No unexpected modifications', !verification.unexpectedModifications],
  ] as Array<[string, boolean | undefined]>
}

export function Execution({ repositoryId, initialTab = 'plan' }: { repositoryId?: number; initialTab?: WorkspaceTab }) {
  const [plans, setPlans] = useState<EngineeringPlan[]>([])
  const [selectedPlan, setSelectedPlan] = useState<EngineeringPlan>()
  const [remediations, setRemediations] = useState<Remediation[]>([])
  const [selectedRemediation, setSelectedRemediation] = useState<Remediation>()
  const [verification, setVerification] = useState<VerificationResult>()
  const [tab, setTab] = useState<WorkspaceTab>(initialTab)
  const [investigations, setInvestigations] = useState<InvestigationSummary[]>([])
  const [report, setReport] = useState<EngineeringReport>()
  const [events, setEvents] = useState<EventMessage[]>([])
  const [message, setMessage] = useState<string>()
  const [workspaceResult, setWorkspaceResult] = useState<{ repositoryId: number; token: string; error?: string }>()
  const [remediationLoadPlanId, setRemediationLoadPlanId] = useState<number>()
  const [running, setRunning] = useState(false)
  const token = localStorage.getItem('jark.accessToken')
  const workspaceMatches = workspaceResult?.repositoryId === repositoryId && workspaceResult?.token === token
  const loadingWorkspace = Boolean(repositoryId && token && !workspaceMatches)
  const loadError = workspaceMatches ? workspaceResult?.error : undefined
  const addEvent = useCallback((text: string, tone: EventMessage['tone'] = 'info') => {
    setEvents((current) => [{ id: Date.now(), text, tone }, ...current].slice(0, 30))
  }, [])

  useEffect(() => {
    let active = true
    if (!repositoryId || !token) return () => { active = false }
    void Promise.all([planApi.list(repositoryId, token), investigationApi.list(repositoryId, token)])
      .then(([items, investigationItems]) => {
        if (!active) return
        setPlans(items); setInvestigations(investigationItems)
        setSelectedPlan(items.find((item) => item.status === 'APPROVED') ?? items[0])
        setSelectedRemediation(undefined); setRemediations([]); setVerification(undefined)
        setWorkspaceResult({ repositoryId, token })
      })
      .catch((reason: unknown) => {
        if (active) setWorkspaceResult({ repositoryId, token, error: reason instanceof Error ? reason.message : 'Unable to load execution workspace.' })
      })
    return () => { active = false }
  }, [repositoryId, token])

  useEffect(() => {
    let active = true
    if (!repositoryId || !token || !selectedPlan) return () => { active = false }
    void remediationApi.list(repositoryId, selectedPlan.id, token).then((items) => {
      if (!active) return
      setRemediations(items); setSelectedRemediation(items[0])
      setRemediationLoadPlanId(selectedPlan.id)
      const latest = items[0]
      if (latest) void remediationApi.verification(repositoryId, selectedPlan.id, latest.id, token)
        .then((result) => { if (active) setVerification(result) })
        .catch((reason: unknown) => { if (active) setMessage(reason instanceof Error ? reason.message : 'Unable to load verification evidence.') })
    }).catch((reason: unknown) => { if (active) setMessage(reason instanceof Error ? reason.message : 'Unable to load remediation history.') })
    return () => { active = false }
  }, [repositoryId, selectedPlan, token])

  useEffect(() => {
    if (!repositoryId || !token) return
    return subscribeToExecutionEvents(repositoryId, token, {
      remediation: (item) => {
        setRemediations((current) => [item, ...current.filter((candidate) => candidate.id !== item.id)])
        setSelectedRemediation((current) => current?.id === item.id ? item : current)
        const text = `${item.status === 'ROLLED_BACK' ? 'Rollback' : 'Remediation'} update: ${item.status}`
        setMessage(text)
        addEvent(text, item.status === 'FAILED' || item.status === 'ROLLED_BACK' ? 'error' : 'success')
      },
      verification: (item) => {
        setVerification(item)
        addEvent(`Verification ${item.status}`, item.status === 'PASSED' ? 'success' : 'error')
      },
      status: (status) => {
        const text = `Execution status: ${status}`
        setMessage(text)
        addEvent(text, status.includes('FAIL') || status.includes('ROLLBACK') ? 'error' : 'info')
      },
      error: (text) => {
        setMessage(text)
        addEvent(text, 'error')
      },
    })
  }, [repositoryId, token, addEvent])

  const proposedChanges = useMemo(() => parseJson(selectedPlan?.proposedChanges), [selectedPlan?.proposedChanges])
  const scopeBoundaries = useMemo(() => parseJson(selectedPlan?.scopeBoundaries), [selectedPlan?.scopeBoundaries])
  const rollbackInfo = useMemo(() => parseJson(selectedRemediation?.rollbackInfo), [selectedRemediation?.rollbackInfo])
  const selectedInvestigation = useMemo(() => investigations.find((item) => item.id === selectedPlan?.investigationId), [investigations, selectedPlan?.investigationId])

  const run = async () => {
    if (!repositoryId || !selectedPlan || !token) return
    try {
      setRunning(true); setMessage(undefined); setTab('verification')
      const remediation = await remediationApi.start(repositoryId, selectedPlan.id, token)
      setRemediations((current) => [remediation, ...current.filter((item) => item.id !== remediation.id)])
      setSelectedRemediation(remediation)
      setVerification(await remediationApi.verification(repositoryId, selectedPlan.id, remediation.id, token))
    } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Remediation failed.') } finally { setRunning(false) }
  }

  const repair = async () => {
    if (!repositoryId || !selectedPlan || !selectedRemediation || !verification || !token) return
    try {
      setRunning(true); setMessage(undefined); setTab('repairs')
      const updated = await remediationApi.repair(repositoryId, selectedPlan.id, selectedRemediation.id, verification.id, token)
      setVerification(updated)
      const latestRemediation = await remediationApi.list(repositoryId, selectedPlan.id, token)
      setRemediations(latestRemediation); setSelectedRemediation(latestRemediation[0])
    } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Bounded repair failed.') } finally { setRunning(false) }
  }

  const rollback = async () => {
    if (!repositoryId || !selectedPlan || !selectedRemediation || !token) return
    try {
      setRunning(true); setMessage(undefined)
      const rolledBack = await remediationApi.rollback(repositoryId, selectedPlan.id, selectedRemediation.id, token)
      setRemediations((current) => current.map((item) => item.id === rolledBack.id ? rolledBack : item))
      setSelectedRemediation(rolledBack); setTab('diff')
      setMessage('Rollback completed and workspace restoration was recorded.')
    } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Rollback failed.') } finally { setRunning(false) }
  }

  const loadReport = async () => {
    if (!repositoryId || !selectedPlan || !token) return
    try { setMessage(undefined); setReport(await reportApi.get(repositoryId, selectedPlan.investigationId, token)); setTab('report') } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Unable to generate report.') }
  }

  const refreshVerification = async (planId: number, remediationId: number) => {
    if (!repositoryId || !token) return
    try {
      setMessage(undefined)
      setVerification(await remediationApi.verification(repositoryId, planId, remediationId, token))
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : 'Unable to load verification evidence.')
    }
  }

  const workspaceTabs: Array<{ id: WorkspaceTab; label: string }> = [
    { id: 'plan', label: 'Plan' }, { id: 'diff', label: 'Diffs' }, { id: 'ide', label: 'IDE Live' }, { id: 'verification', label: 'Verification' }, { id: 'repairs', label: 'Repairs' }, { id: 'report', label: 'Report' },
  ]

  return <section className="page execution-workspace">
    <div className="page-heading"><div><p className="eyebrow">EXECUTION WORKSPACE</p><h1>Remediation & verification</h1><p>Review the approved plan, inspect proposed and applied diffs, follow verification gates, bounded repair, rollback, and the final report.</p></div><div className="actions"><button className="button secondary" onClick={() => setTab('report')} disabled={!selectedPlan}>Open report</button><button className="button primary" disabled={!selectedPlan || selectedPlan.status !== 'APPROVED' || running} onClick={run}>{running ? 'Executing…' : 'Run approved remediation'}</button></div></div>
    {message && <p className="notice" role="status">{message}</p>}
    {!repositoryId ? <div className="empty-state"><h2>Connect a repository to execute an approved plan.</h2></div>
      : !token ? <div className="empty-state"><h2>Sign in to review and run approved plans.</h2></div>
      : loadingWorkspace ? <p className="muted" role="status">Loading execution workspace…</p>
      : loadError ? <p className="notice" role="alert">Unable to load execution workspace: {loadError}</p> : <>
      <div className="execution-layout">
        <aside className="explorer panel" aria-label="Execution explorer"><p className="eyebrow">EXPLORER</p><h2>Plans</h2>{plans.map((plan) => <button key={plan.id} className={`tree-item ${plan.id === selectedPlan?.id ? 'selected' : ''}`} onClick={() => { setSelectedPlan(plan); setSelectedRemediation(undefined); setRemediations([]); setRemediationLoadPlanId(undefined); setVerification(undefined); setTab('plan') }}><span className={`tree-status ${statusTone(plan.status)}`} />{plan.title}<small>{plan.status}</small></button>)}{!plans.length && <p className="muted">No plans are available yet.</p>}<h2>Remediations</h2>{selectedPlan && remediationLoadPlanId === selectedPlan.id && remediations.map((remediation) => <button key={remediation.id} className={`tree-item ${remediation.id === selectedRemediation?.id ? 'selected' : ''}`} onClick={() => { setSelectedRemediation(remediation); void refreshVerification(selectedPlan.id, remediation.id) }}><span className={`tree-status ${statusTone(remediation.status)}`} />Remediation #{remediation.id}<small>{remediation.status}</small></button>)}</aside>
        <div className="workspace-main">
          <div className="filter-row execution-tabs">{workspaceTabs.map((item) => <button key={item.id} className={tab === item.id ? 'selected' : ''} onClick={() => setTab(item.id)}>{item.label}</button>)}</div>
          {!selectedPlan ? <div className="empty-state"><h2>No engineering plan selected.</h2><p>Approve a plan from the Plans page to populate this workspace.</p></div> : <>
            {tab === 'plan' && <section className="panel"><p className="eyebrow">APPROVED PLAN · {selectedPlan.status}</p><h2>{selectedPlan.title}</h2><p>{selectedPlan.description}</p><div className="plan-meta"><span>Finding #{selectedPlan.findingId}</span><span>Investigation #{selectedPlan.investigationId}</span><span>{selectedInvestigation?.title ?? 'Investigation'}</span></div><div className="two-column"><div><h2>Root cause</h2><p>{selectedPlan.rootCause ?? 'Not recorded'}</p><h2>Affected files</h2>{parsePaths(selectedPlan.affectedFiles).map((path) => <p className="mono" key={path}>✓ {path}</p>)}</div><div><h2>Risk</h2><p>{selectedPlan.risk ?? 'Not recorded'}</p><h2>Verification strategy</h2><p>{selectedPlan.verificationStrategy ?? 'Not recorded'}</p><h2>Rollback strategy</h2><p>{selectedPlan.rollbackStrategy ?? 'Not recorded'}</p></div></div><h2>Proposed changes</h2><pre className="code-block">{proposedChanges ?? 'No structured proposed changes recorded.'}</pre><h2>Scope boundaries</h2><pre className="code-block">{scopeBoundaries ?? 'No structured scope boundaries recorded.'}</pre></section>}
            {tab === 'diff' && <section className="panel"><p className="eyebrow">APPLIED DIFF · {selectedRemediation?.status ?? 'NO REMEDIATION'}</p><h2>{selectedRemediation ? `Remediation #${selectedRemediation.id}` : 'No remediation yet'}</h2>{selectedRemediation ? <><div className="plan-meta"><span>Strategy: {selectedRemediation.strategy}</span><span>Within scope: {selectedRemediation.withinScope ? 'yes' : 'no'}</span>{selectedRemediation.approvalDecision && <span>Approval: {selectedRemediation.approvalDecision}</span>}{selectedRemediation.modifiedFiles && <span>{selectedRemediation.modifiedFiles}</span>}</div>{selectedRemediation.errorMessage && <p className="notice" role="alert">{selectedRemediation.errorMessage}</p>}<pre className="code-block diff-block">{selectedRemediation.diff ?? 'No diff has been produced yet.'}</pre>{selectedRemediation.status === 'COMPLETED' && <button className="button secondary" disabled={running} onClick={rollback}>Rollback this remediation</button>}</> : <p className="muted">Run the approved plan to generate a proposed and applied diff.</p>}</section>}
            {tab === 'ide' && <IdeRemediation remediation={selectedRemediation} verification={verification} events={events} running={running} />}
            {tab === 'verification' && <section className="panel"><p className="eyebrow">VERIFICATION · {verification?.status ?? 'NOT RUN'}</p><h2>{verification?.status === 'PASSED' ? 'Verified with evidence' : verification ? 'Verification requires attention' : 'No verification result'}</h2>{verification ? <><div className="verification-grid">{gates(verification).map(([label, passed]) => <p className="check" key={label}>{passed ? '✓' : '✕'} {label}<span>{passed ? 'PASSED' : 'FAILED'}</span></p>)}</div><p className="mono">Repair attempts: {verification.repairAttemptCount ?? 0}</p>{verification.verificationLog && <pre className="code-block">{verification.verificationLog}</pre>}<div className="actions"><button className="button secondary" disabled={running || verification.status !== 'FAILED' || (verification.repairAttemptCount ?? 0) >= 2} onClick={repair}>Run bounded repair</button><button className="button secondary" disabled={!selectedRemediation} onClick={() => selectedRemediation && void refreshVerification(selectedPlan.id, selectedRemediation.id)}>Refresh evidence</button></div></> : <p className="muted">Verification evidence appears after remediation completes in the isolated workspace.</p>}</section>}
            {tab === 'repairs' && <section className="panel"><p className="eyebrow">BOUNDED REPAIR & ROLLBACK</p><h2>Recovery state</h2><div className="verification-grid"><p className="check">{(verification?.repairAttemptCount ?? 0) > 0 ? '✓' : '✕'} Repair attempts used<span>{verification?.repairAttemptCount ?? 0} / 2</span></p><p className="check">{selectedRemediation?.status === 'ROLLED_BACK' ? '✓' : '✕'} Rollback state<span>{selectedRemediation?.status ?? 'NOT STARTED'}</span></p></div>{selectedRemediation?.status === 'ROLLED_BACK' ? <><h2>Rollback evidence</h2><pre className="code-block">{rollbackInfo ?? selectedRemediation.rollbackInfo ?? 'Rollback completed.'}</pre></> : <p className="muted">Repair is bounded to two attempts. Permanent verification failure or scope expansion triggers rollback.</p>}{selectedRemediation?.status === 'COMPLETED' && <button className="button secondary" disabled={running} onClick={rollback}>Manual rollback</button>}</section>}
            {tab === 'report' && <section className="panel"><p className="eyebrow">ENGINEERING REPORT</p><h2>{report ? report.repositoryName : 'Lifecycle report'}</h2>{report ? <><p className="mono">{report.reportId} · {report.generatedAt}</p><p>{report.executiveSummary}</p><pre className="code-block report-block">{report.markdownReport}</pre></> : <><p className="muted">Generate the persisted lifecycle report for investigation #{selectedPlan.investigationId}.</p><button className="button primary" onClick={loadReport}>Generate report</button></>}</section>}
          </>}
        </div>
      </div>
      <aside className="panel activity-panel" aria-label="Live execution events"><p className="eyebrow">LIVE EVENTS</p><h2>Secure SSE state</h2>{events.length ? events.map((event) => <p className={`activity-event ${event.tone}`} key={event.id}>{event.text}</p>) : <p className="muted">Subscribing to repository-scoped execution events. Tokens are sent only in the Authorization header.</p>}</aside>
    </>}
  </section>
}
