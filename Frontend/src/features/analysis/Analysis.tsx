import { useEffect, useState } from 'react'
import type { Page, RepositoryStatus } from '../../lib/types'
import { repositoryApi } from '../../lib/api'
import { JarkAvatar } from '../../design/JarkAvatar'

const stages = ['Repository connected', 'Files indexed', 'Java files detected', 'AST analysis', 'Building dependency graph', 'Preparing RAG index', 'Preparing agent tools']
export function Analysis({ repositoryId, navigate, onReady }: { repositoryId?: number; navigate: (page: Page) => void; onReady: (status: RepositoryStatus) => void }) {
  const [status, setStatus] = useState<RepositoryStatus>()
  const [error, setError] = useState<string>()
  useEffect(() => { if (!repositoryId) return; const token = localStorage.getItem('jark.accessToken'); if (!token) return; let active = true; const poll = async () => { try { const next = await repositoryApi.status(repositoryId, token); if (!active) return; setStatus(next); if (next.status === 'READY') { onReady(next); return } if (next.status === 'FAILED') { setError(next.errorMessage ?? 'Analysis failed.'); return } window.setTimeout(poll, 2500) } catch (reason) { if (active) setError(reason instanceof Error ? reason.message : 'Unable to read analysis status.') } }; poll(); return () => { active = false } }, [onReady, repositoryId])
  const demo = !repositoryId
  return <section className="analysis"><JarkAvatar state="working" label="Jark is analyzing the repository" /><div><p className="eyebrow">{demo ? 'DEMO DATA' : 'REPOSITORY ANALYSIS'}</p><h1>{demo ? 'Analysis preview' : 'Analyzing repository'}</h1><ol className="progress-list">{stages.map((stage, index) => <li key={stage} className={status?.status === 'READY' || demo ? 'complete' : index === 0 ? 'active' : ''} style={{ '--step-index': index } as React.CSSProperties}>{status?.status === 'READY' || demo ? '✓' : index === 0 ? '●' : '○'} {stage}</li>)}</ol>{demo ? <button className="button primary" onClick={() => navigate('overview')}>View demo overview</button> : error ? <p className="notice" role="alert">{error}</p> : <p className="muted" role="status">Status: {status?.status ?? 'Waiting for repository registration'}</p>}</div></section>
}
