import { useEffect, useState } from 'react'
import { JarkAvatar } from '../../design/JarkAvatar'
import type { Page } from '../../lib/types'

export function Landing({ navigate }: { navigate: (page: Page) => void }) {
  const [avatarState, setAvatarState] = useState<'sleeping' | 'waking' | 'idle'>('sleeping')
  useEffect(() => { const wake = window.setTimeout(() => setAvatarState('waking'), 650); const idle = window.setTimeout(() => setAvatarState('idle'), 1850); return () => { window.clearTimeout(wake); window.clearTimeout(idle) } }, [])
  return <section className="landing"><JarkAvatar state={avatarState} label={`Jark is ${avatarState}`} /><div><p className="eyebrow">AGENTIC JAVA/Spring CODE INTELLIGENCE</p><h1>Understand. Investigate. Verify.</h1><p className="hero-copy">Evidence-backed repository intelligence and human-approved remediation for Java and Spring teams.</p><div className="actions"><button className="button primary" onClick={() => navigate('connect')}>Connect a repository</button><button className="button secondary" onClick={() => navigate('overview')}>Explore demo</button></div><p className="landing-note">Demo surfaces are clearly marked and never represent a verified result.</p></div></section>
}
