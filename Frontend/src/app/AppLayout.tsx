import type { ReactNode } from 'react'
import type { Page } from '../lib/types'
import { Header } from './Header'
import { Sidebar } from './Sidebar'

export function AppLayout({ children, page, navigate, repository, theme, toggleTheme, onHelp }: { children: ReactNode; page: Page; navigate: (page: Page) => void; repository?: string; theme: 'dark' | 'light'; toggleTheme: () => void; onHelp?: () => void }) {
  return <div className="app-shell"><Sidebar page={page} navigate={navigate} /><div className="workspace"><Header repository={repository} theme={theme} toggleTheme={toggleTheme} onHelp={onHelp} /><main><div className="page-transition" key={page}>{children}</div></main></div></div>
}
