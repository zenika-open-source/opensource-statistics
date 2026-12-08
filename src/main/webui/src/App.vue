<script setup lang="ts">
import { onMounted, ref } from 'vue'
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

async function loadConfig(): Promise<void> {
  try {
    config.value = await api.getDashboardConfig()
  } catch {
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
      <ContributionsView v-if="activeTab === 'contributions'" :config="config" />
      <MembersView v-else-if="activeTab === 'members'" :config="config" />
      <ProjectsView v-else-if="activeTab === 'projects'" :config="config" />
      <OrgProjectsView v-else-if="activeTab === 'org-projects'" :config="config" />
      <StatsView v-else-if="activeTab === 'stats'" :config="config" />
    </main>
  </div>
</template>
