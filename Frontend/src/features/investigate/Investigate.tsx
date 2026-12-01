import { useEffect, useState } from 'react'
import { JarkAvatar } from '../../design/JarkAvatar'
import { investigationApi, subscribeToInvestigationEvents } from '../../lib/api'
import type { AgentTrace } from '../../lib/types'

export function Investigate({ repositoryId }: { repositoryId?: number }) {
  const [message, setMessage] = useState('')
  const [focused, setFocused] = useState(false)
  const [sent, setSent] = useState<string>()
  const [traces, setTraces] = useState<AgentTrace[]>([])
  const [status, setStatus] = useState('Ready')
  const [error, setError] = useState<string>()
  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) return
    return subscribeToInvestigationEvents(repositoryId, token, (trace) => setTraces((current) => [...current, trace]), setStatus, setError)
  }, [repositoryId])
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); if (!message.trim()) return
    const request = message.trim(); setSent(request); setMessage(''); setError(undefined)
    const token = localStorage.getItem('jark.accessToken')
    if (!repositoryId || !token) { setError('Connect an authenticated repository to run a real investigation.'); return }
    try { setStatus('Investigating'); await investigationApi.start(repositoryId, request, token) } catch (reason) { setError(reason instanceof Error ? reason.message : 'Unable to start investigation.') }
  }
  const demo = !repositoryId
  return <section className="investigate"><div className="investigate-hero"><JarkAvatar state={status === 'Investigating' ? 'thinking' : focused ? 'listening' : 'idle'} label={status === 'Investigating' ? 'Jark is thinking' : 'Jark is ready to listen'} /><div><p className="eyebrow">{demo ? 'DEMO DATA' : `STATUS · ${status}`}</p><h1>Ask Jark about your repository</h1><p>Visible traces contain agent actions and observations, never hidden reasoning.</p></div></div><div className="chat-log" role="log" aria-live="polite">{sent && <p className="message user">{sent}</p>}{traces.map((trace) => <p className="message agent" key={trace.id}><strong>{trace.stepType}</strong> · {trace.description}</p>)}{!sent && <p className="empty-copy">No investigation yet. Choose a starter prompt or ask a focused repository question.</p>}{error && <p className="notice" role="alert">{error}</p>}</div><div className="prompt-chips">{['Understand this repository', 'Investigate an issue', 'Explain verification'].map((prompt) => <button key={prompt} onClick={() => setMessage(prompt)}>{prompt}</button>)}</div><form className="composer" onSubmit={submit}><label className="sr-only" htmlFor="investigation-message">Ask Jark</label><textarea id="investigation-message" value={message} onFocus={() => setFocused(true)} onBlur={() => setFocused(false)} onChange={(event) => setMessage(event.target.value)} placeholder="Ask Jark about your repository…" rows={2} /><button className="button primary" disabled={!message.trim()}>Send</button></form>{demo && <p className="demo-note">DEMO DATA · Connect a repository to start a real investigation.</p>}</section>
}
