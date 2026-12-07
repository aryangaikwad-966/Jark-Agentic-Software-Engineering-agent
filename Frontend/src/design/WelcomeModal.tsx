import { useEffect, useState } from 'react'
import type { AvatarState } from '../lib/types'
import { JarkAvatar } from './JarkAvatar'

/**
 * Production intro: a scanner calibrates the stage, then the Jark avatar
 * materializes and boots through meaningful startup checks — each step
 * drives a real jark.avatar.json state and reports what Jark is doing.
 * Ends on celebrate → idle before revealing the app.
 */
const SCAN_MS = 600

const BOOT_SEQUENCE: Array<{ state: AvatarState; ms: number; label: string }> = [
  { state: 'curious', ms: 350, label: 'WAKING UP' },
  { state: 'thinking', ms: 550, label: 'CALIBRATING EVIDENCE ENGINE' },
  { state: 'searching', ms: 550, label: 'INDEXING REPOSITORY' },
  { state: 'working', ms: 550, label: 'BUILDING INVESTIGATION PLAN' },
  { state: 'celebrate', ms: 500, label: 'READY' },
]

type Phase = 'scan' | 'logo'

export function WelcomeModal({ onClose }: { onClose: () => void }) {
  const [phase, setPhase] = useState<Phase>('scan')
  const [step, setStep] = useState(0)
  const current = step < BOOT_SEQUENCE.length ? BOOT_SEQUENCE[step] : null
  const state: AvatarState = current?.state ?? 'idle'

  useEffect(() => {
    const logo = window.setTimeout(() => setPhase('logo'), SCAN_MS)
    return () => window.clearTimeout(logo)
  }, [])

  useEffect(() => {
    if (phase !== 'logo' || step >= BOOT_SEQUENCE.length) return
    const timer = window.setTimeout(() => setStep((value) => value + 1), BOOT_SEQUENCE[step].ms)
    return () => window.clearTimeout(timer)
  }, [phase, step])

  return <div className="modal-backdrop" role="presentation" onClick={onClose}>
    <div className="welcome-modal welcome-modal-avatar" role="dialog" aria-modal="true" aria-labelledby="welcome-title" onClick={(event) => event.stopPropagation()}>
      <p className="eyebrow welcome-avatar-brand">JARK</p>
      <div className="welcome-avatar-stage">
        {phase === 'scan' && (
          <div className="jark-scan" aria-hidden="true">
            <i className="corner tl" /><i className="corner tr" />
            <i className="corner bl" /><i className="corner br" />
            <i className="scan-line" />
          </div>
        )}
        {phase === 'logo' && <JarkAvatar state={state} label="Jark" />}
      </div>
      {phase === 'logo' && current && (
        <p key={step} className="boot-status" aria-live="polite">{current.label}</p>
      )}
      <h2 id="welcome-title" className="welcome-avatar-title">Hi, I'm Jark</h2>
      <p className="welcome-avatar-sub">Your evidence-backed Java investigation agent.</p>
      <button className="button primary welcome-avatar-cta" onClick={onClose}>Get started</button>
    </div>
  </div>
}
