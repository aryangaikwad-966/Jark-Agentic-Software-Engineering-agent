import { useEffect, useState } from 'react'
import type { AvatarState } from '../lib/types'
import { JarkAvatar } from './JarkAvatar'

/**
 * Intro "creation" sequence driven entirely by jark.avatar.json animations:
 * the avatar sleeps with eyes closed, wakes, looks around curiously, then
 * settles into idle. Each state's expressions, blinks and timings come from
 * the avatar definition — no hardcoded frames.
 */
const INTRO_SEQUENCE: Array<{ state: AvatarState; ms: number }> = [
  { state: 'sleeping', ms: 1600 },
  { state: 'waking', ms: 2200 },
  { state: 'curious', ms: 1600 },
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
