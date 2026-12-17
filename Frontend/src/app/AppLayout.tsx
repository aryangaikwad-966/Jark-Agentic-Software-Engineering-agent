import { useEffect, useState, type ReactNode } from 'react'
import type { Page } from '../lib/types'
import { Header } from './Header'
import { Sidebar } from './Sidebar'

export function AppLayout({ children, page, navigate, repository, repositoryStatus, username, theme, toggleTheme, onHelp, onSignOut }: { children: ReactNode; page: Page; navigate: (page: Page) => void; repository?: string; repositoryStatus?: string; username?: string; theme: 'dark' | 'light'; toggleTheme: () => void; onHelp?: () => void; onSignOut?: () => void }) {
  const [navigationOpen, setNavigationOpen] = useState(false)
  useEffect(() => {
    if (!navigationOpen) return
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setNavigationOpen(false)
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [navigationOpen])
  const navigateFromDrawer = (next: Page) => {
    navigate(next)
    setNavigationOpen(false)
  }
  return <div className="app-shell">
    <div className={`nav-backdrop ${navigationOpen ? 'is-visible' : ''}`} onClick={() => setNavigationOpen(false)} aria-hidden="true" />
    <Sidebar page={page} navigate={navigateFromDrawer} open={navigationOpen} onClose={() => setNavigationOpen(false)} />
    <div className="workspace">
      <Header repository={repository} repositoryStatus={repositoryStatus} username={username} theme={theme} toggleTheme={toggleTheme} onHelp={onHelp} onSignOut={onSignOut} navigationOpen={navigationOpen} onToggleNavigation={() => setNavigationOpen((open) => !open)} />
      <main><div className="page-transition" key={page}>{children}</div></main>
    </div>
  </div>
}
