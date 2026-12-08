<script setup lang="ts">
import type { DashboardConfig } from '../types/api'

defineProps<{
  config: DashboardConfig | null
}>()
</script>

<template>
  <section class="card">
    <h2 class="section-title">Organization Projects</h2>
    <p class="section-subtitle">Official organization repositories and metrics.</p>
  </section>
</template>
