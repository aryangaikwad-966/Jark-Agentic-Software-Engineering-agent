import { useEffect, useState } from 'react'
import { JarkAvatar } from '../../design/JarkAvatar'
import { AgentTeam } from '../../design/AgentTeam'
import { investigationApi, subscribeToInvestigationEvents } from '../../lib/api'
import type { AgentTrace, InvestigationAnalysis, ReproductionTestView } from '../../lib/types'

const TERMINAL_STATUSES = new Set(['COMPLETED', 'FAILED_INSUFFICIENT_EVIDENCE', 'REJECTED_OUT_OF_SCOPE'])

export function Investigate({ repositoryId }: { repositoryId?: number }) {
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
    if (!repositoryId || !token || !TERMINAL_STATUSES.has(status)) return
    investigationApi.list(repositoryId, token)
      .then(async (investigations) => {
        const latest = investigations[0]
        if (!latest) return
        const persistedTraces = await investigationApi.traces(repositoryId, latest.id, token).catch(() => undefined)
        if (persistedTraces?.length) setTraces((current) => current.length ? current : persistedTraces)
        const result = await investigationApi.analysis(repositoryId, latest.id, token)
        setAnalysis(result)
        const repro = await investigationApi.reproductionTests(repositoryId, latest.id, token)
        setReproTests(repro)
      })
      .catch(() => { setAnalysis(undefined); setReproTests([]) })
  }, [repositoryId, status])

  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); if (!message.trim()) return
    const request = message.trim(); setSent(request); setMessage(''); setError(undefined); setAnalysis(undefined)
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) { setError('Connect an authenticated repository to run a real investigation.'); return }
    try { setStatus('Investigating'); await investigationApi.start(repositoryId, request, token) } catch (reason) { setError(reason instanceof Error ? reason.message : 'Unable to start investigation.') }
  }
  const hasRepository = Boolean(repositoryId)
  const diagnosisText = (diagnosis?: Record<string, unknown>) => {
    const rootCause = diagnosis?.rootCause
    return typeof rootCause === 'string' ? rootCause : 'Hypothesis'
  }
  return <section className="investigate">
    <div className="investigate-hero">
      <JarkAvatar state={status === 'Investigating' ? 'thinking' : focused ? 'listening' : 'idle'} label={status === 'Investigating' ? 'Jark is thinking' : 'Jark is ready to listen'} />
      <div><p className="eyebrow">{`STATUS · ${status}`}</p><h1>Ask Jark about your repository</h1><p>Visible traces contain agent actions and observations, never hidden reasoning.</p></div>
    </div>
    <section className="panel agent-team-panel">
      <h2>Agent team</h2>
      <p className="muted">Specialized roles collaborate on every investigation — diagnoses are challenged, evidence is verified, and only validated findings proceed.</p>
      <AgentTeam />
    </section>
    <div className="chat-log" role="log" aria-live="polite">
      {sent && <p className="message user">{sent}</p>}
      {traces.map((trace) => <p className="message agent" key={trace.id}><strong>{trace.stepType}</strong> · {trace.description}{trace.observation ? <span className="muted"> — {trace.observation}</span> : null}</p>)}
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
