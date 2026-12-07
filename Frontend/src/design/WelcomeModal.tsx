import { JarkAvatar } from './JarkAvatar'

export function WelcomeModal({ onClose }: { onClose: () => void }) {
  return <div className="modal-backdrop" role="presentation" onClick={onClose}>
    <div className="welcome-modal welcome-modal-avatar" role="dialog" aria-modal="true" aria-labelledby="welcome-title" onClick={(event) => event.stopPropagation()}>
      <p className="eyebrow welcome-avatar-brand">JARK</p>
      <div className="welcome-avatar-stage">
        <JarkAvatar state="idle" label="Jark" />
      </div>
      <h2 id="welcome-title" className="welcome-avatar-title">Hi, I'm Jark</h2>
      <p className="welcome-avatar-sub">Your evidence-backed Java investigation agent.</p>
      <button className="button primary welcome-avatar-cta" onClick={onClose}>Get started</button>
    </div>
  </div>
}
