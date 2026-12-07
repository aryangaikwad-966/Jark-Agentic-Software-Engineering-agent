import { useMemo, useState } from 'react'
import { JarkAvatar } from '../../design/JarkAvatar'
import { DiffFileView } from '../diff/DiffViewer'
import { parseUnifiedDiff } from '../diff/diffParser'
import type { Remediation, VerificationResult } from '../../lib/types'

export type IdeEvent = { id: number; text: string; tone: 'info' | 'success' | 'error' }

/**
 * IDE-style live remediation view: file tree built from the applied diff,
 * a diff editor pane for the selected file, and a live event console fed by
 * the execution SSE stream.
 */
export function IdeRemediation({ remediation, verification, events, running }: {
  remediation?: Remediation
  verification?: VerificationResult
  events: IdeEvent[]
  running: boolean
}) {
  const files = useMemo(() => parseUnifiedDiff(remediation?.diff), [remediation?.diff])
  const [selectedPath, setSelectedPath] = useState<string>()

  const effectivePath = files.some((file) => file.path === selectedPath)
    ? selectedPath : files[0]?.path
  const selected = files.find((file) => file.path === effectivePath)
  const changedCount = files.reduce((total, file) => total + file.lines.filter((line) => line.kind === 'add' || line.kind === 'del').length, 0)

  return <section className="ide-remediation" aria-label="Live IDE remediation">
    <div className="ide-toolbar">
      <JarkAvatar state={running ? 'thinking' : 'idle'} label={running ? 'Jark is remediating' : 'Jark idle'} />
      <div>
        <p className="eyebrow">LIVE REMEDIATION · {remediation ? `#${remediation.id} · ${remediation.status}` : 'NO REMEDIATION'}</p>
        <h2>{selected?.path ?? 'Select a changed file'}</h2>
      </div>
      <div className="ide-stats">
        <span>{files.length} file{files.length === 1 ? '' : 's'}</span>
        <span>{changedCount} changed lines</span>
        {verification && <span className={`status-chip status-${verification.status === 'PASSED' ? 'supported' : 'rejected'}`}>{verification.status}</span>}
      </div>
    </div>
    <div className="ide-body">
      <aside className="ide-explorer" aria-label="Changed files">
        <p className="eyebrow">CHANGED FILES</p>
        {files.map((file) => (
          <button key={file.path} className={`tree-item ${file.path === effectivePath ? 'selected' : ''}`} onClick={() => setSelectedPath(file.path)}>
            <span className={`diff-status diff-status-${file.status}`}>{file.status === 'added' ? 'A' : file.status === 'deleted' ? 'D' : 'M'}</span>
            {file.path}
          </button>
        ))}
        {!files.length && <p className="muted">No changed files yet — the diff appears here as remediation is applied.</p>}
      </aside>
      <div className="ide-editor">
        {selected
          ? <div className="diff-viewer"><DiffFileView file={selected} /></div>
          : <div className="empty-state"><h2>No diff to display</h2><p>Approve and run a plan to watch remediation edits stream into this workspace.</p></div>}
      </div>
      <aside className="ide-console" aria-label="Live console">
        <p className="eyebrow">LIVE CONSOLE</p>
        {events.length ? events.map((event) => (
          <p className={`activity-event ${event.tone}`} key={event.id}>{event.text}</p>
        )) : <p className="muted">Console is quiet — remediation and verification events will stream here.</p>}
      </aside>
    </div>
  </section>
}
