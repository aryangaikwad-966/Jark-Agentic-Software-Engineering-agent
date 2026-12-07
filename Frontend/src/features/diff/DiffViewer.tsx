import { parseUnifiedDiff, type DiffFile } from './diffParser'

export function DiffFileView({ file }: { file: DiffFile }) {
  return <div className="diff-file">
    <div className="diff-file-head">
      <span className={`diff-status diff-status-${file.status}`}>{file.status}</span>
      <span className="mono">{file.path}</span>
    </div>
    <pre className="diff-code">
      {file.lines.map((line, index) => (
        <span key={index} className={`diff-line diff-line-${line.kind}`}>
          <span className="diff-lineno">{line.kind === 'add' ? line.newLine : line.kind === 'del' ? line.oldLine : line.oldLine ?? ''}</span>
          {line.kind === 'add' ? '+ ' : line.kind === 'del' ? '- ' : '  '}{line.text}
        </span>
      ))}
    </pre>
  </div>
}

export function DiffViewer({ diff }: { diff?: string }) {
  const files = parseUnifiedDiff(diff)
  if (!files.length) {
    return <p className="muted">No diff available yet. Run an approved remediation to produce one.</p>
  }
  return <div className="diff-viewer">
    {files.map((file) => <DiffFileView file={file} key={file.path} />)}
  </div>
}
