<script setup lang="ts">
import { computed } from 'vue'
import { Doughnut } from 'vue-chartjs'
import {
  ArcElement,
  Chart as ChartJS,
  Legend,
  Tooltip,
  type ChartData,
  type ChartOptions,
} from 'chart.js'
import { useTheme } from '../composables/useTheme'

ChartJS.register(ArcElement, Tooltip, Legend)

const PALETTE = [
  '#e5194d',
  '#6366f1',
  '#0ea5e9',
  '#10b981',
  '#f59e0b',
  '#8b5cf6',
  '#ec4899',
  '#14b8a6',
  '#f97316',
  '#64748b',
]

const props = withDefaults(
  defineProps<{
    labels: string[]
    data: number[]
    height?: number
    emptyMessage?: string
  }>(),
  {
    height: 320,
    emptyMessage: 'No data available.',
  },
)

const { isDark } = useTheme()

const hasData = computed(() => props.labels.length > 0 && props.data.some((v) => v > 0))

const chartData = computed<ChartData<'doughnut'>>(() => ({
  labels: props.labels,
  datasets: [
    {
      data: props.data,
      backgroundColor: props.labels.map((_, idx) => PALETTE[idx % PALETTE.length]),
      borderColor: isDark.value ? '#1e1e22' : '#ffffff',
      borderWidth: 2,
      hoverOffset: 6,
    },
  ],
}))

const chartOptions = computed<ChartOptions<'doughnut'>>(() => {
  const textColor = isDark.value ? '#d4d4d8' : '#374151'
  const tooltipBg = isDark.value ? '#27272c' : '#111827'

  return {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '58%',
    plugins: {
      legend: {
        position: 'right',
        labels: {
          color: textColor,
          usePointStyle: true,
          pointStyle: 'circle',
          padding: 14,
          font: {
            size: 12,
            weight: 500,
          },
        },
      },
      tooltip: {
        backgroundColor: tooltipBg,
        titleColor: '#ffffff',
        bodyColor: '#f4f4f5',
        padding: 10,
        cornerRadius: 8,
        callbacks: {
          label(ctx) {
            const value = Number(ctx.parsed ?? 0)
            const total = ctx.dataset.data.reduce((sum, v) => sum + Number(v ?? 0), 0)
            const pct = total > 0 ? ((value / total) * 100).toFixed(1) : '0.0'
            return ` ${ctx.label}: ${value} (${pct}%)`
          },
        },
      },
    },
  }
})
</script>

<template>
  <div v-if="hasData" class="chart-wrapper" :style="{ height: `${height}px` }">
    <Doughnut :data="chartData" :options="chartOptions" />
  </div>
  <div v-else class="chart-empty" :style="{ minHeight: `${Math.min(height, 220)}px` }">
    <span>{{ emptyMessage }}</span>
  </div>
</template>

<style scoped>
.chart-wrapper {
  position: relative;
  width: 100%;
}

.chart-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-muted);
  font-size: 13px;
  border: 1px dashed var(--border-color);
  border-radius: var(--radius-sm);
  background-color: var(--bg-subtle);
}
</style>
