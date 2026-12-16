import type { ReactNode } from 'react'
import type { Page } from '../lib/types'
import { Header } from './Header'
import { Sidebar } from './Sidebar'

export function AppLayout({ children, page, navigate, repository, repositoryStatus, username, theme, toggleTheme, onHelp, onSignOut }: { children: ReactNode; page: Page; navigate: (page: Page) => void; repository?: string; repositoryStatus?: string; username?: string; theme: 'dark' | 'light'; toggleTheme: () => void; onHelp?: () => void; onSignOut?: () => void }) {
  return <div className="app-shell"><Sidebar page={page} navigate={navigate} /><div className="workspace"><Header repository={repository} repositoryStatus={repositoryStatus} username={username} theme={theme} toggleTheme={toggleTheme} onHelp={onHelp} onSignOut={onSignOut} /><main><div className="page-transition" key={page}>{children}</div></main></div></div>
}
