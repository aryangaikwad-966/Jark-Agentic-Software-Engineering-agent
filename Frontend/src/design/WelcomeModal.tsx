import { JarkAvatar } from './JarkAvatar'

const FEATURES = [
  ['Multi-LLM investigation', 'Independent models propose hypotheses; reviewer models try to falsify them — verdicts come from repository evidence, never majority vote.'],
  ['Evidence-backed findings', 'Every finding links to deterministic AST, graph, RAG and file evidence you can inspect.'],
  ['Reproduction tests', 'Jark generates a JUnit test, runs it in a sandbox and reports DEFECT_REPRODUCED / NOT_REPRODUCED / TEST_INVALID honestly.'],
  ['Sandboxed remediation', 'Approved plans are applied in an isolated workspace and verified through seven gates before anything ships.'],
]

export function WelcomeModal({ onClose }: { onClose: () => void }) {
  return <div className="modal-backdrop" role="presentation" onClick={onClose}>
    <div className="welcome-modal" role="dialog" aria-modal="true" aria-labelledby="welcome-title" onClick={(event) => event.stopPropagation()}>
      <div className="welcome-head">
        <JarkAvatar state="idle" label="Jark" />
        <div>
          <p className="eyebrow">WELCOME TO JARK</p>
          <h2 id="welcome-title">Evidence-backed software investigation</h2>
        </div>
      </div>
      <p className="welcome-intro">
        Jark investigates your repository like a senior engineer: it gathers evidence,
        challenges its own hypotheses with independent models, and only remediates
        through an approved, sandboxed, fully verified plan.
      </p>
      <ul className="welcome-features">
        {FEATURES.map(([title, detail]) => (
          <li key={title}><strong>{title}</strong><span>{detail}</span></li>
        ))}
      </ul>
      <div className="welcome-actions">
        <button className="button primary" onClick={onClose}>Get started</button>
        <button className="button secondary" onClick={onClose}>Explore the demo</button>
      </div>
    </div>
  </div>
}
