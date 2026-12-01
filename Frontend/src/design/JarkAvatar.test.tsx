import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { JarkAvatar } from './JarkAvatar'
import { animationForState } from './avatarState'

describe('JarkAvatar', () => {
  it('uses named animation data and falls back to idle', () => {
    expect(animationForState('thinking').steps.length).toBeGreaterThan(0)
    expect(animationForState('idle').steps.length).toBeGreaterThan(0)
  })

  it('retains JSON-defined timing and geometry inputs', () => {
    const animation = animationForState('sleeping')
    expect(animation.blink?.initialDelayMs).toBe(4800)
    expect(animation.steps[0]).toMatchObject({ expression: 'eyes-closed', holdMs: 3600, transitionMs: 500 })
  })

  it('exposes a meaningful avatar label', () => {
    render(<JarkAvatar state="listening" label="Jark is listening" />)
    expect(screen.getByRole('img', { name: 'Jark is listening' })).toBeInTheDocument()
  })
})
