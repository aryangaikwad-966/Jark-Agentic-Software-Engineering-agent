import type { AgentTrace, ApiEnvelope, ApiFinding, EngineeringPlan, EngineeringReport, EvidenceItem, ExecutionEventPayload, InvestigationAnalysis, InvestigationSummary, Remediation, RemediationEvaluationReport, RepositoryInfo, RepositoryStatus, ReproductionTestView, VerificationResult } from './types'

const baseUrl = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

async function request<T>(path: string, init: RequestInit = {}, token?: string): Promise<T> {
  const response = await fetch(`${baseUrl}${path}`, {
    ...init,
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...init.headers,
    },
  })
  const body = (await response.json()) as ApiEnvelope<T>
  if (!response.ok || body.success === false) {
    throw new Error(body.message ?? 'The request could not be completed.')
  }
  return body.data as T
}

export const repositoryApi = {
  register: (url: string, branch: string, token: string) =>
    request<{ id: number }>('/api/v1/repositories', {
      method: 'POST',
      body: JSON.stringify({ url, branch }),
    }, token),
  list: (token: string) => request<RepositoryInfo[]>('/api/v1/repositories', {}, token),
  get: (id: number, token: string) => request<RepositoryInfo>(`/api/v1/repositories/${id}`, {}, token),
  status: (id: number, token: string) => request<RepositoryStatus>(`/api/v1/repositories/${id}/status`, {}, token),
  remove: (id: number, token: string) => request<void>(`/api/v1/repositories/${id}`, { method: 'DELETE' }, token),
}

export const authApi = {
  login: (username: string, password: string) => request<{ accessToken: string; userId: number; username: string }>('/api/v1/auth/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  }),
  register: (username: string, email: string, password: string) => request<{ accessToken: string; userId: number; username: string }>('/api/v1/auth/register', {
    method: 'POST',
    body: JSON.stringify({ username, email, password }),
  }),
}

export const investigationApi = {
  start: (repositoryId: number, prompt: string, token: string) => request<void>(`/api/v1/repositories/${repositoryId}/investigations`, {
    method: 'POST',
    body: JSON.stringify({ request: prompt }),
  }, token),
  list: (repositoryId: number, token: string) => request<InvestigationSummary[]>(`/api/v1/repositories/${repositoryId}/investigations`, {}, token),
  analysis: (repositoryId: number, investigationId: number, token: string) => request<InvestigationAnalysis>(`/api/v1/repositories/${repositoryId}/investigations/${investigationId}/analysis`, {}, token),
  reproductionTests: (repositoryId: number, investigationId: number, token: string) => request<ReproductionTestView[]>(`/api/v1/repositories/${repositoryId}/investigations/${investigationId}/reproduction-tests`, {}, token),
  traces: (repositoryId: number, investigationId: number, token: string) => request<AgentTrace[]>(`/api/v1/repositories/${repositoryId}/investigations/${investigationId}/traces`, {}, token),
}

export const findingApi = {
  list: (repositoryId: number, token: string) => request<ApiFinding[]>(`/api/v1/repositories/${repositoryId}/findings`, {}, token),
  evidence: (repositoryId: number, findingId: number, token: string) => request<EvidenceItem[]>(`/api/v1/repositories/${repositoryId}/findings/${findingId}/evidence`, {}, token),
}

export const planApi = {
  list: (repositoryId: number, token: string) => request<EngineeringPlan[]>(`/api/v1/repositories/${repositoryId}/plans`, {}, token),
  generate: (repositoryId: number, findingId: number, token: string) => request<EngineeringPlan>(`/api/v1/repositories/${repositoryId}/plans/findings/${findingId}`, { method: 'POST' }, token),
}

export const approvalApi = {
  approve: (planId: number, token: string) => request<void>(`/api/v1/approvals/approve?planId=${planId}`, { method: 'POST' }, token),
  reject: (planId: number, token: string) => request<void>(`/api/v1/approvals/reject?planId=${planId}`, { method: 'POST' }, token),
}

export const remediationApi = {
  list: (repositoryId: number, planId: number, token: string) => request<Remediation[]>(`/api/v1/repositories/${repositoryId}/plans/${planId}/remediations`, {}, token),
  start: (repositoryId: number, planId: number, token: string) => request<Remediation>(`/api/v1/repositories/${repositoryId}/plans/${planId}/remediations`, { method: 'POST' }, token),
  verification: (repositoryId: number, planId: number, remediationId: number, token: string) => request<VerificationResult>(`/api/v1/repositories/${repositoryId}/plans/${planId}/remediations/${remediationId}/verification`, {}, token),
  repair: (repositoryId: number, planId: number, remediationId: number, verificationId: number, token: string) => request<VerificationResult>(`/api/v1/repositories/${repositoryId}/plans/${planId}/remediations/${remediationId}/verification/${verificationId}/repair`, { method: 'POST' }, token),
  rollback: (repositoryId: number, planId: number, remediationId: number, token: string) => request<Remediation>(`/api/v1/repositories/${repositoryId}/plans/${planId}/remediations/${remediationId}/rollback`, { method: 'POST' }, token),
}

export const reportApi = {
  get: (repositoryId: number, investigationId: number, token: string) => request<EngineeringReport>(`/api/v1/repositories/${repositoryId}/investigations/${investigationId}/report`, {}, token),
}

export const evaluationApi = {
  remediation: (repositoryId: number, token: string) => request<RemediationEvaluationReport>(`/api/v1/repositories/${repositoryId}/evaluations/remediation`, {}, token),
}

/**
 * Fetch-based SSE accepts the bearer header that EventSource cannot send.
 * It returns an abort function and never places JWTs in a URL.
 */
export function subscribeToExecutionEvents(
  repositoryId: number,
  token: string,
  handlers: {
    remediation: (remediation: Remediation) => void
    verification: (verification: VerificationResult) => void
    status: (status: string) => void
    error: (message: string) => void
  },
) {
  const controller = new AbortController()
  void (async () => {
    try {
      const response = await fetch(`${baseUrl}/api/v1/repositories/${repositoryId}/execution/events`, {
        headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
        signal: controller.signal,
      })
      if (!response.ok || !response.body) throw new Error('Unable to connect to execution events.')
      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let pending = ''
      while (!controller.signal.aborted) {
        const chunk = await reader.read()
        if (chunk.done) break
        pending += decoder.decode(chunk.value, { stream: true })
        const events = pending.split('\n\n')
        pending = events.pop() ?? ''
        for (const event of events) {
          const name = event.match(/^event: ?(.+)$/m)?.[1]
          const rawData = event.match(/^data: ?(.+)$/m)?.[1]
          if (!name || !rawData) continue
          const payload = JSON.parse(rawData) as ExecutionEventPayload
          if (name === 'remediation' && payload.remediation) handlers.remediation(payload.remediation)
          if (name === 'verification' && payload.verification) handlers.verification(payload.verification)
          if (name === 'status' && payload.status) handlers.status(payload.status)
          if (name === 'error') handlers.error(payload.message ?? 'Execution stream disconnected.')
        }
      }
    } catch (reason) {
      if (!controller.signal.aborted) handlers.error(reason instanceof Error ? reason.message : 'Execution stream disconnected.')
    }
  })()
  return () => controller.abort()
}

export function subscribeToInvestigationEvents(repositoryId: number, token: string, onTrace: (trace: AgentTrace) => void, onStatus: (status: string) => void, onError: (message: string) => void) {
  const controller = new AbortController()
  void (async () => {
    try {
      const response = await fetch(`${baseUrl}/api/v1/repositories/${repositoryId}/investigations/events`, { headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' }, signal: controller.signal })
      if (!response.ok || !response.body) throw new Error('Unable to connect to investigation events.')
      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let pending = ''
      while (!controller.signal.aborted) {
        const chunk = await reader.read()
        if (chunk.done) break
        pending += decoder.decode(chunk.value, { stream: true })
        const events = pending.split('\n\n')
        pending = events.pop() ?? ''
        for (const event of events) {
          const name = event.match(/^event: ?(.+)$/m)?.[1]
          const rawData = event.match(/^data: ?(.+)$/m)?.[1]
          if (!name || !rawData) continue
          if (name === 'trace') onTrace(JSON.parse(rawData) as AgentTrace)
          if (name === 'status') onStatus((JSON.parse(rawData) as { status: string }).status)
        }
      }
    } catch (reason) {
      if (!controller.signal.aborted) onError(reason instanceof Error ? reason.message : 'Investigation stream disconnected.')
    }
  })()
  return () => controller.abort()
}
