import type { Page } from '../../lib/types'
import { JarkAvatar } from '../../design/JarkAvatar'

export function Landing({ navigate }: { navigate: (page: Page) => void }) {
  const prompts = [
    ['Trace a runtime failure', 'Find the failing path and explain the root cause with evidence.'],
    ['Review a Spring change', 'Inspect configuration, annotations, dependencies, and regressions.'],
    ['Prepare a safe fix', 'Create an approved plan and verify changes in an isolated workspace.'],
  ]
  return <section className="landing-chat">
    <div className="landing-chat-center">
      <div className="landing-avatar">
        <JarkAvatar state="idle" label="JARK avatar" />
      </div>
      <p className="landing-kicker">EVIDENCE-FIRST JAVA DEBUGGING</p>
      <h1>What should we investigate?</h1>
      <button className="chat-input-shell" aria-label="Connect a repository" onClick={() => navigate('connect')}>
        <span>Connect a Spring Boot repository to begin</span>
        <span className="send-button" aria-hidden="true">↑</span>
      </button>
      <div className="prompt-grid">
        {prompts.map(([title, detail]) => (
          <article key={title} className="prompt-card">
            <strong>{title}</strong>
            <span>{detail}</span>
          </article>
        ))}
      </div>
    </div>
  </section>
}
