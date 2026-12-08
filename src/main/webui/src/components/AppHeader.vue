<script setup lang="ts">
import { computed } from 'vue'
import {
  BarChart3,
  Building2,
  Clock,
  FolderGit2,
  Moon,
  Sun,
  TrendingUp,
  Users,
} from 'lucide-vue-next'
import { useTheme } from '../composables/useTheme'
import type { DashboardConfig, TabId } from '../types/api'

const props = defineProps<{
  activeTab: TabId
  config: DashboardConfig | null
}>()

const emit = defineEmits<{
  (e: 'update:activeTab', tab: TabId): void
}>()

const { isDark, toggleTheme } = useTheme()

const tabs: Array<{ id: TabId; label: string; icon: typeof BarChart3 }> = [
  { id: 'contributions', label: 'Contributions', icon: BarChart3 },
  { id: 'members', label: 'Members', icon: Users },
  { id: 'projects', label: 'Members Projects', icon: FolderGit2 },
  { id: 'org-projects', label: 'Org Projects', icon: Building2 },
  { id: 'stats', label: 'Stats', icon: TrendingUp },
]

const dashboardTitle = computed(() => {
  const name = props.config?.organizationDisplayName?.trim()
  return name ? `${name} Dashboard` : 'Zenika Open Source Dashboard'
})

const formattedLastSync = computed(() => {
  const raw = props.config?.lastExecutionDate
  if (!raw) {
    return 'Never'
  }
  if (/^\d{2}\/\d{2}\/\d{4}/.test(raw)) {
    return raw
  }
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) {
    return raw
  }
  return new Intl.DateTimeFormat('fr-FR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(date)
})
</script>

<template>
  <header class="app-header">
    <div class="header-inner">
      <div class="header-top">
        <div class="brand">
          <svg
            class="zenika-logo"
            viewBox="0 0 40 40"
            width="34"
            height="34"
            fill="none"
            xmlns="http://www.w3.org/2000/svg"
            aria-hidden="true"
          >
            <circle cx="20" cy="20" r="20" fill="#e5194d" />
            <path
              d="M12 13.5H28L15.2 26.5H28"
              stroke="#ffffff"
              stroke-width="3.4"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
          </svg>
          <div class="brand-text">
            <h1 class="brand-title">{{ dashboardTitle }}</h1>
            <span class="brand-subtitle">Open Source Statistics</span>
          </div>
        </div>

        <div class="header-actions">
          <span class="badge badge-neutral sync-badge" title="Last synchronization date">
            <Clock :size="13" />
            <span>Last sync: {{ formattedLastSync }}</span>
          </span>

          <button
            type="button"
            class="btn btn-secondary theme-toggle"
            :aria-label="isDark ? 'Switch to light theme' : 'Switch to dark theme'"
            :title="isDark ? 'Switch to light theme' : 'Switch to dark theme'"
            @click="toggleTheme"
          >
            <Sun v-if="isDark" :size="16" />
            <Moon v-else :size="16" />
            <span class="theme-label">{{ isDark ? 'Light' : 'Dark' }}</span>
          </button>
        </div>
      </div>

      <nav class="header-nav" aria-label="Dashboard sections">
        <button
          v-for="tab in tabs"
          :key="tab.id"
          type="button"
          class="nav-tab"
          :class="{ 'is-active': activeTab === tab.id }"
          @click="emit('update:activeTab', tab.id)"
        >
          <component :is="tab.icon" :size="16" />
          <span>{{ tab.label }}</span>
        </button>
      </nav>
    </div>
  </header>
</template>

<style scoped>
.app-header {
  background-color: var(--bg-card);
  border-bottom: 1px solid var(--border-color);
  position: sticky;
  top: 0;
  z-index: 30;
}

.header-inner {
  max-width: 1280px;
  margin: 0 auto;
  padding: 14px 24px 0;
}

.header-top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.zenika-logo {
  flex-shrink: 0;
}

.brand-text {
  display: flex;
  flex-direction: column;
}

.brand-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.2;
}

.brand-subtitle {
  font-size: 12px;
  color: var(--text-muted);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.sync-badge {
  font-weight: 500;
}

.theme-toggle {
  padding: 6px 12px;
}

.header-nav {
  display: flex;
  align-items: center;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: none;
}

.header-nav::-webkit-scrollbar {
  display: none;
}

.nav-tab {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: var(--text-muted);
  font-weight: 600;
  font-size: 13px;
  cursor: pointer;
  white-space: nowrap;
  transition: color 0.15s ease, border-color 0.15s ease;
}

.nav-tab:hover {
  color: var(--text-primary);
}

.nav-tab.is-active {
  color: var(--zenika-red);
  border-bottom-color: var(--zenika-red);
}

@media (max-width: 768px) {
  .header-inner {
    padding: 12px 16px 0;
  }

  .theme-label {
    display: none;
  }
}
</style>
