import { useEffect, useMemo, useRef, useState } from 'react'
import type { AvatarState } from '../lib/types'
import { animationForState, avatarData, type AvatarEye } from './avatarState'

const fallbackExpression = avatarData.expressions.neutral
const jarkColors = { body: '#050807', eyes: '#00ff9c' }

function cssEye(eye: AvatarEye, spacing: number, side: -1 | 1, scale: number) {
  const left = (side * spacing / 2 + eye.x) * scale
  const top = eye.y * scale
  return { '--eye-offset-x': `${left}px`, '--eye-offset-y': `${top}px`, '--eye-width': `${eye.width * scale}px`, '--eye-height': `${Math.max(2, eye.height * scale)}px`, '--eye-rotate': `${eye.angle}deg` } as React.CSSProperties
}

export type AvatarTint = { body: string; eyes: string }

export function JarkAvatar({ state = 'idle', label = 'Jark is idle', tint, scale = 1 }: { state?: AvatarState; label?: string; tint?: AvatarTint; scale?: number }) {
  const [expressionName, setExpressionName] = useState('neutral')
  const [transitionMs, setTransitionMs] = useState(0)
  const [blink, setBlink] = useState(false)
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
      setTransitionMs(step.transitionMs)
      if (animation.playbackMode === 'loop' || position < animation.steps.length) {
        sequenceTimers.current.push(window.setTimeout(play, step.holdMs + step.transitionMs))
      }
    }
    play()
    return () => { cancelled = true; sequenceTimers.current.forEach(window.clearTimeout); sequenceTimers.current = [] }
  }, [animation, state])

  useEffect(() => {
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false
    blinkTimers.current.forEach(window.clearTimeout)
    blinkTimers.current = []
    blinkTimers.current.push(window.setTimeout(() => setBlink(false), 0))
    const blinkAnimation = animation.blink
    const clearTimers = () => {
      blinkTimers.current.forEach(window.clearTimeout)
      blinkTimers.current = []
    }
    if (reduced || !blinkAnimation?.enabled) return clearTimers
    const schedule = (delayMs: number) => {
      blinkTimers.current.push(window.setTimeout(() => {
        setBlink(true)
        blinkTimers.current.push(window.setTimeout(() => setBlink(false), blinkAnimation.durationMs))
        const { minIntervalMs, maxIntervalMs } = blinkAnimation
        schedule(minIntervalMs + Math.random() * (maxIntervalMs - minIntervalMs))
      }, delayMs))
    }
    schedule(blinkAnimation.initialDelayMs)
    return clearTimers
  }, [animation])

  const bodyStyle = useMemo(() => ({
    '--avatar-body': tint?.body ?? jarkColors.body,
    '--avatar-eye': tint?.eyes ?? jarkColors.eyes,
    '--head-x': `${expression.head.x}deg`,
    '--head-y': `${expression.head.y}deg`,
    '--head-z': `${expression.head.z}deg`,
    '--head-perspective': `${expression.perspective * 800}px`,
    '--avatar-transition': `${transitionMs}ms`,
    '--avatar-width': `${avatarData.body.primary.width}px`,
    '--avatar-height': `${avatarData.body.primary.height}px`,
    '--avatar-ratio': String(avatarData.body.primary.width / avatarData.body.primary.height),
    '--avatar-depth': `${avatarData.body.primary.depth}px`,
    '--avatar-roundness': String(avatarData.body.primary.roundness),
  } as React.CSSProperties), [expression, tint?.body, tint?.eyes, transitionMs])
  return <div className="avatar-wrap" style={bodyStyle} role="img" aria-label={label}>
    <div className="avatar-aura" /><div className="avatar-floor" /><div className="avatar-body" data-motion={expression.motion.body}><div className="avatar-head">
      <i className="avatar-eye" style={cssEye(expression.eyes.left, expression.eyes.spacing, -1, scale)} data-blinking={blink} data-motion={expression.motion.eyes} />
      <i className="avatar-eye" style={cssEye(expression.eyes.right, expression.eyes.spacing, 1, scale)} data-blinking={blink} data-motion={expression.motion.eyes} />
    </div></div>
  </div>
}
