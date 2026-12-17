import { useEffect, useState } from 'react'
import { repositoryApi } from '../../lib/api'
import type { Page, RepositoryInfo } from '../../lib/types'

export function Settings({ repositoryId, navigate, onRepositorySelected, onActiveRepositoryRemoved }: {
  repositoryId?: number
  navigate: (page: Page) => void
  onRepositorySelected: (repository: RepositoryInfo) => void
  onActiveRepositoryRemoved: () => void
}) {
  const [repositories, setRepositories] = useState<RepositoryInfo[]>([])
  const [message, setMessage] = useState<string>()
  const [loading, setLoading] = useState(false)
  const token = localStorage.getItem('jark.accessToken')

  const load = () => {
    if (!token) return
    void repositoryApi.list(token).then(setRepositories).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load repositories.'))
  }
  useEffect(load, [token])

  const remove = async (repo: RepositoryInfo) => {
    if (!token) return
    if (!window.confirm(`Delete repository "${repo.name}"? This removes its investigations, findings, plans and reports.`)) return
    try {
      setLoading(true); setMessage(undefined)
      await repositoryApi.remove(repo.id, token)
      setRepositories((current) => current.filter((item) => item.id !== repo.id))
      if (repo.id === repositoryId) {
        onActiveRepositoryRemoved()
      }
      setMessage(`Deleted ${repo.name}.`)
    } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Unable to delete repository.') } finally { setLoading(false) }
  }

  return <section className="page">
    <div className="page-heading">
      <div><p className="eyebrow">SETTINGS</p><h1>Repositories & preferences</h1><p>Manage connected repositories. Theme is stored locally in your browser.</p></div>
    </div>
    {message && <p className="notice" role="status">{message}</p>}
    {!token ? <div className="empty-state"><h2>Sign in to manage repositories.</h2><button className="button secondary" onClick={() => navigate('connect')}>Go to Connect</button></div> : (
      <div className="panel">
        <h2>Connected repositories</h2>
        {repositories.length ? repositories.map((repo) => (
          <div className="finding-card" key={repo.id}>
            <div>
              <p className="eyebrow">{repo.id === repositoryId ? 'ACTIVE · ' : ''}{repo.status}</p>
              <h2>{repo.name}</h2>
              <p className="mono">{repo.url} · {repo.branch} · added {new Date(repo.createdAt).toLocaleDateString()}</p>
            </div>
            <div className="actions">
              {repo.id !== repositoryId && <button className="button secondary" onClick={() => onRepositorySelected(repo)}>Switch</button>}
              <button className="button secondary" disabled={loading} onClick={() => remove(repo)}>Delete</button>
            </div>
          </div>
        )) : <p className="muted">No repositories connected yet.</p>}
      </div>
    )}
    <div className="panel">
      <h2>Preferences</h2>
      <p className="muted">Theme: {document.documentElement.dataset.theme ?? 'dark'} — toggle it from the topbar. Agent model configuration is managed server-side under <code>jark.llm.models</code>.</p>
    </div>
  </section>
}
