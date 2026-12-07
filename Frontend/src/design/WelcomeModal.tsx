import { useEffect, useState } from 'react'
import type { AvatarState } from '../lib/types'
import { JarkAvatar } from './JarkAvatar'

/**
 * Intro "creation" sequence driven entirely by jark.avatar.json animations.
 * The avatar powers up through a showcase of states — sleeping, waking,
 * curious, thinking, searching, working, excited, celebrate — then settles
 * into idle. Every expression, blink and timing comes from the avatar
 * definition; no frames are hardcoded.
 */
const INTRO_SEQUENCE: Array<{ state: AvatarState; ms: number }> = [
  { state: 'sleeping', ms: 800 },
  { state: 'waking', ms: 1300 },
  { state: 'curious', ms: 800 },
  { state: 'thinking', ms: 1000 },
  { state: 'working', ms: 1000 },
  { state: 'celebrate', ms: 1200 },
]

export function WelcomeModal({ onClose }: { onClose: () => void }) {
  const [step, setStep] = useState(0)
  const state: AvatarState = step < INTRO_SEQUENCE.length
    ? INTRO_SEQUENCE[step].state
    : 'idle'

  useEffect(() => {
    if (step >= INTRO_SEQUENCE.length) return
    const timer = window.setTimeout(() => setStep((current) => current + 1), INTRO_SEQUENCE[step].ms)
    return () => window.clearTimeout(timer)
  }, [step])

  return <div className="modal-backdrop" role="presentation" onClick={onClose}>
    <div className="welcome-modal welcome-modal-avatar" role="dialog" aria-modal="true" aria-labelledby="welcome-title" onClick={(event) => event.stopPropagation()}>
      <p className="eyebrow welcome-avatar-brand">JARK</p>
      <div className="welcome-avatar-stage">
        <JarkAvatar state={state} label="Jark" />
      </div>
      <h2 id="welcome-title" className="welcome-avatar-title">Hi, I'm Jark</h2>
      <p className="welcome-avatar-sub">Your evidence-backed Java investigation agent.</p>
      <button className="button primary welcome-avatar-cta" onClick={onClose}>Get started</button>
    </div>
  </div>
}
