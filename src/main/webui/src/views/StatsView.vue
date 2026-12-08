<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import {
  Activity,
  AlertCircle,
  Award,
  Building2,
  ExternalLink,
  FolderGit2,
  Loader2,
  MapPin,
  Sparkles,
  Star,
  TrendingUp,
  Users,
} from 'lucide-vue-next'
import ChartDoughnut from '../components/ChartDoughnut.vue'
import ChartStackedBar from '../components/ChartStackedBar.vue'
import { api, isAbortError } from '../services/api'
import type { DashboardConfig, Member, Project, StatsContribution } from '../types/api'

const props = defineProps<{
  config: DashboardConfig | null
}>()

const currentYear = new Date().getFullYear()
const previousYear = currentYear - 1

const members = ref<Member[]>([])
const allProjects = ref<Project[]>([])
const allContributions = ref<StatsContribution[]>([])

const loadingMembers = ref(true)
const membersError = ref<string | null>(null)

const loadingProjects = ref(true)
const projectsError = ref<string | null>(null)

const loadingContributions = ref(true)
const contributionsError = ref<string | null>(null)

const orgDisplayName = computed(
  () => props.config?.organizationDisplayName?.trim() || 'Organization',
)

const communityProjects = computed(() =>
  allProjects.value.filter((p) => p.source !== 'GitHub Organization'),
)

const resolvedOrgProjects = computed(() =>
  allProjects.value.filter((p) => p.source === 'GitHub Organization'),
)

const totalContributions = computed(() =>
  allContributions.value.reduce(
    (sum, item) =>
      sum + (item.numberOfContributionsOnGitHub ?? 0) + (item.numberOfContributionsOnGitLab ?? 0),
    0,
  ),
)

// Members by City
const membersByCity = computed(() => {
  const counts = new Map<string, number>()
  for (const member of members.value) {
    const city = member.city?.trim() || 'Unknown'
    counts.set(city, (counts.get(city) ?? 0) + 1)
  }
  const entries = [...counts.entries()].sort((a, b) => b[1] - a[1])
  return {
    labels: entries.map(([city]) => city),
    data: entries.map(([, count]) => count),
  }
})

// Yearly Contributions
const yearlyContributions = computed(() => {
  const byYear = new Map<string, { github: number; gitlab: number }>()
  for (const item of allContributions.value) {
    const year = item.year?.trim()
    if (!year) {
      continue
    }
    const entry = byYear.get(year) ?? { github: 0, gitlab: 0 }
    entry.github += item.numberOfContributionsOnGitHub ?? 0
    entry.gitlab += item.numberOfContributionsOnGitLab ?? 0
    byYear.set(year, entry)
  }
  const sortedYears = [...byYear.keys()].sort((a, b) => Number(a) - Number(b))
  return {
    labels: sortedYears,
    github: sortedYears.map((y) => byYear.get(y)?.github ?? 0),
    gitlab: sortedYears.map((y) => byYear.get(y)?.gitlab ?? 0),
  }
})

// Top 10 Newest Organization Projects
const newestOrgProjects = computed(() =>
  [...resolvedOrgProjects.value]
    .sort((a, b) => {
      const timeA = a.created_at ? new Date(a.created_at).getTime() : 0
      const timeB = b.created_at ? new Date(b.created_at).getTime() : 0
      return timeB - timeA
    })
    .slice(0, 10),
)

function topProjectsByStars(projects: Project[], limit = 5): Project[] {
  return [...projects]
    .sort((a, b) => (b.watchers_count ?? 0) - (a.watchers_count ?? 0))
    .slice(0, limit)
}

const topCommunityProjects = computed(() => topProjectsByStars(communityProjects.value, 5))
const topOrgProjects = computed(() => topProjectsByStars(resolvedOrgProjects.value, 5))

interface ContributorRank {
  idMember: string
  name: string
  github: number
  gitlab: number
  total: number
}

const memberMap = computed(() => {
  const map = new Map<string, Member>()
  for (const m of members.value) {
    map.set(m.id, m)
  }
  return map
})

function resolveMemberName(idMember: string, fallbackHandle: string | null): string {
  const member = memberMap.value.get(idMember)
  if (member) {
    const fullName = [member.firstname, member.name].filter(Boolean).join(' ').trim()
    if (fullName) {
      return fullName
    }
    if (member.gitHubAccount?.login) {
      return `@${member.gitHubAccount.login}`
    }
    if (member.gitlabAccount?.username) {
      return `@${member.gitlabAccount.username}`
    }
  }
  return fallbackHandle ? `@${fallbackHandle}` : idMember
}

function getTopContributorsForYear(year: number, limit = 5): ContributorRank[] {
  const totals = new Map<
    string,
    { github: number; gitlab: number; handle: string | null }
  >()

  for (const item of allContributions.value) {
    if (Number(item.year) !== year) {
      continue
    }
    const existing = totals.get(item.idMember) ?? {
      github: 0,
      gitlab: 0,
      handle: item.githubHandle || item.gitlabHandle,
    }
    existing.github += item.numberOfContributionsOnGitHub ?? 0
    existing.gitlab += item.numberOfContributionsOnGitLab ?? 0
    totals.set(item.idMember, existing)
  }

  return [...totals.entries()]
    .map(([idMember, stats]) => ({
      idMember,
      name: resolveMemberName(idMember, stats.handle),
      github: stats.github,
      gitlab: stats.gitlab,
      total: stats.github + stats.gitlab,
    }))
    .sort((a, b) => b.total - a.total)
    .slice(0, limit)
}

const topContributorsCurrentYear = computed(() => getTopContributorsForYear(currentYear))
const topContributorsPreviousYear = computed(() => getTopContributorsForYear(previousYear))

function formatDate(raw: string | null): string {
  if (!raw) {
    return '—'
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return raw
  }
  return date.toISOString().slice(0, 10)
}

let membersController: AbortController | null = null
let projectsController: AbortController | null = null
let contributionsController: AbortController | null = null

async function loadMembers(): Promise<void> {
  membersController?.abort()
  const controller = new AbortController()
  membersController = controller
  loadingMembers.value = true
  membersError.value = null
  try {
    const res = await api.getAllMembers(controller.signal)
    if (!controller.signal.aborted) {
      members.value = Array.isArray(res) ? res : []
    }
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      membersError.value = err instanceof Error ? err.message : 'Failed to load members.'
    }
  } finally {
    if (membersController === controller) {
      loadingMembers.value = false
    }
  }
}

async function loadProjects(): Promise<void> {
  projectsController?.abort()
  const controller = new AbortController()
  projectsController = controller
  loadingProjects.value = true
  projectsError.value = null
  try {
    const res = await api.getAllProjects(controller.signal)
    if (!controller.signal.aborted) {
      allProjects.value = Array.isArray(res) ? res : []
    }
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      projectsError.value = err instanceof Error ? err.message : 'Failed to load projects.'
    }
  } finally {
    if (projectsController === controller) {
      loadingProjects.value = false
    }
  }
}

async function loadContributions(): Promise<void> {
  contributionsController?.abort()
  const controller = new AbortController()
  contributionsController = controller
  loadingContributions.value = true
  contributionsError.value = null
  try {
    const res = await api.getAllContributions(controller.signal)
    if (!controller.signal.aborted) {
      allContributions.value = Array.isArray(res) ? res : []
    }
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      contributionsError.value =
        err instanceof Error ? err.message : 'Failed to load contributions.'
    }
  } finally {
    if (contributionsController === controller) {
      loadingContributions.value = false
    }
  }
}

function loadStats(): void {
  void Promise.allSettled([loadMembers(), loadProjects(), loadContributions()])
}

onMounted(() => {
  loadStats()
})

onUnmounted(() => {
  membersController?.abort()
  projectsController?.abort()
  contributionsController?.abort()
})
</script>

<template>
  <div class="stats-view">
    <!-- KPI Summary Cards -->
    <section class="kpi-grid">
      <div class="card kpi-card">
        <div class="kpi-icon kpi-icon-red">
          <Users :size="20" />
        </div>
        <div class="kpi-content">
          <span class="kpi-label">Total Members</span>
          <span v-if="loadingMembers" class="skeleton-value" aria-label="Loading" />
          <strong v-else-if="membersError" class="kpi-value kpi-value-muted">—</strong>
          <strong v-else class="kpi-value">{{ members.length.toLocaleString() }}</strong>
        </div>
      </div>

      <div class="card kpi-card">
        <div class="kpi-icon kpi-icon-indigo">
          <FolderGit2 :size="20" />
        </div>
        <div class="kpi-content">
          <span class="kpi-label">Community Projects</span>
          <span v-if="loadingProjects" class="skeleton-value" aria-label="Loading" />
          <strong v-else-if="projectsError" class="kpi-value kpi-value-muted">—</strong>
          <strong v-else class="kpi-value">{{ communityProjects.length.toLocaleString() }}</strong>
        </div>
      </div>

      <div class="card kpi-card">
        <div class="kpi-icon kpi-icon-red">
          <Building2 :size="20" />
        </div>
        <div class="kpi-content">
          <span class="kpi-label">Organization Projects</span>
          <span v-if="loadingProjects" class="skeleton-value" aria-label="Loading" />
          <strong v-else-if="projectsError" class="kpi-value kpi-value-muted">—</strong>
          <strong v-else class="kpi-value">{{ resolvedOrgProjects.length.toLocaleString() }}</strong>
        </div>
      </div>

      <div class="card kpi-card">
        <div class="kpi-icon kpi-icon-indigo">
          <Activity :size="20" />
        </div>
        <div class="kpi-content">
          <span class="kpi-label">Total Contributions</span>
          <span v-if="loadingContributions" class="skeleton-value" aria-label="Loading" />
          <strong v-else-if="contributionsError" class="kpi-value kpi-value-muted">—</strong>
          <strong v-else class="kpi-value">{{ totalContributions.toLocaleString() }}</strong>
        </div>
      </div>
    </section>

    <!-- Charts Grid -->
    <section class="two-col-grid">
      <div class="card">
        <div class="section-header">
          <div>
            <h3 class="section-title">
              <MapPin :size="18" class="icon-accent" />
              <span>Members by City</span>
            </h3>
            <p class="section-subtitle">Geographic distribution of organization members.</p>
          </div>
        </div>
        <div v-if="membersError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ membersError }}</span>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadMembers">Retry</button>
        </div>
        <div v-else-if="loadingMembers" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading member distribution...</span>
        </div>
        <ChartDoughnut
          v-else
          :labels="membersByCity.labels"
          :data="membersByCity.data"
          :height="300"
          empty-message="No member city data available."
        />
      </div>

      <div class="card">
        <div class="section-header">
          <div>
            <h3 class="section-title">
              <TrendingUp :size="18" class="icon-accent" />
              <span>Yearly Contributions</span>
            </h3>
            <p class="section-subtitle">GitHub &amp; GitLab contributions across all years.</p>
          </div>
        </div>
        <div v-if="contributionsError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ contributionsError }}</span>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadContributions">
            Retry
          </button>
        </div>
        <div v-else-if="loadingContributions" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading yearly contributions...</span>
        </div>
        <ChartStackedBar
          v-else
          :labels="yearlyContributions.labels"
          :github-data="yearlyContributions.github"
          :gitlab-data="yearlyContributions.gitlab"
          :height="300"
          empty-message="No yearly contribution data available."
        />
      </div>
    </section>

    <!-- Top 5 Contributors (Current Year & Previous Year) -->
    <section class="two-col-grid">
      <div class="card">
        <div class="section-header">
          <h3 class="section-title">
            <Award :size="18" class="icon-accent" />
            <span>Top 5 Contributors ({{ currentYear }})</span>
          </h3>
        </div>
        <div v-if="contributionsError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ contributionsError }}</span>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadContributions">
            Retry
          </button>
        </div>
        <div v-else-if="loadingContributions" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading top contributors...</span>
        </div>
        <div v-else class="table-container">
          <table class="data-table">
            <thead>
              <tr>
                <th>#</th>
                <th>Member</th>
                <th>GitHub</th>
                <th>GitLab</th>
                <th>Total</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="topContributorsCurrentYear.length === 0">
                <td colspan="5" class="empty-cell">No contributions for {{ currentYear }}.</td>
              </tr>
              <tr v-for="(item, idx) in topContributorsCurrentYear" :key="item.idMember">
                <td>
                  <span class="rank-badge">{{ idx + 1 }}</span>
                </td>
                <td class="font-medium">{{ item.name }}</td>
                <td>{{ item.github.toLocaleString() }}</td>
                <td>{{ item.gitlab.toLocaleString() }}</td>
                <td>
                  <strong>{{ item.total.toLocaleString() }}</strong>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="card">
        <div class="section-header">
          <h3 class="section-title">
            <Award :size="18" class="icon-accent" />
            <span>Top 5 Contributors ({{ previousYear }})</span>
          </h3>
        </div>
        <div v-if="contributionsError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ contributionsError }}</span>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadContributions">
            Retry
          </button>
        </div>
        <div v-else-if="loadingContributions" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading top contributors...</span>
        </div>
        <div v-else class="table-container">
          <table class="data-table">
            <thead>
              <tr>
                <th>#</th>
                <th>Member</th>
                <th>GitHub</th>
                <th>GitLab</th>
                <th>Total</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="topContributorsPreviousYear.length === 0">
                <td colspan="5" class="empty-cell">No contributions for {{ previousYear }}.</td>
              </tr>
              <tr v-for="(item, idx) in topContributorsPreviousYear" :key="item.idMember">
                <td>
                  <span class="rank-badge">{{ idx + 1 }}</span>
                </td>
                <td class="font-medium">{{ item.name }}</td>
                <td>{{ item.github.toLocaleString() }}</td>
                <td>{{ item.gitlab.toLocaleString() }}</td>
                <td>
                  <strong>{{ item.total.toLocaleString() }}</strong>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <!-- Top 5 Projects by Stars -->
    <section class="two-col-grid">
      <div class="card">
        <div class="section-header">
          <h3 class="section-title">
            <Star :size="18" class="icon-accent" />
            <span>Top 5 Community Projects by Stars</span>
          </h3>
        </div>
        <div v-if="projectsError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ projectsError }}</span>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadProjects">Retry</button>
        </div>
        <div v-else-if="loadingProjects" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading community projects...</span>
        </div>
        <div v-else class="table-container">
          <table class="data-table">
            <thead>
              <tr>
                <th>#</th>
                <th>Name</th>
                <th>Source</th>
                <th>Stars</th>
                <th>URL</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="topCommunityProjects.length === 0">
                <td colspan="5" class="empty-cell">No community projects found.</td>
              </tr>
              <tr v-for="(project, idx) in topCommunityProjects" :key="project.id">
                <td>
                  <span class="rank-badge">{{ idx + 1 }}</span>
                </td>
                <td class="font-medium">{{ project.name }}</td>
                <td>
                  <span
                    class="badge"
                    :class="project.source === 'GitLab' ? 'badge-gitlab' : 'badge-github'"
                  >
                    {{ project.source }}
                  </span>
                </td>
                <td>
                  <strong>{{ (project.watchers_count ?? 0).toLocaleString() }}</strong>
                </td>
                <td>
                  <a
                    :href="project.html_url"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="ext-link"
                  >
                    <span>Open</span>
                    <ExternalLink :size="13" />
                  </a>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="card">
        <div class="section-header">
          <h3 class="section-title">
            <Star :size="18" class="icon-accent" />
            <span>Top 5 {{ orgDisplayName }} Open Source Projects by Stars</span>
          </h3>
        </div>
        <div v-if="projectsError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ projectsError }}</span>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadProjects">Retry</button>
        </div>
        <div v-else-if="loadingProjects" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading organization projects...</span>
        </div>
        <div v-else class="table-container">
          <table class="data-table">
            <thead>
              <tr>
                <th>#</th>
                <th>Name</th>
                <th>Stars</th>
                <th>Forks</th>
                <th>URL</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="topOrgProjects.length === 0">
                <td colspan="5" class="empty-cell">No organization projects found.</td>
              </tr>
              <tr v-for="(project, idx) in topOrgProjects" :key="project.id">
                <td>
                  <span class="rank-badge">{{ idx + 1 }}</span>
                </td>
                <td class="font-medium">{{ project.name }}</td>
                <td>
                  <strong>{{ (project.watchers_count ?? 0).toLocaleString() }}</strong>
                </td>
                <td>{{ (project.forks ?? 0).toLocaleString() }}</td>
                <td>
                  <a
                    :href="project.html_url"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="ext-link"
                  >
                    <span>Open</span>
                    <ExternalLink :size="13" />
                  </a>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <!-- Top 10 Newest Organization Projects -->
    <section class="card">
      <div class="section-header">
        <h3 class="section-title">
          <Sparkles :size="18" class="icon-accent" />
          <span>Top 10 Newest Organization Projects</span>
        </h3>
      </div>
      <div v-if="projectsError" class="error-box">
        <AlertCircle :size="18" />
        <span>{{ projectsError }}</span>
        <button type="button" class="btn btn-secondary btn-sm" @click="loadProjects">Retry</button>
      </div>
      <div v-else-if="loadingProjects" class="loading-box">
        <Loader2 :size="18" class="spin" />
        <span>Loading newest organization projects...</span>
      </div>
      <div v-else class="table-container">
        <table class="data-table">
          <thead>
            <tr>
              <th>#</th>
              <th>Name</th>
              <th>URL</th>
              <th>Created</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="newestOrgProjects.length === 0">
              <td colspan="4" class="empty-cell">No organization projects found.</td>
            </tr>
            <tr v-for="(project, idx) in newestOrgProjects" :key="project.id">
              <td>
                <span class="rank-badge">{{ idx + 1 }}</span>
              </td>
              <td class="font-medium">{{ project.name }}</td>
              <td>
                <a
                  :href="project.html_url"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="ext-link"
                >
                  <span>{{ project.html_url }}</span>
                  <ExternalLink :size="13" />
                </a>
              </td>
              <td>{{ formatDate(project.created_at) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </div>
</template>

<style scoped>
.stats-view {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.icon-accent {
  color: var(--zenika-red);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
}

.kpi-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 10px;
  flex-shrink: 0;
}

.kpi-icon-red {
  background-color: var(--zenika-red-soft);
  color: var(--zenika-red);
}

.kpi-icon-indigo {
  background-color: rgba(99, 102, 241, 0.12);
  color: #6366f1;
}

.kpi-content {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.kpi-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-muted);
  text-transform: uppercase;
  letter-spacing: 0.03em;
}

.kpi-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.2;
}

.two-col-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background-color: var(--bg-subtle);
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 700;
}

.font-medium {
  font-weight: 600;
}

.ext-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 500;
}

.empty-cell {
  text-align: center;
  color: var(--text-muted);
  padding: 24px 16px;
}

.error-box {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px;
  border-radius: var(--radius-sm);
  color: var(--zenika-red);
  background-color: var(--zenika-red-soft);
  font-size: 13px;
}

.loading-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 180px;
  color: var(--text-muted);
  font-size: 13px;
}

.kpi-value-muted {
  color: var(--text-muted);
}

.skeleton-value {
  display: inline-block;
  width: 64px;
  height: 24px;
  margin-top: 2px;
  border-radius: 6px;
  background-color: var(--bg-subtle);
  animation: pulse 1.4s ease-in-out infinite;
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

@keyframes pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.45;
  }
}

@media (max-width: 1024px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .two-col-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 600px) {
  .kpi-grid {
    grid-template-columns: 1fr;
  }
}
</style>
