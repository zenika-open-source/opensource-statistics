export interface DashboardConfig {
  organizationDisplayName: string
  organizationName: string
  syncButtonsEnabled: boolean
  lastExecutionDate: string | null
}

export interface GitHubMember {
  id: string | null
  login: string
  type: string | null
}

export interface GitLabMember {
  id: string
  username: string
  name: string
  web_url?: string | null
  avatar_url?: string | null
  active?: boolean | null
  blocked?: boolean | null
}

export interface Member {
  id: string
  name: string | null
  firstname: string | null
  city: string | null
  gitHubAccount: GitHubMember | null
  gitlabAccount: GitLabMember | null
}

export interface MemberUpdatePayload {
  firstname: string | null
  name: string | null
  city: string | null
  gitlabAccount: GitLabMember | null
}

export type ProjectSource = 'GitHub' | 'GitLab' | 'GitHub Organization' | string

export interface Project {
  id: string
  name: string
  full_name: string
  html_url: string
  visibility: string | null
  fork: boolean
  archived: boolean
  watchers_count: number | null
  forks: number | null
  source: ProjectSource
  created_at: string | null
  lastActivityAt: string | null
}

export interface StatsContribution {
  year: string
  month: string
  idMember: string
  githubHandle: string | null
  numberOfContributionsOnGitHub: number
  gitlabHandle: string | null
  numberOfContributionsOnGitLab: number
  source: string | null
}

export type TabId = 'contributions' | 'members' | 'projects' | 'org-projects' | 'stats'
