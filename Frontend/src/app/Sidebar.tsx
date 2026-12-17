import type { Page } from '../lib/types'
import { JarkAvatar } from '../design/JarkAvatar'

const navigation: Array<{ label: string; page: Page }> = [
  { label: 'Home', page: 'overview' },
  { label: 'Investigation', page: 'investigate' },
  { label: 'Findings', page: 'findings' },
  { label: 'Plans', page: 'plans' },
  { label: 'Execution', page: 'execution' },
  { label: 'Verification', page: 'verification' },
  { label: 'Reports', page: 'reports' },
]

const shortLabels: Partial<Record<Page, string>> = {
  overview: 'Home',
  investigate: 'Debug',
  findings: 'Find',
  plans: 'Plan',
  execution: 'Run',
  verification: 'Verify',
  reports: 'Report',
  history: 'Hist',
  settings: 'Config',
}

export function Sidebar({ page, navigate, open, onClose }: { page: Page; navigate: (page: Page) => void; open: boolean; onClose: () => void }) {
  return <aside id="workspace-navigation" className={`sidebar ${open ? 'is-open' : ''}`} aria-label="Workspace navigation" aria-hidden={!open} inert={!open}>
    <div className="drawer-heading">
      <button className="wordmark" onClick={() => navigate('landing')} aria-label="JARK home"><span className="brand-mark"><JarkAvatar state="idle" label="JARK" scale={0.16} /></span><span className="brand-name">JARK</span></button>
      <button className="icon-button drawer-close" onClick={onClose} aria-label="Close workspace navigation">×</button>
    </div>
    <button className="new-investigation" onClick={() => navigate('investigate')}><span aria-hidden="true">＋</span> New investigation</button>
    <p className="nav-label">Workspace</p>
    <nav>{navigation.map((item) => <button key={item.page} className="nav-item" aria-label={item.label} data-short={shortLabels[item.page]} aria-current={page === item.page ? 'page' : undefined} onClick={() => navigate(item.page)}>{item.label}</button>)}</nav>
    <div className="nav-footer"><button className="nav-item" aria-label="History" data-short={shortLabels.history} onClick={() => navigate('history')}>History</button><button className="nav-item" aria-label="Settings" data-short={shortLabels.settings} onClick={() => navigate('settings')}>Settings</button></div>
  </aside>
}
