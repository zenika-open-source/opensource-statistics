<script setup lang="ts">
import type { DashboardConfig } from '../types/api'

defineProps<{
  config: DashboardConfig | null
}>()
</script>

<template>
  <section class="card">
    <h2 class="section-title">Members Projects</h2>
    <p class="section-subtitle">Personal open source repositories by members.</p>
  </section>
</template>
