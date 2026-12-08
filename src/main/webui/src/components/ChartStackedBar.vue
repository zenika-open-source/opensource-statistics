<script setup lang="ts">
import { computed } from 'vue'
import { Bar } from 'vue-chartjs'
import {
  BarElement,
  CategoryScale,
  Chart as ChartJS,
  Legend,
  LinearScale,
  Title,
  Tooltip,
  type ChartData,
  type ChartOptions,
} from 'chart.js'
import { useTheme } from '../composables/useTheme'

ChartJS.register(CategoryScale, LinearScale, BarElement, Title, Tooltip, Legend)

const props = withDefaults(
  defineProps<{
    labels: string[]
    githubData: number[]
    gitlabData: number[]
    height?: number
    emptyMessage?: string
  }>(),
  {
    height: 320,
    emptyMessage: 'No contribution data available.',
  },
)

const { isDark } = useTheme()

const hasData = computed(
  () =>
    props.labels.length > 0 &&
    (props.githubData.some((v) => v > 0) || props.gitlabData.some((v) => v > 0)),
)

const chartData = computed<ChartData<'bar'>>(() => ({
  labels: props.labels,
  datasets: [
    {
      label: 'GitHub',
      data: props.githubData,
      backgroundColor: '#e5194d',
      hoverBackgroundColor: '#c91442',
      borderRadius: 4,
      borderSkipped: false,
    },
    {
      label: 'GitLab',
      data: props.gitlabData,
      backgroundColor: '#6366f1',
      hoverBackgroundColor: '#4f46e5',
      borderRadius: 4,
      borderSkipped: false,
    },
  ],
}))

const chartOptions = computed<ChartOptions<'bar'>>(() => {
  const textColor = isDark.value ? '#d4d4d8' : '#374151'
  const mutedColor = isDark.value ? '#a1a1aa' : '#6b7280'
  const gridColor = isDark.value ? 'rgba(255, 255, 255, 0.08)' : 'rgba(17, 24, 39, 0.07)'
  const tooltipBg = isDark.value ? '#27272c' : '#111827'

  return {
    responsive: true,
    maintainAspectRatio: false,
    interaction: {
      mode: 'index',
      intersect: false,
    },
    plugins: {
      legend: {
        position: 'top',
        align: 'end',
        labels: {
          color: textColor,
          usePointStyle: true,
          pointStyle: 'circle',
          padding: 16,
          font: {
            size: 12,
            weight: 600,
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
          footer(items) {
            const total = items.reduce((sum, item) => sum + (item.parsed.y ?? 0), 0)
            return `Total: ${total.toLocaleString()}`
          },
        },
      },
    },
    scales: {
      x: {
        stacked: true,
        grid: {
          display: false,
        },
        ticks: {
          color: mutedColor,
          font: {
            size: 12,
          },
        },
        border: {
          color: gridColor,
        },
      },
      y: {
        stacked: true,
        beginAtZero: true,
        grid: {
          color: gridColor,
        },
        ticks: {
          color: mutedColor,
          precision: 0,
          font: {
            size: 12,
          },
        },
        border: {
          display: false,
        },
      },
    },
  }
})
</script>

<template>
  <div v-if="hasData" class="chart-wrapper" :style="{ height: `${height}px` }">
    <Bar :data="chartData" :options="chartOptions" />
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
