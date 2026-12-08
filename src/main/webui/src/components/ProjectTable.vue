<script setup lang="ts">
import { ExternalLink, GitFork, Loader2, Star } from 'lucide-vue-next'
import type { Project, ProjectSource } from '../types/api'

defineProps<{
  projects: Project[]
  loading: boolean
  showActivity?: boolean
  emptyMessage?: string
}>()

const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000

function getSourceBadgeClass(source: ProjectSource): string {
  switch (source) {
    case 'GitHub':
      return 'badge-github'
    case 'GitLab':
      return 'badge-gitlab'
    case 'GitHub Organization':
      return 'badge-org'
    default:
      return 'badge-neutral'
  }
}

function isRecentActivity(raw: string | null): boolean {
  if (!raw) {
    return false
  }
  const timestamp = Date.parse(raw)
  if (Number.isNaN(timestamp)) {
    return false
  }
  return Date.now() - timestamp <= THIRTY_DAYS_MS
}

function formatActivityDate(raw: string | null): string {
  if (!raw) {
    return '—'
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return raw
  }
  return date.toISOString().slice(0, 10)
}
</script>

<template>
  <div v-if="loading" class="state-box">
    <Loader2 :size="20" class="spin" />
    <span>Loading projects...</span>
  </div>

  <div v-else-if="projects.length === 0" class="state-box">
    <span>{{ emptyMessage || 'No projects found.' }}</span>
  </div>

  <div v-else class="table-container">
    <table class="data-table">
      <thead>
        <tr>
          <th>Name</th>
          <th>Full Name</th>
          <th>URL</th>
          <th class="num-col">Stars</th>
          <th class="num-col">Forks</th>
          <th>Source</th>
          <th v-if="showActivity">Activity</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="project in projects" :key="project.id">
          <td>
            <div class="name-cell">
              <span class="font-medium">{{ project.name }}</span>
              <span v-if="project.fork" class="badge badge-neutral mini-badge">Fork</span>
              <span v-if="project.archived" class="badge badge-neutral mini-badge">Archived</span>
            </div>
          </td>
          <td class="text-secondary">{{ project.full_name }}</td>
          <td>
            <a
              :href="project.html_url"
              target="_blank"
              rel="noopener noreferrer"
              class="external-link"
            >
              <span class="url-text">{{ project.html_url }}</span>
              <ExternalLink :size="12" />
            </a>
          </td>
          <td class="num-col">
            <span class="metric-cell">
              <Star :size="13" class="star-icon" />
              <span>{{ project.watchers_count ?? 0 }}</span>
            </span>
          </td>
          <td class="num-col">
            <span class="metric-cell">
              <GitFork :size="13" class="fork-icon" />
              <span>{{ project.forks ?? 0 }}</span>
            </span>
          </td>
          <td>
            <span class="badge" :class="getSourceBadgeClass(project.source)">
              {{ project.source }}
            </span>
          </td>
          <td v-if="showActivity">
            <span
              v-if="project.lastActivityAt && isRecentActivity(project.lastActivityAt)"
              class="badge badge-red"
              title="Active within the last 30 days"
            >
              🔥 {{ formatActivityDate(project.lastActivityAt) }}
            </span>
            <span v-else class="text-muted">
              {{ formatActivityDate(project.lastActivityAt) }}
            </span>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
.name-cell {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.font-medium {
  font-weight: 600;
}

.text-secondary {
  color: var(--text-secondary);
}

.text-muted {
  color: var(--text-muted);
}

.mini-badge {
  padding: 1px 7px;
  font-size: 11px;
}

.external-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 320px;
}

.url-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.num-col {
  text-align: right;
  white-space: nowrap;
}

.metric-cell {
  display: inline-flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  font-variant-numeric: tabular-nums;
}

.star-icon {
  color: #eab308;
}

.fork-icon {
  color: var(--text-muted);
}

.state-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 40px 16px;
  color: var(--text-muted);
  border: 1px dashed var(--border-color);
  border-radius: var(--radius-card);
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
</style>
