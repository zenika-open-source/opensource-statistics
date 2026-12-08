<script setup lang="ts">
import type { DashboardConfig } from '../types/api'

defineProps<{
  config: DashboardConfig | null
}>()
</script>

<template>
  <section class="card">
    <h2 class="section-title">Contributions</h2>
    <p class="section-subtitle">Monthly GitHub and GitLab contributions overview.</p>
  </section>
</template>
