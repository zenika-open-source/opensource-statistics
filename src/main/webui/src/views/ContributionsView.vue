<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import {
  AlertCircle,
  BarChart3,
  Calendar,
  CheckCircle2,
  GitBranch,
  Loader2,
  RefreshCw,
  User,
} from 'lucide-vue-next'
import ChartStackedBar from '../components/ChartStackedBar.vue'
import { api, isAbortError } from '../services/api'
import type { DashboardConfig, Member, StatsContribution } from '../types/api'

const props = defineProps<{
  config: DashboardConfig | null
}>()

const MONTH_LABELS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
const FULL_MONTHS = [
  'JANUARY',
  'FEBRUARY',
  'MARCH',
  'APRIL',
  'MAY',
  'JUNE',
  'JULY',
  'AUGUST',
  'SEPTEMBER',
  'OCTOBER',
  'NOVEMBER',
  'DECEMBER',
]

const currentYear = new Date().getFullYear()
const availableYears = computed(() => {
  const years: number[] = []
  for (let y = currentYear + 1; y >= currentYear - 5; y--) {
    years.push(y)
  }
  return years
})

const selectedYear = ref<number>(currentYear)
const selectedMemberId = ref<string>('')

const members = ref<Member[]>([])
const contributions = ref<StatsContribution[]>([])

const loadingMembers = ref(true)
const membersError = ref<string | null>(null)
const loadingContributions = ref(true)
const contributionsError = ref<string | null>(null)
const syncing = ref(false)
const syncFeedback = ref<{ type: 'success' | 'error'; message: string } | null>(null)

function parseMonthIndex(raw: string): number {
  const normalized = raw.trim().toUpperCase()
  const fullIdx = FULL_MONTHS.indexOf(normalized)
  if (fullIdx !== -1) {
    return fullIdx
  }
  const shortIdx = MONTH_LABELS.findIndex((m) => m.toUpperCase() === normalized)
  if (shortIdx !== -1) {
    return shortIdx
  }
  const numeric = Number.parseInt(normalized, 10)
  if (!Number.isNaN(numeric) && numeric >= 1 && numeric <= 12) {
    return numeric - 1
  }
  return -1
}

function aggregateMonthly(items: StatsContribution[]): {
  github: number[]
  gitlab: number[]
  githubTotal: number
  gitlabTotal: number
  total: number
} {
  const github = Array.from({ length: 12 }, () => 0)
  const gitlab = Array.from({ length: 12 }, () => 0)

  for (const item of items) {
    const idx = parseMonthIndex(item.month)
    if (idx === -1) {
      continue
    }
    github[idx] += item.numberOfContributionsOnGitHub ?? 0
    gitlab[idx] += item.numberOfContributionsOnGitLab ?? 0
  }

  const githubTotal = github.reduce((sum, v) => sum + v, 0)
  const gitlabTotal = gitlab.reduce((sum, v) => sum + v, 0)

  return {
    github,
    gitlab,
    githubTotal,
    gitlabTotal,
    total: githubTotal + gitlabTotal,
  }
}

function formatMemberLabel(member: Member): string {
  const fullName = [member.firstname, member.name].filter(Boolean).join(' ').trim()
  const handle = member.gitHubAccount?.login || member.gitlabAccount?.username
  if (fullName && handle) {
    return `${fullName} (@${handle})`
  }
  return fullName || handle || member.id
}

const sortedMembers = computed(() =>
  [...members.value].sort((a, b) => formatMemberLabel(a).localeCompare(formatMemberLabel(b))),
)

const activeMemberIds = computed(() => new Set(members.value.map((m) => m.id)))

const activeContributions = computed(() => {
  if (activeMemberIds.value.size === 0) {
    return contributions.value
  }
  return contributions.value.filter((c) => activeMemberIds.value.has(c.idMember))
})

const orgMonthlyStats = computed(() => aggregateMonthly(activeContributions.value))

const selectedMember = computed(
  () => members.value.find((m) => m.id === selectedMemberId.value) ?? null,
)

const memberContributions = computed(() => {
  if (!selectedMemberId.value) {
    return []
  }
  return contributions.value.filter((c) => c.idMember === selectedMemberId.value)
})

const memberMonthlyStats = computed(() => aggregateMonthly(memberContributions.value))

let membersAbortController: AbortController | null = null
let contributionsAbortController: AbortController | null = null

async function loadMembers(): Promise<void> {
  membersAbortController?.abort()
  const controller = new AbortController()
  membersAbortController = controller
  loadingMembers.value = true
  membersError.value = null
  try {
    const data = await api.getAllMembers(controller.signal)
    if (controller.signal.aborted) {
      return
    }
    members.value = Array.isArray(data) ? data : []
    if (!selectedMemberId.value && sortedMembers.value.length > 0) {
      selectedMemberId.value = sortedMembers.value[0].id
    }
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      membersError.value = err instanceof Error ? err.message : 'Failed to load members.'
    }
  } finally {
    if (membersAbortController === controller) {
      loadingMembers.value = false
    }
  }
}

async function loadContributions(year: number): Promise<void> {
  contributionsAbortController?.abort()
  const controller = new AbortController()
  contributionsAbortController = controller
  loadingContributions.value = true
  contributionsError.value = null
  try {
    const data = await api.getContributionsByYear(year, controller.signal)
    if (controller.signal.aborted) {
      return
    }
    contributions.value = Array.isArray(data) ? data : []
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      contributionsError.value =
        err instanceof Error ? err.message : 'Failed to load contributions.'
    }
  } finally {
    if (contributionsAbortController === controller) {
      loadingContributions.value = false
    }
  }
}

async function handleSyncContributions(): Promise<void> {
  if (syncing.value) {
    return
  }
  syncing.value = true
  syncFeedback.value = null
  try {
    await api.syncStatsForYear(selectedYear.value)
    await loadContributions(selectedYear.value)
    syncFeedback.value = {
      type: 'success',
      message: `Contributions synchronized for ${selectedYear.value}.`,
    }
  } catch (err) {
    syncFeedback.value = {
      type: 'error',
      message: err instanceof Error ? err.message : 'Failed to synchronize contributions.',
    }
  } finally {
    syncing.value = false
  }
}

watch(selectedYear, (year) => {
  syncFeedback.value = null
  void loadContributions(year)
})

onMounted(() => {
  void loadMembers()
  void loadContributions(selectedYear.value)
})

onUnmounted(() => {
  membersAbortController?.abort()
  contributionsAbortController?.abort()
})
</script>

<template>
  <div class="contributions-view">
    <section class="card">
      <div class="section-header">
        <div>
          <h2 class="section-title">
            <BarChart3 :size="20" class="icon-accent" />
            <span>Contributions Overview</span>
          </h2>
          <p class="section-subtitle">
            Monthly GitHub and GitLab contributions aggregated across active members.
          </p>
        </div>

        <div class="toolbar-actions">
          <label class="year-control">
            <Calendar :size="15" class="control-icon" />
            <span class="control-label">Year</span>
            <select v-model.number="selectedYear" class="select" aria-label="Select year">
              <option v-for="year in availableYears" :key="year" :value="year">
                {{ year }}
              </option>
            </select>
          </label>

          <button
            v-if="props.config?.syncButtonsEnabled"
            type="button"
            class="btn btn-primary"
            :disabled="syncing || loadingContributions"
            @click="handleSyncContributions"
          >
            <RefreshCw :size="15" :class="{ spin: syncing }" />
            <span>{{ syncing ? 'Syncing...' : 'Sync Contributions' }}</span>
          </button>
        </div>
      </div>

      <div
        v-if="syncFeedback"
        class="feedback-banner"
        :class="syncFeedback.type === 'success' ? 'feedback-success' : 'feedback-error'"
      >
        <CheckCircle2 v-if="syncFeedback.type === 'success'" :size="16" />
        <AlertCircle v-else :size="16" />
        <span>{{ syncFeedback.message }}</span>
      </div>

      <div v-if="contributionsError" class="error-box">
        <AlertCircle :size="18" />
        <span>{{ contributionsError }}</span>
        <button type="button" class="btn btn-secondary btn-sm" @click="loadContributions(selectedYear)">
          Retry
        </button>
      </div>

      <template v-else>
        <div class="summary-strip">
          <div class="summary-pill">
            <span class="dot dot-github" />
            <span class="pill-label">GitHub</span>
            <strong class="pill-value">
              {{ loadingContributions ? '…' : orgMonthlyStats.githubTotal.toLocaleString() }}
            </strong>
          </div>
          <div class="summary-pill">
            <span class="dot dot-gitlab" />
            <span class="pill-label">GitLab</span>
            <strong class="pill-value">
              {{ loadingContributions ? '…' : orgMonthlyStats.gitlabTotal.toLocaleString() }}
            </strong>
          </div>
          <div class="summary-pill summary-pill-total">
            <GitBranch :size="14" class="icon-accent" />
            <span class="pill-label">Total ({{ selectedYear }})</span>
            <strong class="pill-value">
              {{ loadingContributions ? '…' : orgMonthlyStats.total.toLocaleString() }}
            </strong>
          </div>
        </div>

        <div v-if="loadingContributions" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading contributions for {{ selectedYear }}...</span>
        </div>
        <ChartStackedBar
          v-else
          :labels="MONTH_LABELS"
          :github-data="orgMonthlyStats.github"
          :gitlab-data="orgMonthlyStats.gitlab"
          :height="340"
          :empty-message="`No contributions recorded for ${selectedYear}.`"
        />
      </template>
    </section>

    <section class="card">
      <div class="section-header">
        <div>
          <h3 class="section-title">
            <User :size="19" class="icon-accent" />
            <span>Individual Member Stats</span>
          </h3>
          <p class="section-subtitle">
            Inspect monthly GitHub and GitLab activity for a specific member in {{ selectedYear }}.
          </p>
        </div>

        <div class="member-select-wrap">
          <select
            v-model="selectedMemberId"
            class="select member-select"
            aria-label="Select member"
            :disabled="loadingMembers || sortedMembers.length === 0"
          >
            <option v-if="loadingMembers" value="">Loading members...</option>
            <option v-else-if="sortedMembers.length === 0" value="">No members available</option>
            <option v-for="member in sortedMembers" :key="member.id" :value="member.id">
              {{ formatMemberLabel(member) }}
            </option>
          </select>
        </div>
      </div>

      <div v-if="membersError" class="error-box">
        <AlertCircle :size="18" />
        <span>{{ membersError }}</span>
        <button type="button" class="btn btn-secondary btn-sm" @click="loadMembers">Retry</button>
      </div>
      <div v-else-if="loadingMembers" class="loading-box">
        <Loader2 :size="18" class="spin" />
        <span>Loading members...</span>
      </div>
      <div v-else-if="selectedMember" class="member-stats-body">
        <div class="member-kpi-grid">
          <div class="member-kpi-card">
            <span class="kpi-label">GitHub Contributions</span>
            <strong class="kpi-value kpi-github">
              {{ loadingContributions ? '…' : memberMonthlyStats.githubTotal.toLocaleString() }}
            </strong>
          </div>
          <div class="member-kpi-card">
            <span class="kpi-label">GitLab Contributions</span>
            <strong class="kpi-value kpi-gitlab">
              {{ loadingContributions ? '…' : memberMonthlyStats.gitlabTotal.toLocaleString() }}
            </strong>
          </div>
          <div class="member-kpi-card">
            <span class="kpi-label">Total ({{ selectedYear }})</span>
            <strong class="kpi-value">
              {{ loadingContributions ? '…' : memberMonthlyStats.total.toLocaleString() }}
            </strong>
          </div>
        </div>

        <div v-if="contributionsError" class="error-box">
          <AlertCircle :size="18" />
          <span>{{ contributionsError }}</span>
          <button
            type="button"
            class="btn btn-secondary btn-sm"
            @click="loadContributions(selectedYear)"
          >
            Retry
          </button>
        </div>
        <div v-else-if="loadingContributions" class="loading-box">
          <Loader2 :size="18" class="spin" />
          <span>Loading member contributions for {{ selectedYear }}...</span>
        </div>
        <ChartStackedBar
          v-else
          :labels="MONTH_LABELS"
          :github-data="memberMonthlyStats.github"
          :gitlab-data="memberMonthlyStats.gitlab"
          :height="300"
          :empty-message="`No contributions for ${formatMemberLabel(selectedMember)} in ${selectedYear}.`"
        />
      </div>
      <div v-else class="loading-box">Select a member to view monthly statistics.</div>
    </section>
  </div>
</template>

<style scoped>
.contributions-view {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.icon-accent {
  color: var(--zenika-red);
}

.toolbar-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.year-control {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-secondary);
}

.control-icon {
  color: var(--text-muted);
}

.control-label {
  font-weight: 600;
}

.member-select-wrap {
  min-width: 260px;
}

.member-select {
  width: 100%;
}

.summary-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 18px;
}

.summary-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  background-color: var(--bg-subtle);
  border: 1px solid var(--border-color);
  font-size: 13px;
}

.summary-pill-total {
  border-color: var(--zenika-red-soft);
  background-color: var(--zenika-red-soft);
}

.dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
}

.dot-github {
  background-color: #e5194d;
}

.dot-gitlab {
  background-color: #6366f1;
}

.pill-label {
  color: var(--text-secondary);
}

.pill-value {
  color: var(--text-primary);
  font-weight: 700;
}

.member-stats-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.member-kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.member-kpi-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px 16px;
  border-radius: var(--radius-sm);
  background-color: var(--bg-subtle);
  border: 1px solid var(--border-color);
}

.kpi-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-muted);
  text-transform: uppercase;
  letter-spacing: 0.03em;
}

.kpi-value {
  font-size: 22px;
  font-weight: 700;
  color: var(--text-primary);
}

.kpi-github {
  color: #e5194d;
}

.kpi-gitlab {
  color: #6366f1;
}

.feedback-banner {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  margin-bottom: 16px;
  font-size: 13px;
  font-weight: 500;
}

.feedback-success {
  background-color: rgba(16, 185, 129, 0.12);
  color: #10b981;
  border: 1px solid rgba(16, 185, 129, 0.25);
}

.feedback-error {
  background-color: var(--zenika-red-soft);
  color: var(--zenika-red);
  border: 1px solid rgba(229, 25, 77, 0.25);
}

.error-box {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px;
  border-radius: var(--radius-sm);
  background-color: var(--zenika-red-soft);
  color: var(--zenika-red);
  font-size: 13px;
}

.loading-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 200px;
  color: var(--text-muted);
  font-size: 13px;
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

@media (max-width: 768px) {
  .member-kpi-grid {
    grid-template-columns: 1fr;
  }

  .member-select-wrap {
    width: 100%;
  }
}
</style>
