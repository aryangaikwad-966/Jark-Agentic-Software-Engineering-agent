import { act, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { JarkAvatar } from './JarkAvatar'
import { animationForState } from './avatarState'

afterEach(() => {
  vi.useRealTimers()
})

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

  it('blinks at the configured initial delay', () => {
    vi.useFakeTimers()
    const { container } = render(<JarkAvatar state="sleeping" />)
    const eye = container.querySelector<HTMLElement>('.avatar-eye')
    if (!eye) throw new Error('JARK avatar eye is missing.')

    expect(eye).toHaveAttribute('data-blinking', 'false')
    act(() => vi.advanceTimersByTime(4799))
    expect(eye).toHaveAttribute('data-blinking', 'false')
    act(() => vi.advanceTimersByTime(1))
    expect(eye).toHaveAttribute('data-blinking', 'true')
    act(() => vi.advanceTimersByTime(420))
    expect(eye).toHaveAttribute('data-blinking', 'false')
  })

  it('cycles eye expression geometry from the animation data', () => {
    vi.useFakeTimers()
    const { container } = render(<JarkAvatar state="sleeping" />)
    const eye = container.querySelector<HTMLElement>('.avatar-eye')
    if (!eye) throw new Error('JARK avatar eye is missing.')
    const initialWidth = eye.style.getPropertyValue('--eye-width')

    act(() => vi.advanceTimersByTime(4100))

    expect(eye.style.getPropertyValue('--eye-width')).not.toBe(initialWidth)
  })
})
