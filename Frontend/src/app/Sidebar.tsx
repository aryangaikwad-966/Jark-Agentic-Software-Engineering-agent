import type { Page } from '../lib/types'

const navigation: Array<{ label: string; page: Page }> = [
  { label: 'Overview', page: 'overview' },
  { label: 'Investigate', page: 'investigate' },
  { label: 'Findings', page: 'findings' },
  { label: 'Plans', page: 'plans' },
  { label: 'Execution', page: 'execution' },
  { label: 'Verification', page: 'verification' },
  { label: 'Reports', page: 'reports' },
]

export function Sidebar({ page, navigate }: { page: Page; navigate: (page: Page) => void }) {
  return <aside className="sidebar" aria-label="Primary navigation">
    <button className="wordmark" onClick={() => navigate('landing')} aria-label="Jark home"><span />Jark</button>
    <p className="nav-label">Repository</p>
    <nav>{navigation.map((item) => <button key={item.page} className="nav-item" aria-current={page === item.page ? 'page' : undefined} onClick={() => navigate(item.page)}>{item.label}</button>)}</nav>
    <div className="nav-footer"><button className="nav-item" onClick={() => navigate('history')}>History</button><button className="nav-item" onClick={() => navigate('settings')}>Settings</button></div>
  </aside>
}
