export function Header({ repository }: { repository?: string }) {
  return <header className="topbar"><span className="crumb">Jark</span><span className="repository-pill">{repository ?? 'No repository connected'}</span><span className="topbar-spacer" /><span className="status-pill"><i />{repository ? 'Ready' : 'Sleeping'}</span></header>
}
