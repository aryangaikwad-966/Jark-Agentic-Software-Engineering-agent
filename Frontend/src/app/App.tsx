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
import { History } from '../features/history/History'
import { Settings } from '../features/settings/Settings'
import { UnavailablePanel } from '../design/UnavailablePanel'
import type { Page, RepositoryInfo, RepositoryStatus } from '../lib/types'
import { AppLayout } from './AppLayout'
import { WelcomeModal } from '../design/WelcomeModal'

const validPages: Page[] = ['landing', 'connect', 'analysis', 'overview', 'investigate', 'findings', 'plans', 'execution', 'verification', 'reports', 'history', 'settings']
function readPage(): Page { const candidate = window.location.hash.slice(1) as Page; return validPages.includes(candidate) ? candidate : 'landing' }

export function App() {
  const [page, setPage] = useState<Page>(readPage)
  const [repository, setRepository] = useState<RepositoryInfo | undefined>(() => {
    try { return JSON.parse(localStorage.getItem('jark.activeRepository') ?? '') as RepositoryInfo } catch { return undefined }
  })
  const [repositoryStatus, setRepositoryStatus] = useState<RepositoryStatus>()
  const [selectedInvestigationId, setSelectedInvestigationId] = useState<number>()
  const [username, setUsername] = useState(() => localStorage.getItem('jark.username') ?? undefined)
  const [theme, setTheme] = useState<'dark' | 'light'>(() => localStorage.getItem('jark.theme') === 'light' ? 'light' : 'dark')
  const [showWelcome, setShowWelcome] = useState(() => localStorage.getItem('jark.welcomeSeen') !== 'true')
  const closeWelcome = () => setShowWelcome(false)
  const navigate = (next: Page) => { window.location.hash = next; setPage(next) }
  useEffect(() => { const sync = () => setPage(readPage()); window.addEventListener('hashchange', sync); return () => window.removeEventListener('hashchange', sync) }, [])
  useEffect(() => { document.documentElement.dataset.theme = theme; localStorage.setItem('jark.theme', theme) }, [theme])
  useEffect(() => { if (repository) localStorage.setItem('jark.activeRepository', JSON.stringify(repository)); else localStorage.removeItem('jark.activeRepository') }, [repository])
  const selectRepository = (next: RepositoryInfo) => {
    setRepository(next)
    setRepositoryStatus(undefined)
    setSelectedInvestigationId(undefined)
  }
  const signOut = () => {
    for (const key of ['jark.accessToken', 'jark.username', 'jark.userId', 'jark.activeRepository']) localStorage.removeItem(key)
    setUsername(undefined); setRepository(undefined); setRepositoryStatus(undefined); setSelectedInvestigationId(undefined); navigate('landing')
  }
  const screen = (() => {
    if (page === 'landing') return <Landing navigate={navigate} />
    if (page === 'connect') return <Connect navigate={navigate} onConnected={selectRepository} onSessionChange={() => setUsername(localStorage.getItem('jark.username') ?? undefined)} />
    if (page === 'analysis') return <Analysis repositoryId={repository?.id} navigate={navigate} onReady={(status) => { setRepositoryStatus(status); setRepository((current) => current ? { ...current, name: status.name, status: status.status, updatedAt: status.lastUpdatedAt } : current); navigate('overview') }} />
    if (page === 'overview') return <Overview repositoryId={repository?.id} repository={repositoryStatus} navigate={navigate} />
    if (page === 'investigate') return <Investigate
      repositoryId={repository?.id}
      investigationId={selectedInvestigationId}
      onNewInvestigation={() => setSelectedInvestigationId(undefined)}
    />
    if (page === 'findings') return <Findings repositoryId={repository?.id} navigate={navigate} />
    if (page === 'plans') return <Plans repositoryId={repository?.id} />
    if (page === 'execution') return <Execution repositoryId={repository?.id} />
    if (page === 'verification') return <Execution repositoryId={repository?.id} initialTab="verification" />
    if (page === 'reports') return <Reports repositoryId={repository?.id} investigationId={selectedInvestigationId} />
    if (page === 'history') return <History
      repositoryId={repository?.id}
      onOpenInvestigation={(id) => { setSelectedInvestigationId(id); navigate('investigate') }}
      onOpenReport={(id) => { setSelectedInvestigationId(id); navigate('reports') }}
    />
    if (page === 'settings') return <Settings
      repositoryId={repository?.id}
      navigate={navigate}
      onRepositorySelected={(next) => { selectRepository(next); navigate('overview') }}
      onActiveRepositoryRemoved={() => { setRepository(undefined); setRepositoryStatus(undefined); navigate('connect') }}
    />
    return <UnavailablePanel title="Page" detail="This page is not available yet." />
  })()
  return <>
    <AppLayout page={page} navigate={navigate} repository={repository?.name} repositoryStatus={repositoryStatus?.status ?? repository?.status} username={username} theme={theme} toggleTheme={() => setTheme((current) => current === 'dark' ? 'light' : 'dark')} onHelp={() => setShowWelcome(true)} onSignOut={username ? signOut : undefined}>{screen}</AppLayout>
    {showWelcome && <WelcomeModal onClose={closeWelcome} />}
  </>
}
