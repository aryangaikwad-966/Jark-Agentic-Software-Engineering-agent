import { useState } from 'react'
import { authApi } from '../../lib/api'

export function Login({ onAuthenticated }: { onAuthenticated: () => void }) {
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string>()
  const [loading, setLoading] = useState(false)
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setError(undefined)
    try {
      setLoading(true)
      const session = mode === 'register'
        ? await authApi.register(username, email, password)
        : await authApi.login(username, password)
      localStorage.setItem('jark.accessToken', session.accessToken)
      localStorage.setItem('jark.username', session.username)
      localStorage.setItem('jark.userId', String(session.userId))
      onAuthenticated()
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Authentication failed.')
    } finally { setLoading(false) }
  }
  return <form className="form-card" onSubmit={submit}>
    <p className="eyebrow">{mode === 'register' ? 'CREATE ACCOUNT' : 'SIGN IN REQUIRED'}</p>
    <h2>{mode === 'register' ? 'Create your Jark account' : 'Connect your Jark account'}</h2>
    <label>Username<input required autoComplete="username" value={username} onChange={(event) => setUsername(event.target.value)} /></label>
    {mode === 'register' && <label>Email<input required type="email" autoComplete="email" value={email} onChange={(event) => setEmail(event.target.value)} /></label>}
    <label>Password<input required type="password" autoComplete={mode === 'register' ? 'new-password' : 'current-password'} minLength={mode === 'register' ? 12 : undefined} value={password} onChange={(event) => setPassword(event.target.value)} /></label>
    {mode === 'register' && <p className="muted">Password must be at least 12 characters.</p>}
    <button className="button primary" disabled={loading}>{loading ? 'Please wait…' : mode === 'register' ? 'Create account' : 'Sign in'}</button>
    <button className="button secondary" type="button" onClick={() => { setMode(mode === 'register' ? 'login' : 'register'); setError(undefined) }}>
      {mode === 'register' ? 'Already have an account? Sign in' : "Don't have an account? Register"}
    </button>
    {error && <p className="notice" role="alert">{error}</p>}
  </form>
}
