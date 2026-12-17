import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { App } from '../app/App'

describe('honest data surfaces', () => {
  beforeEach(() => { window.location.hash = '#landing' })

  it('offers no demo entry point and no demo data labels', () => {
    render(<App />)
    expect(screen.queryByRole('button', { name: 'Explore demo' })).not.toBeInTheDocument()
    expect(screen.queryByText(/DEMO DATA/)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Connect a repository' })).toBeInTheDocument()
  })

  it('shows a connect prompt instead of fabricated metrics on overview', () => {
    window.location.hash = '#overview'
    render(<App />)
    expect(screen.getAllByText('No repository connected').length).toBeGreaterThan(0)
    fireEvent.click(screen.getAllByRole('button', { name: 'Connect a repository' })[0])
    expect(window.location.hash).toBe('#connect')
  })
})
