export interface DiffFile {
  path: string
  status: 'added' | 'modified' | 'deleted' | 'renamed' | 'unknown'
  lines: DiffLine[]
}

export interface DiffLine {
  kind: 'add' | 'del' | 'context' | 'meta' | 'hunk'
  text: string
  oldLine?: number
  newLine?: number
}

/** Parses a unified diff into per-file sections for IDE-style rendering. */
export function parseUnifiedDiff(diff?: string): DiffFile[] {
  if (!diff) return []
  const files: DiffFile[] = []
  let current: DiffFile | undefined
  let oldLine = 0
  let newLine = 0

  for (const raw of diff.split('\n')) {
    const line = raw.endsWith('\r') ? raw.slice(0, -1) : raw

    if (line.startsWith('diff --git ') || line.startsWith('Index: ') || line.startsWith('=== ')) {
      if (current) files.push(current)
      const match = /(?:b\/|\+\+\+\s+b\/|"?b\/)([^\s"]+)/.exec(line)
      const path = match?.[1] ?? line
      current = { path, status: 'unknown', lines: [] }
      continue
    }
    if (!current) continue

    if (line.startsWith('new file mode')) { current.status = 'added'; current.lines.push({ kind: 'meta', text: line }); continue }
    if (line.startsWith('deleted file mode')) { current.status = 'deleted'; current.lines.push({ kind: 'meta', text: line }); continue }
    if (line.startsWith('rename from ') || line.startsWith('rename to ')) { current.status = 'renamed'; current.lines.push({ kind: 'meta', text: line }); continue }
    if (line.startsWith('--- ') || line.startsWith('+++ ')) {
      if (line.startsWith('+++ ') && current.status === 'unknown') {
        current.status = line.includes('/dev/null') ? 'deleted' : 'modified'
      }
      const bMatch = /^\+\+\+\s+b\/(.+)$/.exec(line)
      if (bMatch) current.path = bMatch[1]
      current.lines.push({ kind: 'meta', text: line })
      continue
    }
    if (line.startsWith('@@')) {
      const hunk = /@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)? @@/.exec(line)
      if (hunk) { oldLine = Number(hunk[1]); newLine = Number(hunk[2]) }
      current.lines.push({ kind: 'hunk', text: line })
      continue
    }
    if (line.startsWith('+')) {
      current.lines.push({ kind: 'add', text: line.slice(1), newLine: newLine++ });
    } else if (line.startsWith('-')) {
      current.lines.push({ kind: 'del', text: line.slice(1), oldLine: oldLine++ });
    } else if (line.startsWith(' ')) {
      current.lines.push({ kind: 'context', text: line.slice(1), oldLine: oldLine++, newLine: newLine++ });
    } else if (line.trim() === '') {
      current.lines.push({ kind: 'context', text: '' })
    } else {
      current.lines.push({ kind: 'meta', text: line })
    }
  }
  if (current) files.push(current)
  return files
}
