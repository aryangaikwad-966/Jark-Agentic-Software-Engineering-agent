import { useEffect, useState } from 'react'
import { repositoryApi } from '../../lib/api'
import type { Page, RepositoryInfo } from '../../lib/types'
import { Login } from '../auth/Login'

export function Connect({ navigate, onConnected, onSessionChange }: { navigate: (page: Page) => void; onConnected: (repository: RepositoryInfo) => void; onSessionChange: () => void }) {
  const [url, setUrl] = useState('')
  const [branch, setBranch] = useState('main')
  const [message, setMessage] = useState<string>()
  const [loading, setLoading] = useState(false)
  const [authenticated, setAuthenticated] = useState(() => Boolean(localStorage.getItem('jark.accessToken')))
  const [repositories, setRepositories] = useState<RepositoryInfo[]>([])

  useEffect(() => {
    const token = localStorage.getItem('jark.accessToken')
    if (!token) return
    void repositoryApi.list(token).then(setRepositories).catch(() => setRepositories([]))
  }, [authenticated])

  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setMessage(undefined)
    const token = localStorage.getItem('jark.accessToken')
    if (!token) { setMessage('Sign in is required before connecting a real repository.'); return }
    try {
      setLoading(true)
      const repository = await repositoryApi.register(url, branch, token)
      onConnected(repository)
      navigate('analysis')
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Repository connection failed.') } finally { setLoading(false) }
  }

  return <section className="narrow-page">
    <p className="eyebrow">REPOSITORY</p><h1>Connect a repository</h1>
    <p>Analysis and execution occur in an isolated environment.</p>
    {authenticated ? <>
      {repositories.length > 0 && (
        <div className="panel">
          <h2>Your repositories</h2>
          {repositories.map((repo) => (
            <div className="finding-card" key={repo.id}>
              <div>
                <p className="eyebrow">{repo.status}</p>
                <h2>{repo.name}</h2>
                <p className="mono">{repo.url} · {repo.branch}</p>
              </div>
              <button className="button secondary" onClick={() => { onConnected(repo); navigate('analysis') }}>Open</button>
            </div>
          ))}
        </div>
      )}
      <form className="form-card" onSubmit={submit}>
        <label>Repository URL<input required value={url} onChange={(event) => setUrl(event.target.value)} placeholder="https://github.com/org/repository.git" /></label>
        <label>Branch<input required value={branch} onChange={(event) => setBranch(event.target.value)} /></label>
        <button className="button primary" disabled={loading}>{loading ? 'Connecting…' : 'Analyze repository'}</button>
      </form>
      <div className="actions">
        <button className="button secondary" type="button" onClick={() => setMessage('GitHub OAuth is not connected to the backend yet.')}>Connect GitHub</button>
        <button className="button secondary" type="button" onClick={() => setMessage('Repository upload is not supported by the current backend.')}>Upload repository</button>
      </div>
    </> : <Login onAuthenticated={() => { setAuthenticated(true); onSessionChange() }} />}
    {message && <p className="notice" role="status">{message}</p>}
  </section>
}
