import { useState } from 'react'
import { JarkAvatar } from '../../design/JarkAvatar'

export function Investigate() {
  const [message, setMessage] = useState('')
  const [focused, setFocused] = useState(false)
  const [sent, setSent] = useState<string>()
  const submit = (event: React.FormEvent) => { event.preventDefault(); if (!message.trim()) return; setSent(message.trim()); setMessage('') }
  return <section className="investigate"><div className="investigate-hero"><JarkAvatar state={sent ? 'thinking' : focused ? 'listening' : 'idle'} label={sent ? 'Jark is thinking' : 'Jark is ready to listen'} /><div><p className="eyebrow">INVESTIGATE</p><h1>Ask Jark about your repository</h1><p>Agent chat and evidence streaming await their backend API contract.</p></div></div><div className="chat-log" role="log" aria-live="polite">{sent ? <><p className="message user">{sent}</p><p className="message agent">This request is queued as a UI demonstration. Jark will not present an investigation result until the investigation API and evidence stream are available.</p></> : <p className="empty-copy">No investigation yet. Choose a starter prompt or ask a focused repository question.</p>}</div><div className="prompt-chips">{['Understand this repository', 'Investigate an issue', 'Explain verification'].map((prompt) => <button key={prompt} onClick={() => setMessage(prompt)}>{prompt}</button>)}</div><form className="composer" onSubmit={submit}><label className="sr-only" htmlFor="investigation-message">Ask Jark</label><textarea id="investigation-message" value={message} onFocus={() => setFocused(true)} onBlur={() => setFocused(false)} onChange={(event) => setMessage(event.target.value)} placeholder="Ask Jark about your repository…" rows={2} /><button className="button primary" disabled={!message.trim()}>Send</button></form><p className="demo-note">DEMO DATA · The agent is not connected yet.</p></section>
}
