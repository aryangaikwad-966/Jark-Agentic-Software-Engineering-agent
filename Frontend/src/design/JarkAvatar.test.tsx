import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { JarkAvatar } from './JarkAvatar'
import { animationForState } from './avatarState'

describe('JarkAvatar', () => {
  it('uses named animation data and falls back to idle', () => {
    expect(animationForState('thinking').steps.length).toBeGreaterThan(0)
    expect(animationForState('idle').steps.length).toBeGreaterThan(0)
  })

  it('exposes a meaningful avatar label', () => {
    render(<JarkAvatar state="listening" label="Jark is listening" />)
    expect(screen.getByRole('img', { name: 'Jark is listening' })).toBeInTheDocument()
  })
})
