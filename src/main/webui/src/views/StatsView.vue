<script setup lang="ts">
import type { DashboardConfig } from '../types/api'

defineProps<{
  config: DashboardConfig | null
}>()
</script>

<template>
  <section class="card">
    <h2 class="section-title">Statistics</h2>
    <p class="section-subtitle">Organization-wide analytics and leaderboards.</p>
  </section>
</template>
