import { useState } from 'react'
import { authApi } from '../../lib/api'

export function Login({ onAuthenticated }: { onAuthenticated: () => void }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string>()
  const [loading, setLoading] = useState(false)
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setError(undefined)
    try { setLoading(true); const session = await authApi.login(username, password); localStorage.setItem('jark.accessToken', session.accessToken); localStorage.setItem('jark.username', session.username); localStorage.setItem('jark.userId', String(session.userId)); onAuthenticated() } catch (reason) { setError(reason instanceof Error ? reason.message : 'Sign in failed.') } finally { setLoading(false) }
  }
  return <form className="form-card" onSubmit={submit}><p className="eyebrow">SIGN IN REQUIRED</p><h2>Connect your Jark account</h2><label>Username<input required autoComplete="username" value={username} onChange={(event) => setUsername(event.target.value)} /></label><label>Password<input required type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} /></label><button className="button primary" disabled={loading}>{loading ? 'Signing in…' : 'Sign in'}</button>{error && <p className="notice" role="alert">{error}</p>}</form>
}
