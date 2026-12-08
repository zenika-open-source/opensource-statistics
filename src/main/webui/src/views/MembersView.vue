<script setup lang="ts">
import type { DashboardConfig } from '../types/api'

defineProps<{
  config: DashboardConfig | null
}>()
</script>

<template>
  <section class="card">
    <h2 class="section-title">Members</h2>
    <p class="section-subtitle">Organization members directory and account mapping.</p>
  </section>
</template>
