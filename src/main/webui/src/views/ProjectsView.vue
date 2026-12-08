<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import {
  ArrowDownWideNarrow,
  ArrowUpNarrowWide,
  FolderGit2,
  Loader2,
  RefreshCw,
  Search,
  X,
} from 'lucide-vue-next'
import ProjectTable from '../components/ProjectTable.vue'
import { api, isAbortError } from '../services/api'
import type { DashboardConfig, Project } from '../types/api'

type SortField = 'name' | 'stars' | 'forks' | 'activity'
type SortDirection = 'asc' | 'desc'

const props = defineProps<{
  config: DashboardConfig | null
}>()

const allProjects = ref<Project[]>([])
const loading = ref(true)
const error = ref<string | null>(null)

const searchQuery = ref('')
const sortField = ref<SortField>('stars')
const sortDirection = ref<SortDirection>('desc')

const syncing = ref(false)
const syncFeedback = ref<{ type: 'success' | 'error'; message: string } | null>(null)

let projectsController: AbortController | null = null

async function loadProjects(): Promise<void> {
  projectsController?.abort()
  const controller = new AbortController()
  projectsController = controller
  loading.value = true
  error.value = null
  try {
    allProjects.value = await api.getAllProjects(controller.signal)
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      error.value = err instanceof Error ? err.message : 'Failed to load projects.'
    }
  } finally {
    if (projectsController === controller) {
      loading.value = false
    }
  }
}

onMounted(() => {
  void loadProjects()
})

onUnmounted(() => {
  projectsController?.abort()
})

async function handleSyncProjects(): Promise<void> {
  syncing.value = true
  syncFeedback.value = null
  try {
    const result = await api.syncPersonalProjects()
    await loadProjects()
    syncFeedback.value = {
      type: 'success',
      message: result?.trim() || 'Personal projects synchronized successfully.',
    }
  } catch (err) {
    syncFeedback.value = {
      type: 'error',
      message: err instanceof Error ? err.message : 'Failed to synchronize personal projects.',
    }
  } finally {
    syncing.value = false
  }
}

function toggleSortDirection(): void {
  sortDirection.value = sortDirection.value === 'asc' ? 'desc' : 'asc'
}

function handleSortFieldChange(): void {
  sortDirection.value = sortField.value === 'name' ? 'asc' : 'desc'
}

const personalProjects = computed(() =>
  allProjects.value.filter((project) => project.source !== 'GitHub Organization'),
)

const filteredProjects = computed(() => {
  const query = searchQuery.value.trim().toLowerCase()
  if (!query) {
    return personalProjects.value
  }
  return personalProjects.value.filter((project) =>
    [project.name, project.full_name, project.html_url, project.source].some((value) =>
      value?.toLowerCase().includes(query),
    ),
  )
})

const sortedProjects = computed(() => {
  const dir = sortDirection.value === 'asc' ? 1 : -1
  return [...filteredProjects.value].sort((a, b) => {
    switch (sortField.value) {
      case 'name':
        return a.name.localeCompare(b.name) * dir
      case 'stars':
        return ((a.watchers_count ?? 0) - (b.watchers_count ?? 0)) * dir
      case 'forks':
        return ((a.forks ?? 0) - (b.forks ?? 0)) * dir
      case 'activity': {
        const timeA = a.lastActivityAt ? Date.parse(a.lastActivityAt) : 0
        const timeB = b.lastActivityAt ? Date.parse(b.lastActivityAt) : 0
        const safeA = Number.isNaN(timeA) ? 0 : timeA
        const safeB = Number.isNaN(timeB) ? 0 : timeB
        return (safeA - safeB) * dir
      }
    }
  })
})
</script>

<template>
  <section class="card">
    <div class="section-header">
      <div>
        <h2 class="section-title">
          <FolderGit2 :size="20" class="title-icon" />
          <span>Members Projects</span>
          <span class="badge badge-neutral">
            <template v-if="searchQuery.trim()">
              {{ sortedProjects.length }} / {{ personalProjects.length }}
            </template>
            <template v-else>{{ personalProjects.length }}</template>
          </span>
        </h2>
        <p class="section-subtitle">Personal open source repositories created by members.</p>
      </div>

      <button
        v-if="props.config?.syncButtonsEnabled"
        type="button"
        class="btn btn-primary"
        :disabled="syncing"
        @click="handleSyncProjects"
      >
        <Loader2 v-if="syncing" :size="15" class="spin" />
        <RefreshCw v-else :size="15" />
        <span>{{ syncing ? 'Syncing...' : 'Sync Personal Projects' }}</span>
      </button>
    </div>

    <div
      v-if="syncFeedback"
      class="feedback-banner"
      :class="syncFeedback.type === 'error' ? 'is-error' : 'is-success'"
    >
      <span>{{ syncFeedback.message }}</span>
      <button
        type="button"
        class="feedback-close"
        aria-label="Dismiss message"
        @click="syncFeedback = null"
      >
        <X :size="14" />
      </button>
    </div>

    <div class="toolbar">
      <div class="search-wrapper">
        <Search :size="16" class="search-icon" />
        <input
          v-model="searchQuery"
          type="text"
          class="input search-input"
          placeholder="Search by name, full name, URL, or source..."
        />
        <button
          v-if="searchQuery"
          type="button"
          class="clear-btn"
          aria-label="Clear search"
          @click="searchQuery = ''"
        >
          <X :size="14" />
        </button>
      </div>

      <div class="sort-controls">
        <label class="sort-label" for="projects-sort">Sort by</label>
        <select
          id="projects-sort"
          v-model="sortField"
          class="select"
          @change="handleSortFieldChange"
        >
          <option value="name">Name</option>
          <option value="stars">Stars</option>
          <option value="forks">Forks</option>
          <option value="activity">Activity</option>
        </select>
        <button
          type="button"
          class="btn btn-secondary"
          :title="sortDirection === 'asc' ? 'Ascending' : 'Descending'"
          @click="toggleSortDirection"
        >
          <ArrowUpNarrowWide v-if="sortDirection === 'asc'" :size="15" />
          <ArrowDownWideNarrow v-else :size="15" />
          <span>{{ sortDirection === 'asc' ? 'Asc' : 'Desc' }}</span>
        </button>
      </div>
    </div>

    <div v-if="error" class="error-box">
      <span>{{ error }}</span>
      <button type="button" class="btn btn-secondary" @click="loadProjects">Retry</button>
    </div>

    <ProjectTable
      v-else
      :projects="sortedProjects"
      :loading="loading"
      :show-activity="true"
      empty-message="No personal projects match your search."
    />
  </section>
</template>

<style scoped>
.title-icon {
  color: var(--zenika-red);
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.search-wrapper {
  position: relative;
  flex: 1;
  min-width: 240px;
  max-width: 440px;
}

.search-icon {
  position: absolute;
  left: 12px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--text-muted);
  pointer-events: none;
}

.search-input {
  width: 100%;
  padding-left: 36px;
  padding-right: 32px;
}

.clear-btn {
  position: absolute;
  right: 8px;
  top: 50%;
  transform: translateY(-50%);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border: none;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--text-muted);
  cursor: pointer;
}

.clear-btn:hover {
  background-color: var(--bg-subtle);
  color: var(--text-primary);
}

.sort-controls {
  display: flex;
  align-items: center;
  gap: 8px;
}

.sort-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-muted);
}

.feedback-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  margin-bottom: 16px;
  font-size: 13px;
  font-weight: 500;
}

.feedback-banner.is-success {
  background-color: rgba(22, 163, 74, 0.12);
  color: #15803d;
  border: 1px solid rgba(22, 163, 74, 0.25);
}

.feedback-banner.is-error {
  background-color: var(--zenika-red-soft);
  color: var(--zenika-red);
  border: 1px solid rgba(229, 25, 77, 0.25);
}

.feedback-close {
  border: none;
  background: transparent;
  color: inherit;
  cursor: pointer;
  display: inline-flex;
  padding: 2px;
}

.error-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 40px 16px;
  color: var(--zenika-red);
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
