import { useEffect, useMemo, useRef, useState } from 'react'
import type { AvatarState } from '../lib/types'
import { animationForState, avatarData, type AvatarEye } from './avatarState'

const fallbackExpression = avatarData.expressions.neutral

function cssEye(eye: AvatarEye, spacing: number, side: -1 | 1, pointer: { x: number; y: number }, scale: number) {
  const left = (side * spacing / 2 + eye.x) * scale + pointer.x * 6 * scale
  const top = (eye.y + pointer.y * 5) * scale
  return { '--eye-offset-x': `${left}px`, '--eye-offset-y': `${top}px`, '--eye-width': `${eye.width * scale}px`, '--eye-height': `${Math.max(2, eye.height * scale)}px`, '--eye-rotate': `${eye.angle}deg` } as React.CSSProperties
}

export type AvatarTint = { body: string; eyes: string }

export function JarkAvatar({ state = 'idle', label = 'Jark is idle', tint, scale = 1 }: { state?: AvatarState; label?: string; tint?: AvatarTint; scale?: number }) {
  const [expressionName, setExpressionName] = useState('neutral')
  const [blink, setBlink] = useState(false)
  const [pointer, setPointer] = useState({ x: 0, y: 0 })
  const avatarRef = useRef<HTMLDivElement>(null)
  const sequenceTimers = useRef<number[]>([])
  const blinkTimers = useRef<number[]>([])
  const animation = animationForState(state)
  const expression = avatarData.expressions[expressionName] ?? fallbackExpression

  useEffect(() => {
    sequenceTimers.current.forEach(window.clearTimeout)
    sequenceTimers.current = []
    let cancelled = false
    let position = 0
    const play = () => {
      if (cancelled) return
      const step = animation.steps[position % animation.steps.length]
      position += 1
      setExpressionName(step.expression)
      if (animation.playbackMode === 'loop' || position < animation.steps.length) {
        sequenceTimers.current.push(window.setTimeout(play, step.holdMs + step.transitionMs))
      }
    }
    play()
    return () => { cancelled = true; sequenceTimers.current.forEach(window.clearTimeout); sequenceTimers.current = [] }
  }, [animation, state])

  useEffect(() => {
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false
    if (reduced || !animation.blink?.enabled) return
    blinkTimers.current.forEach(window.clearTimeout)
    blinkTimers.current = []
    const schedule = () => {
      const { minIntervalMs, maxIntervalMs, durationMs } = animation.blink!
      blinkTimers.current.push(window.setTimeout(() => {
        setBlink(true)
        blinkTimers.current.push(window.setTimeout(() => setBlink(false), durationMs))
        schedule()
      }, minIntervalMs + Math.random() * (maxIntervalMs - minIntervalMs)))
    }
    blinkTimers.current.push(window.setTimeout(schedule, animation.blink.initialDelayMs))
    return () => { blinkTimers.current.forEach(window.clearTimeout); blinkTimers.current = [] }
  }, [animation])

  const bodyStyle = useMemo(() => ({
    '--avatar-body': tint?.body ?? avatarData.colors.body,
    '--avatar-eye': tint?.eyes ?? avatarData.colors.eyes,
    '--head-x': `${expression.head.x}deg`,
    '--head-y': `${expression.head.y}deg`,
    '--head-z': `${expression.head.z}deg`,
    '--head-perspective': `${expression.perspective * 800}px`,
    '--avatar-width': `${avatarData.body.primary.width}px`,
    '--avatar-height': `${avatarData.body.primary.height}px`,
    '--avatar-depth': `${avatarData.body.primary.depth}px`,
    '--avatar-roundness': String(avatarData.body.primary.roundness),
  } as React.CSSProperties), [expression, tint?.body, tint?.eyes])
  const trackPointer = (event: React.PointerEvent<HTMLDivElement>) => {
    const bounds = avatarRef.current?.getBoundingClientRect()
    if (!bounds) return
    setPointer({ x: Math.max(-1, Math.min(1, (event.clientX - bounds.left - bounds.width / 2) / (bounds.width / 2))), y: Math.max(-1, Math.min(1, (event.clientY - bounds.top - bounds.height / 2) / (bounds.height / 2))) })
  }

  return <div className="avatar-wrap" ref={avatarRef} onPointerMove={trackPointer} style={bodyStyle} role="img" aria-label={label}>
    <div className="avatar-aura" /><div className="avatar-floor" /><div className="avatar-body"><div className="avatar-head">
      <i className="avatar-eye" style={cssEye(expression.eyes.left, expression.eyes.spacing, -1, pointer, scale)} data-blinking={blink} />
      <i className="avatar-eye" style={cssEye(expression.eyes.right, expression.eyes.spacing, 1, pointer, scale)} data-blinking={blink} />
    </div></div>
  </div>
}
