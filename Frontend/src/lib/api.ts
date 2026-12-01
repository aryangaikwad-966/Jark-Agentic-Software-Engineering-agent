import type { ApiEnvelope, RepositoryStatus } from './types'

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
  if (!response.ok || !body.success || body.data === undefined) {
    throw new Error(body.message ?? 'The request could not be completed.')
  }
  return body.data
}

export const repositoryApi = {
  register: (url: string, branch: string, token: string) =>
    request<{ id: number }>('/api/v1/repositories', {
      method: 'POST',
      body: JSON.stringify({ url, branch }),
    }, token),
  status: (id: number, token: string) => request<RepositoryStatus>(`/api/v1/repositories/${id}/status`, {}, token),
}

export const authApi = {
  login: (username: string, password: string) => request<{ accessToken: string; userId: number; username: string }>('/api/v1/auth/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  }),
}
