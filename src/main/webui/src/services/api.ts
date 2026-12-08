import type {
  DashboardConfig,
  GitLabMember,
  Member,
  MemberUpdatePayload,
  Project,
  StatsContribution,
} from '../types/api'

const DEFAULT_TIMEOUT_MS = 15000

export class ApiError extends Error {
  readonly status: number
  readonly body: string

  constructor(status: number, message: string, body = '') {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

export function isAbortError(err: unknown): boolean {
  return (
    (err instanceof DOMException && err.name === 'AbortError') ||
    (err instanceof Error && err.name === 'AbortError')
  )
}

async function handleResponse(response: Response): Promise<Response> {
  if (!response.ok) {
    const body = await response.text().catch(() => '')
    throw new ApiError(
      response.status,
      `HTTP ${response.status} ${response.statusText}${body ? `: ${body}` : ''}`,
      body,
    )
  }
  return response
}

async function request(
  url: string,
  init?: RequestInit,
  timeoutMs = DEFAULT_TIMEOUT_MS,
): Promise<Response> {
  const controller = new AbortController()
  const callerSignal = init?.signal

  if (callerSignal?.aborted) {
    controller.abort(callerSignal.reason)
  }

  const onCallerAbort = () => {
    controller.abort(callerSignal?.reason)
  }
  callerSignal?.addEventListener('abort', onCallerAbort, { once: true })

  let timedOut = false
  const timeoutId = setTimeout(() => {
    timedOut = true
    controller.abort()
  }, timeoutMs)

  try {
    const response = await fetch(url, {
      ...init,
      signal: controller.signal,
    })
    return await handleResponse(response)
  } catch (err) {
    if (timedOut) {
      throw new ApiError(408, `Request timed out after ${Math.round(timeoutMs / 1000)}s`)
    }
    throw err
  } finally {
    clearTimeout(timeoutId)
    callerSignal?.removeEventListener('abort', onCallerAbort)
  }
}

async function requestJson<T>(
  url: string,
  init?: RequestInit,
  timeoutMs = DEFAULT_TIMEOUT_MS,
): Promise<T> {
  const response = await request(
    url,
    {
      ...init,
      headers: {
        Accept: 'application/json',
        ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
        ...init?.headers,
      },
    },
    timeoutMs,
  )

  const text = await response.text()
  if (!text) {
    return null as T
  }

  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.toLowerCase().includes('json')) {
    throw new ApiError(
      response.status,
      `Expected JSON from ${url}, got '${contentType || 'unknown'}' (backend API may be unreachable)`,
      text.slice(0, 200),
    )
  }

  return JSON.parse(text) as T
}

async function requestText(
  url: string,
  init?: RequestInit,
  timeoutMs = DEFAULT_TIMEOUT_MS,
): Promise<string> {
  const response = await request(url, init, timeoutMs)
  return response.text()
}

export const api = {
  // Dashboard configuration
  getDashboardConfig(signal?: AbortSignal): Promise<DashboardConfig> {
    return requestJson<DashboardConfig>('/v1/dashboard/config', { signal })
  },

  // Members
  getAllMembers(signal?: AbortSignal): Promise<Member[]> {
    return requestJson<Member[]>('/v1/members/all', { signal })
  },

  getMemberById(id: string, signal?: AbortSignal): Promise<Member> {
    return requestJson<Member>(`/v1/members/${encodeURIComponent(id)}`, { signal })
  },

  updateMember(id: string, payload: MemberUpdatePayload): Promise<Member> {
    return requestJson<Member>(`/v1/members/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

  // Projects
  getAllProjects(signal?: AbortSignal): Promise<Project[]> {
    return requestJson<Project[]>('/v1/projects/all', { signal })
  },

  getOrganizationProjects(signal?: AbortSignal): Promise<Project[]> {
    return requestJson<Project[]>('/v1/projects/organization', { signal })
  },

  // Contributions
  getContributionsByYear(year: number, signal?: AbortSignal): Promise<StatsContribution[]> {
    return requestJson<StatsContribution[]>(`/v1/contributions/year/${year}`, { signal })
  },

  getAllContributions(signal?: AbortSignal): Promise<StatsContribution[]> {
    return requestJson<StatsContribution[]>('/v1/contributions/all', { signal })
  },

  getContributionsByMember(memberId: string): Promise<StatsContribution[]> {
    return requestJson<StatsContribution[]>(`/v1/contributions/member/${encodeURIComponent(memberId)}`)
  },

  getContributionsByYearAndMonth(year: number, month: string): Promise<StatsContribution[]> {
    const params = new URLSearchParams({ year: String(year), month })
    return requestJson<StatsContribution[]>(`/v1/contributions/?${params.toString()}`)
  },

  // GitLab lookup
  getGitLabUser(username: string): Promise<GitLabMember | null> {
    return requestJson<GitLabMember | null>(`/v1/gitlab/user/${encodeURIComponent(username)}`)
  },

  // Workflow synchronization actions
  syncAll(): Promise<string> {
    return requestText('/v1/workflow/sync', { method: 'POST' })
  },

  syncMembers(): Promise<string> {
    return requestText('/v1/workflow/members/save', { method: 'POST' })
  },

  syncPersonalProjects(): Promise<string> {
    return requestText('/v1/workflow/personal-projects/save', { method: 'POST' })
  },

  syncOrganizationProjects(): Promise<string> {
    return requestText('/v1/workflow/organization-projects/save', { method: 'POST' })
  },

  syncForkedProjects(): Promise<string> {
    return requestText('/v1/workflow/forked-projects/save', { method: 'POST' })
  },

  syncStatsForYear(year: number): Promise<string> {
    return requestText(`/v1/workflow/stats/save/${year}`, { method: 'POST' })
  },

  syncStatsForMemberAndYear(githubMember: string, year: number): Promise<string> {
    return requestText(
      `/v1/workflow/stats/save/${encodeURIComponent(githubMember)}/${year}`,
      { method: 'POST' },
    )
  },
}
