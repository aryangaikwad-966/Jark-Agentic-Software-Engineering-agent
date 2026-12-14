import { useEffect, useState } from 'react'
import { evaluationApi, investigationApi, reportApi } from '../../lib/api'
import type { EngineeringReport, InvestigationSummary, RemediationEvaluationReport } from '../../lib/types'

const pct = (value?: number | null) => value == null ? 'n/a' : `${Math.round(value * 100)}%`

export function Reports({ repositoryId }: { repositoryId?: number }) {
  const [investigations, setInvestigations] = useState<InvestigationSummary[]>([])
  const [report, setReport] = useState<EngineeringReport>()
  const [evaluation, setEvaluation] = useState<RemediationEvaluationReport>()
  const [message, setMessage] = useState<string>()
  const token = localStorage.getItem('jark.accessToken')
  useEffect(() => {
    if (!repositoryId || !token) return
    void investigationApi.list(repositoryId, token).then(setInvestigations).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : 'Unable to load investigations.'))
    void evaluationApi.remediation(repositoryId, token).then(setEvaluation).catch(() => setEvaluation(undefined))
  }, [repositoryId, token])
  const load = async (investigation: InvestigationSummary) => {
    if (!repositoryId || !token) return
    try { setMessage(undefined); setReport(await reportApi.get(repositoryId, investigation.id, token)) } catch (reason) { setMessage(reason instanceof Error ? reason.message : 'Unable to generate report.') }
  }
  const metrics = evaluation?.metrics
  return <section className="page">
    <div className="page-heading"><div><p className="eyebrow">ENGINEERING REPORTS</p><h1>Lifecycle evidence</h1><p>Reports combine persisted investigation, approval, remediation, and verification evidence.</p></div></div>
    {message && <p className="notice" role="alert">{message}</p>}
    {!repositoryId ? <div className="empty-state"><h2>Connect a repository to view reports.</h2></div> : <>
      {evaluation && metrics && (
        <section className="panel">
          <p className="eyebrow">REMEDIATION EVALUATION · {new Date(evaluation.generatedAt).toLocaleString()}</p>
          <h2>Remediation quality metrics</h2>
          <div className="metric-grid">
            {[['Cases', metrics.totalCases], ['Completed', metrics.completedRemediations], ['Verified', metrics.verifiedRemediations],
              ['Fix success', pct(metrics.fixSuccessRate)], ['Verification pass', pct(metrics.verificationPassRate)],
              ['Regression rate', pct(metrics.regressionRate)], ['Repairs', `${metrics.repairSuccesses}/${metrics.repairAttempts}`],
              ['Repair success', pct(metrics.repairSuccessRate)], ['Rollback rate', pct(metrics.rollbackRate)],
              ['Patch correctness', pct(metrics.patchCorrectness)], ['Scope compliance', pct(metrics.scopeCompliance)],
            ].map(([label, value]) => <article className="metric-card" key={label as string}><span>{label}</span><strong>{value}</strong></article>)}
          </div>
          {evaluation.cases.length > 0 && (
            <table className="data-table">
              <thead><tr><th>Remediation</th><th>Plan</th><th>Status</th><th>Verification</th><th>Repairs</th><th>Patch</th><th>Scope</th></tr></thead>
              <tbody>{evaluation.cases.map((c) => (
                <tr key={c.remediationId}>
                  <td>{c.remediationId}</td><td>{c.planId}</td><td>{c.remediationStatus}</td>
                  <td>{c.verificationStatus ?? 'n/a'}</td><td>{c.repairAttemptCount ?? 0}</td>
                  <td>{c.patchCorrect ? 'yes' : 'no'}</td><td>{c.scopeCompliant ? 'yes' : 'no'}{c.withinScope === false ? ' (out of scope)' : ''}</td>
                </tr>
              ))}</tbody>
            </table>
          )}
        </section>
      )}
      <div className="filter-row">{investigations.map((investigation) => <button key={investigation.id} onClick={() => load(investigation)}>{investigation.title}</button>)}</div>
      {!investigations.length && <div className="empty-state"><h2>No investigations yet.</h2><p>Start an investigation to generate a lifecycle report.</p></div>}
      {report && <section className="panel"><p className="eyebrow">{report.overallStatus}</p><h2>{report.repositoryName}</h2>{report.repositoryUrl && <p className="mono muted">{report.repositoryUrl}</p>}<p>{report.executiveSummary}</p><pre className="code-block">{report.markdownReport}</pre></section>}
    </>}
  </section>
}
