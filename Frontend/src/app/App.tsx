import { useEffect, useState } from 'react'
import { Analysis } from '../features/analysis/Analysis'
import { Connect } from '../features/connect/Connect'
import { Findings } from '../features/findings/Findings'
import { Investigate } from '../features/investigate/Investigate'
import { Landing } from '../features/landing/Landing'
import { Overview } from '../features/overview/Overview'
import { Plans } from '../features/plans/Plans'
import { Execution } from '../features/execution/Execution'
import { Reports } from '../features/reports/Reports'
import { UnavailablePanel } from '../design/UnavailablePanel'
import type { Page, RepositoryStatus } from '../lib/types'
import { AppLayout } from './AppLayout'
import { WelcomeModal } from '../design/WelcomeModal'

const validPages: Page[] = ['landing', 'connect', 'analysis', 'overview', 'investigate', 'findings', 'plans', 'execution', 'verification', 'reports', 'history', 'settings']
function readPage(): Page { const candidate = window.location.hash.slice(1) as Page; return validPages.includes(candidate) ? candidate : 'landing' }

export function App() {
  const [page, setPage] = useState<Page>(readPage)
  const [repositoryId, setRepositoryId] = useState<number>()
  const [repositoryName, setRepositoryName] = useState<string>()
  const [repositoryStatus, setRepositoryStatus] = useState<RepositoryStatus>()
  const [theme, setTheme] = useState<'dark' | 'light'>(() => localStorage.getItem('jark.theme') === 'light' ? 'light' : 'dark')
  const [showWelcome, setShowWelcome] = useState(() => localStorage.getItem('jark.welcomeSeen') !== 'true')
  const closeWelcome = () => { localStorage.setItem('jark.welcomeSeen', 'true'); setShowWelcome(false) }
  const navigate = (next: Page) => { window.location.hash = next; setPage(next) }
  useEffect(() => { const sync = () => setPage(readPage()); window.addEventListener('hashchange', sync); return () => window.removeEventListener('hashchange', sync) }, [])
  useEffect(() => { document.documentElement.dataset.theme = theme; localStorage.setItem('jark.theme', theme) }, [theme])
  const screen = (() => {
    if (page === 'landing') return <Landing navigate={navigate} />
    if (page === 'connect') return <Connect navigate={navigate} onConnected={(id, name) => { setRepositoryId(id); setRepositoryName(name) }} />
    if (page === 'analysis') return <Analysis repositoryId={repositoryId} navigate={navigate} onReady={(status) => { setRepositoryStatus(status); setRepositoryName(status.name); navigate('overview') }} />
    if (page === 'overview') return <Overview repository={repositoryStatus} navigate={navigate} />
    if (page === 'investigate') return <Investigate repositoryId={repositoryId} />
    if (page === 'findings') return <Findings repositoryId={repositoryId} />
    if (page === 'plans') return <Plans repositoryId={repositoryId} />
    if (page === 'execution') return <Execution repositoryId={repositoryId} />
    if (page === 'verification') return <Execution repositoryId={repositoryId} initialTab="verification" />
    if (page === 'reports') return <Reports repositoryId={repositoryId} />
    const details: Record<Exclude<Page, 'landing' | 'connect' | 'analysis' | 'overview' | 'investigate' | 'findings' | 'plans' | 'execution' | 'verification' | 'reports'>, [string, string]> = {
      history: ['History', 'Previous sessions will be shown when a history API is available.'],
      settings: ['Settings', 'Theme and local display preferences will be available here; backend agent settings are not exposed yet.'],
    }
    const [title, detail] = details[page]
    return <UnavailablePanel title={title} detail={detail} />
  })()
  return <>
    <AppLayout page={page} navigate={navigate} repository={repositoryName} theme={theme} toggleTheme={() => setTheme((current) => current === 'dark' ? 'light' : 'dark')} onHelp={() => setShowWelcome(true)}>{screen}</AppLayout>
    {showWelcome && <WelcomeModal onClose={closeWelcome} />}
  </>
}
