import type { ReactNode } from 'react'
import type { Page } from '../lib/types'
import { Header } from './Header'
import { Sidebar } from './Sidebar'

export function AppLayout({ children, page, navigate, repository }: { children: ReactNode; page: Page; navigate: (page: Page) => void; repository?: string }) {
  return <div className="app-shell"><Sidebar page={page} navigate={navigate} /><div className="workspace"><Header repository={repository} /><main>{children}</main></div></div>
}
