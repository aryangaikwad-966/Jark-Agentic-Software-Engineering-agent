import { JarkAvatar } from './JarkAvatar'

export function WelcomeModal({ onClose }: { onClose: () => void }) {
  const dismiss = () => {
    localStorage.setItem('jark.welcomeSeen', 'true')
    onClose()
  }
  return <div className="modal-backdrop" role="presentation" onClick={dismiss}>
    <div className="welcome-modal welcome-modal-avatar" role="dialog" aria-modal="true" aria-labelledby="welcome-title" onClick={(event) => event.stopPropagation()}>
      <p className="eyebrow welcome-avatar-brand">JARK</p>
      <div className="welcome-avatar-stage">
        <JarkAvatar state="idle" label="Jark" />
      </div>
      <h2 id="welcome-title" className="welcome-avatar-title">Hi, I'm Jark</h2>
      <p className="welcome-avatar-sub">Your evidence-backed Java investigation agent.</p>
      <button className="button primary welcome-avatar-cta" onClick={dismiss}>Get started</button>
    </div>
  </div>
}
