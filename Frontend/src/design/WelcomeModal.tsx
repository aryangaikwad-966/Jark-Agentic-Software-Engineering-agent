import { useEffect, useState, type CSSProperties } from 'react'
import type { AvatarState } from '../lib/types'
import { JarkAvatar } from './JarkAvatar'

/**
 * Intro "creation" sequence driven entirely by jark.avatar.json animations.
 * The avatar powers up through a showcase of states — sleeping, waking,
 * curious — then settles into idle. Every expression, blink and timing
 * comes from the avatar definition; no frames are hardcoded.
 */
const INTRO_SEQUENCE: Array<{ state: AvatarState; ms: number }> = [
  { state: 'sleeping', ms: 200 },
  { state: 'waking', ms: 200 },
  { state: 'curious', ms: 100 },
]

/** Deterministic burst particles — black dots with a few accent sparks. */
const BURST_PARTICLES = Array.from({ length: 16 }, (_, i) => {
  const angle = (i / 16) * Math.PI * 2 + (i % 3) * 0.22
  const distance = 90 + ((i * 53) % 110)
  return {
    tx: Math.cos(angle) * distance,
    ty: Math.sin(angle) * distance,
    accent: i % 5 === 0,
  }
})

type Phase = 'dot' | 'burst' | 'logo'

export function WelcomeModal({ onClose }: { onClose: () => void }) {
  const [phase, setPhase] = useState<Phase>('dot')
  const [step, setStep] = useState(0)
  const state: AvatarState = step < INTRO_SEQUENCE.length
    ? INTRO_SEQUENCE[step].state
    : 'idle'

  useEffect(() => {
    const burst = window.setTimeout(() => setPhase('burst'), 280)
    const logo = window.setTimeout(() => setPhase('logo'), 640)
    return () => { window.clearTimeout(burst); window.clearTimeout(logo) }
  }, [])

  useEffect(() => {
    if (phase !== 'logo' || step >= INTRO_SEQUENCE.length) return
    const timer = window.setTimeout(() => setStep((current) => current + 1), INTRO_SEQUENCE[step].ms)
    return () => window.clearTimeout(timer)
  }, [phase, step])

  return <div className="modal-backdrop" role="presentation" onClick={onClose}>
    <div className="welcome-modal welcome-modal-avatar" role="dialog" aria-modal="true" aria-labelledby="welcome-title" onClick={(event) => event.stopPropagation()}>
      <p className="eyebrow welcome-avatar-brand">JARK</p>
      <div className="welcome-avatar-stage">
        {phase === 'dot' && <div className="jark-dot" aria-hidden="true" />}
        {phase === 'burst' && (
          <div className="jark-burst" aria-hidden="true">
            <i className="jark-ring" />
            {BURST_PARTICLES.map((p, i) => (
              <i key={i} className={p.accent ? 'accent' : ''}
                style={{ '--tx': `${p.tx}px`, '--ty': `${p.ty}px` } as CSSProperties} />
            ))}
          </div>
        )}
        {phase === 'logo' && <JarkAvatar state={state} label="Jark" />}
      </div>
      <h2 id="welcome-title" className="welcome-avatar-title">Hi, I'm Jark</h2>
      <p className="welcome-avatar-sub">Your evidence-backed Java investigation agent.</p>
      <button className="button primary welcome-avatar-cta" onClick={onClose}>Get started</button>
    </div>
  </div>
}
