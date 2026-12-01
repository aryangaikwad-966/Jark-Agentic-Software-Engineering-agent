export function Header({ repository, theme, toggleTheme }: { repository?: string; theme: 'dark' | 'light'; toggleTheme: () => void }) {
  return <header className="topbar"><span className="crumb">Jark</span><span className="repository-pill">{repository ?? 'No repository connected'}</span><span className="topbar-spacer" /><button className="theme-toggle" onClick={toggleTheme} aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} theme`}>{theme === 'dark' ? 'Light' : 'Dark'}</button><span className="status-pill"><i />{repository ? 'Ready' : 'Sleeping'}</span></header>
}
