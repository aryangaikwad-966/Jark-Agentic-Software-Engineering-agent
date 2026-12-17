import { JarkAvatar } from '../design/JarkAvatar'

export function Header({ repository, repositoryStatus, username, theme, toggleTheme, onHelp, onSignOut, navigationOpen, onToggleNavigation }: { repository?: string; repositoryStatus?: string; username?: string; theme: 'dark' | 'light'; toggleTheme: () => void; onHelp?: () => void; onSignOut?: () => void; navigationOpen: boolean; onToggleNavigation: () => void }) {
  const status = repository ? (repositoryStatus ?? 'Connecting') : 'Sleeping'
  return <header className="topbar">
    <button className="icon-button nav-toggle" onClick={onToggleNavigation} aria-label={navigationOpen ? 'Close workspace navigation' : 'Open workspace navigation'} aria-expanded={navigationOpen} aria-controls="workspace-navigation">☰</button>
    <div className="topbar-title"><span className="topbar-avatar"><JarkAvatar state={!repository || status === 'READY' ? 'idle' : 'thinking'} label="JARK avatar" scale={0.14} /></span><span className="crumb">JARK</span><span className="topbar-divider" /><span className="repository-pill" title={repository}>{repository ?? 'No repository connected'}</span></div>
    <span className="topbar-spacer" />{username && <span className="user-pill" title={username}>{username}</span>}<span className="status-pill"><i className={status === 'READY' ? '' : 'is-pending'} />{status}</span>{onHelp && <button className="icon-button help-toggle" onClick={onHelp} aria-label="Open JARK guide">?</button>}<button className="icon-button" onClick={toggleTheme} aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} theme`}>{theme === 'dark' ? '◐' : '◑'}</button>{onSignOut && <button className="icon-button sign-out" onClick={onSignOut} aria-label="Sign out">↪</button>}
  </header>
}
