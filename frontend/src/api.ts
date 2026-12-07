import type { ArchitectureModel, Catalog, ModelAnalysis, ModelSummary } from './types'

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    readonly issues: { elementId: string; field: string; message: string }[] = [],
  ) {
    super(message)
  }
}

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  const response = await fetch(url, {
    method,
    headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    let message = `${response.status} ${response.statusText}`
    let issues = []
    try {
      const error = await response.json()
      message = error.message ?? message
      issues = error.issues ?? []
    } catch {
      // corps non JSON
    }
    throw new ApiError(response.status, message, issues)
  }
  if (response.status === 204) {
    return undefined as T
  }
  const type = response.headers.get('content-type') ?? ''
  return (type.includes('json') ? response.json() : response.text()) as Promise<T>
}

export const api = {
  catalog: () => request<Catalog>('GET', '/api/catalog'),
  list: () => request<ModelSummary[]>('GET', '/api/models'),
  get: (id: string) => request<ArchitectureModel>('GET', `/api/models/${id}`),
  create: (body: Partial<ArchitectureModel>) => request<ArchitectureModel>('POST', '/api/models', body),
  replace: (model: ArchitectureModel) => request<ArchitectureModel>('PUT', `/api/models/${model.id}`, model),
  remove: (id: string) => request<void>('DELETE', `/api/models/${id}`),
  duplicate: (id: string) => request<ArchitectureModel>('POST', `/api/models/${id}/duplicate`, {}),
  revision: (id: string) => request<{ revision: number }>('GET', `/api/models/${id}/revision`),
  layout: (id: string, mode: 'full' | 'missing') =>
    request<ArchitectureModel>('POST', `/api/models/${id}/layout?mode=${mode}`),
  analysis: (id: string) => request<ModelAnalysis>('GET', `/api/models/${id}/analysis`),
  exportText: (id: string, format: string) => request<string>('GET', `/api/models/${id}/export/${format}`),
  snapshot: (id: string, png: string, svg?: string) =>
    request<void>('POST', `/api/models/${id}/snapshot`, { png, svg }),
  exportUrl: (id: string, format: string, download = true) =>
    `/api/models/${id}/export/${format}${download ? '?download=true' : ''}`,
}
