import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { App } from '../app/App'

describe('primary demo flow', () => {
  beforeEach(() => { window.location.hash = '#landing' })

  it('keeps dashboard sample information labelled as demo data', async () => {
    render(<App />)
    fireEvent.click(screen.getByRole('button', { name: 'Explore demo' }))
    await waitFor(() => expect(screen.getByText('payment-service')).toBeInTheDocument())
    expect(screen.getAllByText(/DEMO DATA/).length).toBeGreaterThan(0)
    expect(screen.queryByText('VERIFIED')).not.toBeInTheDocument()
  })
})
