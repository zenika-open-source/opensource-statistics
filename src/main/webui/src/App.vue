<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { AlertCircle, X } from 'lucide-vue-next'
import AppHeader from './components/AppHeader.vue'
import { useTheme } from './composables/useTheme'
import { api } from './services/api'
import type { DashboardConfig, TabId } from './types/api'
import ContributionsView from './views/ContributionsView.vue'
import MembersView from './views/MembersView.vue'
import OrgProjectsView from './views/OrgProjectsView.vue'
import ProjectsView from './views/ProjectsView.vue'
import StatsView from './views/StatsView.vue'

useTheme()

const activeTab = ref<TabId>('contributions')
const config = ref<DashboardConfig | null>(null)
const configError = ref<string | null>(null)

async function loadConfig(): Promise<void> {
  configError.value = null
  try {
    config.value = await api.getDashboardConfig()
  } catch (err) {
    const detail = err instanceof Error ? err.message : 'Unknown error'
    configError.value = `Unable to load backend configuration (${detail}). Using default settings.`
    config.value = {
      organizationDisplayName: 'Zenika',
      organizationName: 'Zenika',
      syncButtonsEnabled: false,
      lastExecutionDate: null,
    }
  }
}

onMounted(() => {
  void loadConfig()
})
</script>

<template>
  <div class="app-shell">
    <AppHeader v-model:activeTab="activeTab" :config="config" />

    <main class="app-main">
      <div v-if="configError" class="global-error-banner" role="alert">
        <AlertCircle :size="16" class="banner-icon" />
        <span class="banner-text">{{ configError }}</span>
        <button type="button" class="btn btn-secondary btn-sm" @click="loadConfig">Retry</button>
        <button
          type="button"
          class="banner-close"
          aria-label="Dismiss error"
          @click="configError = null"
        >
          <X :size="14" />
        </button>
      </div>

      <ContributionsView v-if="activeTab === 'contributions'" :config="config" />
      <MembersView v-else-if="activeTab === 'members'" :config="config" />
      <ProjectsView v-else-if="activeTab === 'projects'" :config="config" />
      <OrgProjectsView v-else-if="activeTab === 'org-projects'" :config="config" />
      <StatsView v-else-if="activeTab === 'stats'" :config="config" />
    </main>
  </div>
</template>

<style scoped>
.global-error-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  margin-bottom: 16px;
  border-radius: var(--radius-sm);
  background-color: var(--zenika-red-soft);
  color: var(--zenika-red);
  border: 1px solid rgba(229, 25, 77, 0.25);
  font-size: 13px;
  font-weight: 500;
}

.banner-icon {
  flex-shrink: 0;
}

.banner-text {
  flex: 1;
  min-width: 0;
}

.banner-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 4px;
  border: none;
  background: transparent;
  color: inherit;
  cursor: pointer;
  border-radius: 4px;
  opacity: 0.8;
}

.banner-close:hover {
  opacity: 1;
}
</style>
