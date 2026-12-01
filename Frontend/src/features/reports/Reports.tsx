import { useEffect, useState } from 'react'
import { investigationApi, reportApi } from '../../lib/api'
import type { EngineeringReport, InvestigationSummary } from '../../lib/types'

export function Reports({ repositoryId }: { repositoryId?: number }) {
  const [investigations, setInvestigations] = useState<InvestigationSummary[]>([])
  const [report, setReport] = useState<EngineeringReport>()
  const [message, setMessage] = useState<string>()
  const token = localStorage.getItem('jark.accessToken')
  useEffect(() => {
    if (!repositoryId || !token) return
    void investigationApi.list(repositoryId, token).then(setInvestigations).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load investigations.'))
  }, [repositoryId, token])
  const load = async (investigation: InvestigationSummary) => {
    if (!repositoryId || !token) return
    try { setMessage(undefined); setReport(await reportApi.get(repositoryId, investigation.id, token)) } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Unable to generate report.') }
  }
  return <section className="page"><div className="page-heading"><div><p className="eyebrow">ENGINEERING REPORTS</p><h1>Lifecycle evidence</h1><p>Reports combine persisted investigation, approval, remediation, and verification evidence.</p></div></div>{message && <p className="notice" role="alert">{message}</p>}{!repositoryId ? <div className="empty-state"><h2>Connect a repository to view reports.</h2></div> : <><div className="filter-row">{investigations.map((investigation) => <button key={investigation.id} onClick={() => load(investigation)}>{investigation.title}</button>)}</div>{!investigations.length && <div className="empty-state"><h2>No investigations yet.</h2><p>Start an investigation to generate a lifecycle report.</p></div>}{report && <section className="panel"><p className="eyebrow">{report.overallStatus}</p><h2>{report.repositoryName}</h2><p>{report.executiveSummary}</p><pre className="code-block">{report.markdownReport}</pre></section>}</>}</section>
}
