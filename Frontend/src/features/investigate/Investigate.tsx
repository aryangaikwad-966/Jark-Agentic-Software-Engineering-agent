import { useEffect, useState } from 'react'
import { JarkAvatar } from '../../design/JarkAvatar'
import { AgentTeam } from '../../design/AgentTeam'
import { investigationApi, subscribeToInvestigationEvents } from '../../lib/api'
import type { AgentTrace, InvestigationAnalysis, ReproductionTestView } from '../../lib/types'

const TERMINAL_STATUSES = new Set(['COMPLETED', 'FAILED_INSUFFICIENT_EVIDENCE', 'REJECTED_OUT_OF_SCOPE'])

export function Investigate({ repositoryId, investigationId, onNewInvestigation }: {
  repositoryId?: number
  investigationId?: number
  onNewInvestigation: () => void
}) {
  const [message, setMessage] = useState('')
  const [focused, setFocused] = useState(false)
  const [sent, setSent] = useState<string>()
  const [traces, setTraces] = useState<AgentTrace[]>([])
  const [status, setStatus] = useState('Ready')
  const [error, setError] = useState<string>()
  const [analysis, setAnalysis] = useState<InvestigationAnalysis>()
  const [reproTests, setReproTests] = useState<ReproductionTestView[]>([])

  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) return
    return subscribeToInvestigationEvents(repositoryId, token, (trace) => setTraces((current) => [...current, trace]), setStatus, setError)
  }, [repositoryId])

  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token || (!investigationId && !TERMINAL_STATUSES.has(status))) return
    let active = true
    const loadInvestigation = async () => {
      try {
        const investigations = await investigationApi.list(repositoryId, token)
        const target = investigationId
          ? investigations.find((item) => item.id === investigationId)
          : [...investigations].sort((a, b) => Date.parse(b.startedAt) - Date.parse(a.startedAt))[0]
        if (!active) return
        if (!target) {
          setError('That investigation is no longer available for this repository.')
          return
        }
        if (investigationId) setStatus(target.status)
        setSent(target.title)
        const [traceResult, analysisResult, reproductionResult] = await Promise.allSettled([
          investigationApi.traces(repositoryId, target.id, token),
          investigationApi.analysis(repositoryId, target.id, token),
          investigationApi.reproductionTests(repositoryId, target.id, token),
        ])
        if (!active) return
        if (traceResult.status === 'fulfilled' && traceResult.value.length > 0) setTraces(traceResult.value)
        if (analysisResult.status === 'fulfilled') setAnalysis(analysisResult.value)
        if (reproductionResult.status === 'fulfilled') setReproTests(reproductionResult.value)
        const failures = [traceResult, analysisResult, reproductionResult]
          .filter((result) => result.status === 'rejected')
        if (failures.length) setError('Some saved investigation details could not be loaded.')
      } catch (reason) {
        if (active) setError(reason instanceof Error ? reason.message : 'Unable to load saved investigation.')
      }
    }
    void loadInvestigation()
    return () => { active = false }
  }, [repositoryId, status, investigationId])

  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); if (!message.trim()) return
    const request = message.trim()
    onNewInvestigation()
    setSent(request); setMessage(''); setError(undefined); setAnalysis(undefined); setTraces([]); setReproTests([])
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) { setError('Connect an authenticated repository to run a real investigation.'); return }
    try { setStatus('Investigating'); await investigationApi.start(repositoryId, request, token) } catch (reason) { setError(reason instanceof Error ? reason.message : 'Unable to start investigation.') }
  }
  const hasRepository = Boolean(repositoryId)
  const workflowStages = [
    { label: 'Investigation', key: 'investigation' },
    { label: 'Cross-model falsification', key: 'falsification' },
    { label: 'Evidence verification', key: 'verification' },
    { label: 'Approved remediation', key: 'remediation' },
  ]
  const activeStage = status === 'COMPLETED'
    ? 2
    : status === 'Investigating' || status === 'IN_PROGRESS'
      ? analysis?.hypotheses.length ? 1 : 0
      : status === 'AWAITING_USER_INPUT'
        ? 0
        : 0
  const diagnosisText = (diagnosis?: Record<string, unknown>) => {
    const rootCause = diagnosis?.rootCause
    return typeof rootCause === 'string' ? rootCause : 'Hypothesis'
  }
  return <section className="investigate">
    <div className="investigate-header">
      <div>
        <p className="eyebrow">{`STATUS · ${status}`}</p>
        <h1>Investigate repository</h1>
        <p>Ask about a failure, trace evidence, and move from hypothesis to verified finding.</p>
      </div>
      <JarkAvatar state={status === 'Investigating' || status === 'IN_PROGRESS' ? 'thinking' : focused ? 'listening' : 'idle'} label={status === 'Investigating' ? 'Jark is thinking' : 'Jark is ready'} />
    </div>
    <div className="workflow-rail" aria-label="JARK workflow">
      {workflowStages.map((stage, index) => (
        <div className={`workflow-step ${index === activeStage ? 'active' : ''} ${index < activeStage ? 'done' : ''}`} key={stage.key}>
          <b>{index < activeStage ? '✓' : index + 1}</b>
          <span>{stage.label}</span>
        </div>
      ))}
    </div>
    <section className="panel agent-team-panel">
      <h2>Investigation roles</h2>
      <p className="muted">JARK's pipeline includes these roles. Diagnosis and review activity appears below only when models are configured and actually run.</p>
      <AgentTeam />
    </section>
    <div className="chat-log" role="log" aria-live="polite">
      {sent && <p className="message user">{sent}</p>}
      {traces.length > 0 && <div className="assistant-reply">
        <JarkAvatar state={status === 'IN_PROGRESS' ? 'thinking' : 'idle'} label="JARK assistant" scale={0.14} />
        <div>{traces.map((trace) => <p className="message agent" key={trace.id}><strong>{trace.stepType}</strong> · {trace.description}{trace.observation ? <span className="muted"> — {trace.observation}</span> : null}</p>)}</div>
      </div>}
      {!sent && <p className="empty-copy">No investigation yet. Choose a starter prompt or ask a focused repository question.</p>}
      {error && <p className="notice" role="alert">{error}</p>}
    </div>
    {analysis && (analysis.hypotheses.length > 0 || analysis.modelExecutions.length > 0) && (
      <div className="analysis-panel">
        <h2>Multi-model analysis</h2>
        {analysis.modelExecutions.length > 0 && (
          <p className="muted">Models: {analysis.modelExecutions.map((m) => `${m.modelId} (${m.success ? `ok${m.latencyMs != null ? `, ${m.latencyMs}ms` : ''}${m.attempts > 1 ? `, ${m.attempts} attempts` : ''}` : `failed${m.error ? `: ${m.error}` : ''}`})`).join(', ')}</p>
        )}
        {analysis.hypotheses.map((h) => (
          <div className="hypothesis-card" key={h.id}>
            <div className="hypothesis-head">
              <strong>{diagnosisText(h.diagnosis)}</strong>
              <span className={`status-chip status-${h.status.toLowerCase()}`}>{h.status}</span>
            </div>
            <p className="muted">proposed by {h.originModelName}{typeof h.confidence === 'number' ? ` · confidence ${h.confidence.toFixed(2)}` : ''}</p>
            {(h.proposals ?? []).length > 0 && (
              <ul className="evidence-list">
                {(h.proposals ?? []).map((p, i) => (
                  <li key={i}><span className="muted">[proposal]</span> {String(p.action ?? p.description ?? JSON.stringify(p)).slice(0, 200)}</li>
                ))}
              </ul>
            )}
            {(h.evidence ?? []).length > 0 && (
              <ul className="evidence-list">
                {(h.evidence ?? []).map((e) => (
                  <li key={e.id}>
                    <span className="muted">[{e.evidenceType}{e.source ? ` · ${e.source}` : ''}{e.challengeRound > 0 ? ` · round ${e.challengeRound}` : ''}]</span>{' '}
                    {e.content?.slice(0, 300)}
                  </li>
                ))}
              </ul>
            )}
            {analysis.challenges.filter((c) => c.hypothesisId === h.id).map((c) => (
              <p className="challenge-line" key={c.id}>
                <strong>{c.reviewerModelId}</strong> → {c.verdict}
                {Array.isArray(c.response?.contradictingEvidence) && (c.response.contradictingEvidence as unknown[]).length > 0
                  ? ` · ${(c.response.contradictingEvidence as string[]).join('; ')}` : ''}
              </p>
            ))}
          </div>
        ))}
        {analysis.hypotheses.length === 0 && <p className="muted">No hypotheses were produced by the configured models.</p>}
      </div>
    )}
    {reproTests.length > 0 && (
      <div className="analysis-panel">
        <h2>Reproduction tests</h2>
        {reproTests.map((t) => (
          <div className="hypothesis-card" key={t.id}>
            <div className="hypothesis-head">
              <strong>{t.testClassName ?? 'reproduction test'}</strong>
              <span className={`status-chip status-${(t.outcome ?? 'pending').toLowerCase()}`}>{t.outcome ?? 'PENDING'}</span>
            </div>
            <p className="muted">{t.phase} · {t.testFilePath}{t.testClassName ? ` · ${t.testClassName}` : ''}{t.expectedBehavior ? ` · ${t.expectedBehavior}` : ''}{t.executedAt ? ` · ran ${new Date(t.executedAt).toLocaleString()}` : ''}{t.exitCode != null ? ` · exit ${t.exitCode}` : ''}</p>
            {t.failureAnalysis && <p className="challenge-line">{t.failureAnalysis}</p>}
            {t.testSource && <details className="repro-source"><summary>View generated test source</summary><pre className="code-block">{t.testSource}</pre></details>}
          </div>
        ))}
      </div>
    )}
    <div className="prompt-chips">{['Understand this repository', 'Investigate an issue', 'Explain verification'].map((prompt) => <button key={prompt} onClick={() => setMessage(prompt)}>{prompt}</button>)}</div>
    <form className="composer" onSubmit={submit}><label className="sr-only" htmlFor="investigation-message">Ask Jark</label><textarea id="investigation-message" value={message} onFocus={() => setFocused(true)} onBlur={() => setFocused(false)} onChange={(event) => setMessage(event.target.value)} placeholder="Ask Jark about your repository…" rows={2} /><button className="button primary" disabled={!message.trim()}>Send</button></form>
    {!hasRepository && <p className="demo-note">Connect a repository to start a real investigation.</p>}
  </section>
}
