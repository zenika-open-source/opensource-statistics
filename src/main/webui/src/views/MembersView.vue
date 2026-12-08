<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  ExternalLink,
  Loader2,
  MapPin,
  Pencil,
  RefreshCw,
  Search,
  Users,
  X,
} from 'lucide-vue-next'
import MemberEditModal from '../components/MemberEditModal.vue'
import { api, isAbortError } from '../services/api'
import type { DashboardConfig, Member } from '../types/api'

type SortField = 'firstname' | 'name' | 'github' | 'gitlab' | 'city'
type SortDirection = 'asc' | 'desc'

const props = defineProps<{
  config: DashboardConfig | null
}>()

const members = ref<Member[]>([])
const loading = ref(true)
const error = ref<string | null>(null)

const searchQuery = ref('')
const sortField = ref<SortField>('firstname')
const sortDirection = ref<SortDirection>('asc')

const syncing = ref(false)
const syncFeedback = ref<{ type: 'success' | 'error'; message: string } | null>(null)

const editingMember = ref<Member | null>(null)

let membersController: AbortController | null = null

async function loadMembers(): Promise<void> {
  membersController?.abort()
  const controller = new AbortController()
  membersController = controller
  loading.value = true
  error.value = null
  try {
    members.value = await api.getAllMembers(controller.signal)
  } catch (err) {
    if (!isAbortError(err) && !controller.signal.aborted) {
      error.value = err instanceof Error ? err.message : 'Failed to load members.'
    }
  } finally {
    if (membersController === controller) {
      loading.value = false
    }
  }
}

onMounted(() => {
  void loadMembers()
})

onUnmounted(() => {
  membersController?.abort()
})

async function handleSyncMembers(): Promise<void> {
  syncing.value = true
  syncFeedback.value = null
  try {
    const result = await api.syncMembers()
    await loadMembers()
    syncFeedback.value = {
      type: 'success',
      message: result?.trim() || 'Members synchronized successfully.',
    }
  } catch (err) {
    syncFeedback.value = {
      type: 'error',
      message: err instanceof Error ? err.message : 'Failed to synchronize members.',
    }
  } finally {
    syncing.value = false
  }
}

function toggleSort(field: SortField): void {
  if (sortField.value === field) {
    sortDirection.value = sortDirection.value === 'asc' ? 'desc' : 'asc'
  } else {
    sortField.value = field
    sortDirection.value = 'asc'
  }
}

function getSortValue(member: Member, field: SortField): string {
  switch (field) {
    case 'firstname':
      return (member.firstname ?? '').toLowerCase()
    case 'name':
      return (member.name ?? '').toLowerCase()
    case 'github':
      return (member.gitHubAccount?.login ?? '').toLowerCase()
    case 'gitlab':
      return (member.gitlabAccount?.username ?? '').toLowerCase()
    case 'city':
      return (member.city ?? '').toLowerCase()
  }
}

const filteredMembers = computed(() => {
  const query = searchQuery.value.trim().toLowerCase()
  if (!query) {
    return members.value
  }
  return members.value.filter((member) => {
    const fields = [
      member.firstname,
      member.name,
      member.city,
      member.gitHubAccount?.login,
      member.gitlabAccount?.username,
      member.gitlabAccount?.name,
    ]
    return fields.some((value) => value?.toLowerCase().includes(query))
  })
})

const sortedMembers = computed(() => {
  const direction = sortDirection.value === 'asc' ? 1 : -1
  return [...filteredMembers.value].sort((a, b) => {
    const valA = getSortValue(a, sortField.value)
    const valB = getSortValue(b, sortField.value)
    if (!valA && valB) return 1
    if (valA && !valB) return -1
    return valA.localeCompare(valB) * direction
  })
})

function handleMemberSaved(updated: Member): void {
  const index = members.value.findIndex((m) => m.id === updated.id)
  if (index !== -1) {
    members.value[index] = updated
  } else {
    void loadMembers()
  }
  editingMember.value = null
}

function getGitLabUrl(member: Member): string | null {
  if (!member.gitlabAccount) {
    return null
  }
  return member.gitlabAccount.web_url || `https://gitlab.com/${member.gitlabAccount.username}`
}
</script>

<template>
  <section class="view-stack">
    <div class="card">
      <div class="section-header">
        <div>
          <h2 class="section-title">
            <Users :size="20" class="title-icon" />
            <span>Members</span>
            <span class="badge badge-neutral">
              <template v-if="searchQuery.trim()">
                {{ sortedMembers.length }} / {{ members.length }}
              </template>
              <template v-else>{{ members.length }}</template>
            </span>
          </h2>
          <p class="section-subtitle">Organization members directory and GitHub/GitLab mapping.</p>
        </div>

        <button
          v-if="props.config?.syncButtonsEnabled"
          type="button"
          class="btn btn-primary"
          :disabled="syncing"
          @click="handleSyncMembers"
        >
          <Loader2 v-if="syncing" :size="15" class="spin" />
          <RefreshCw v-else :size="15" />
          <span>{{ syncing ? 'Syncing...' : 'Sync Members' }}</span>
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
            placeholder="Search by name, GitHub, GitLab, or city..."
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
      </div>

      <div v-if="loading" class="state-box">
        <Loader2 :size="20" class="spin" />
        <span>Loading members...</span>
      </div>

      <div v-else-if="error" class="state-box is-error">
        <span>{{ error }}</span>
        <button type="button" class="btn btn-secondary" @click="loadMembers">Retry</button>
      </div>

      <div v-else-if="sortedMembers.length === 0" class="state-box">
        <span>No members match your search.</span>
      </div>

      <div v-else class="table-container">
        <table class="data-table">
          <thead>
            <tr>
              <th>
                <button type="button" class="sort-header" @click="toggleSort('firstname')">
                  <span>Firstname</span>
                  <ArrowUp v-if="sortField === 'firstname' && sortDirection === 'asc'" :size="13" />
                  <ArrowDown
                    v-else-if="sortField === 'firstname' && sortDirection === 'desc'"
                    :size="13"
                  />
                  <ArrowUpDown v-else :size="13" class="sort-idle" />
                </button>
              </th>
              <th>
                <button type="button" class="sort-header" @click="toggleSort('name')">
                  <span>Name</span>
                  <ArrowUp v-if="sortField === 'name' && sortDirection === 'asc'" :size="13" />
                  <ArrowDown
                    v-else-if="sortField === 'name' && sortDirection === 'desc'"
                    :size="13"
                  />
                  <ArrowUpDown v-else :size="13" class="sort-idle" />
                </button>
              </th>
              <th>
                <button type="button" class="sort-header" @click="toggleSort('github')">
                  <span>GitHub</span>
                  <ArrowUp v-if="sortField === 'github' && sortDirection === 'asc'" :size="13" />
                  <ArrowDown
                    v-else-if="sortField === 'github' && sortDirection === 'desc'"
                    :size="13"
                  />
                  <ArrowUpDown v-else :size="13" class="sort-idle" />
                </button>
              </th>
              <th>
                <button type="button" class="sort-header" @click="toggleSort('gitlab')">
                  <span>GitLab</span>
                  <ArrowUp v-if="sortField === 'gitlab' && sortDirection === 'asc'" :size="13" />
                  <ArrowDown
                    v-else-if="sortField === 'gitlab' && sortDirection === 'desc'"
                    :size="13"
                  />
                  <ArrowUpDown v-else :size="13" class="sort-idle" />
                </button>
              </th>
              <th>
                <button type="button" class="sort-header" @click="toggleSort('city')">
                  <span>City</span>
                  <ArrowUp v-if="sortField === 'city' && sortDirection === 'asc'" :size="13" />
                  <ArrowDown
                    v-else-if="sortField === 'city' && sortDirection === 'desc'"
                    :size="13"
                  />
                  <ArrowUpDown v-else :size="13" class="sort-idle" />
                </button>
              </th>
              <th v-if="props.config?.syncButtonsEnabled" class="actions-col">Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="member in sortedMembers" :key="member.id">
              <td>{{ member.firstname || '—' }}</td>
              <td class="font-medium">{{ member.name || '—' }}</td>
              <td>
                <a
                  v-if="member.gitHubAccount?.login"
                  :href="`https://github.com/${member.gitHubAccount.login}`"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="external-link"
                >
                  <span>@{{ member.gitHubAccount.login }}</span>
                  <ExternalLink :size="12" />
                </a>
                <span v-else class="text-muted">—</span>
              </td>
              <td>
                <a
                  v-if="member.gitlabAccount && getGitLabUrl(member)"
                  :href="getGitLabUrl(member)!"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="external-link"
                >
                  <span>@{{ member.gitlabAccount.username }}</span>
                  <ExternalLink :size="12" />
                </a>
                <span v-else class="text-muted">—</span>
              </td>
              <td>
                <span v-if="member.city" class="city-pill">
                  <MapPin :size="12" />
                  <span>{{ member.city }}</span>
                </span>
                <span v-else class="text-muted">—</span>
              </td>
              <td v-if="props.config?.syncButtonsEnabled" class="actions-col">
                <button
                  type="button"
                  class="btn btn-secondary btn-sm"
                  @click="editingMember = member"
                >
                  <Pencil :size="13" />
                  <span>Edit</span>
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <MemberEditModal
      :member="editingMember"
      @close="editingMember = null"
      @saved="handleMemberSaved"
    />
  </section>
</template>

<style scoped>
.view-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.title-icon {
  color: var(--zenika-red);
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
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

.sort-header {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 0;
  border: none;
  background: transparent;
  color: inherit;
  font: inherit;
  text-transform: inherit;
  letter-spacing: inherit;
  cursor: pointer;
}

.sort-header:hover {
  color: var(--text-primary);
}

.sort-idle {
  opacity: 0.45;
}

.external-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 500;
}

.city-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--text-secondary);
}

.font-medium {
  font-weight: 600;
}

.text-muted {
  color: var(--text-muted);
}

.actions-col {
  text-align: right;
  width: 1%;
  white-space: nowrap;
}

.btn-sm {
  padding: 5px 10px;
  font-size: 12px;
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

.state-box.is-error {
  color: var(--zenika-red);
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
