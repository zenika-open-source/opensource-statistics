import type {
  DashboardConfig,
  GitLabMember,
  Member,
  MemberUpdatePayload,
  Project,
  StatsContribution,
} from '../types/api'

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

async function requestJson<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await handleResponse(
    await fetch(url, {
      ...init,
      headers: {
        Accept: 'application/json',
        ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
        ...init?.headers,
      },
    }),
  )

  const text = await response.text()
  if (!text) {
    return null as T
  }
  return JSON.parse(text) as T
}

async function requestText(url: string, init?: RequestInit): Promise<string> {
  const response = await handleResponse(await fetch(url, init))
  return response.text()
}

export const api = {
  // Dashboard configuration
  getDashboardConfig(): Promise<DashboardConfig> {
    return requestJson<DashboardConfig>('/v1/dashboard/config')
  },

  // Members
  getAllMembers(): Promise<Member[]> {
    return requestJson<Member[]>('/v1/members/all')
  },

  getMemberById(id: string): Promise<Member> {
    return requestJson<Member>(`/v1/members/${encodeURIComponent(id)}`)
  },

  updateMember(id: string, payload: MemberUpdatePayload): Promise<Member> {
    return requestJson<Member>(`/v1/members/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },

  // Projects
  getAllProjects(): Promise<Project[]> {
    return requestJson<Project[]>('/v1/projects/all')
  },

  getOrganizationProjects(): Promise<Project[]> {
    return requestJson<Project[]>('/v1/projects/organization')
  },

  // Contributions
  getContributionsByYear(year: number): Promise<StatsContribution[]> {
    return requestJson<StatsContribution[]>(`/v1/contributions/year/${year}`)
  },

  getAllContributions(): Promise<StatsContribution[]> {
    return requestJson<StatsContribution[]>('/v1/contributions/all')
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
