<template>
  <section class="card glass model-management">
    <header>
      <h2>AI 模型</h2>
      <el-button :loading="loading" @click="refresh">刷新</el-button>
    </header>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="overview && !overview.configured">请先配置 Ollama 服务地址。</p>
    <p v-else-if="overview && !overview.reachable">当前无法连接 Ollama。</p>
    <p>下载由 Ollama 发起。需要下载代理时，在 Ollama 服务上配置 HTTPS_PROXY 并重启服务。</p>
    <ul v-if="overview" class="models">
      <li v-for="model in overview.catalog" :key="model.id">
        <div class="model-info">
          <strong>{{ model.name }}</strong>
          <span>{{ model.purpose }} · {{ installed(model.ollamaName) ? '已下载' : '未下载' }}</span>
          <code>{{ model.ollamaName }}</code>
        </div>
        <el-button
          v-if="!installed(model.ollamaName)"
          :loading="starting === model.id"
          :disabled="!overview.reachable || !!starting || overview.download?.state === 'running'"
          @click="start(model.id)"
        >
          {{ overview.download?.modelId === model.id && overview.download.state === 'failed' ? '重试' : '下载' }}
        </el-button>
        <div v-if="overview.download?.modelId === model.id" class="download-state" role="status">
          {{ overview.download.message }}
          <el-progress v-if="overview.download.total > 0" :percentage="percentage(overview.download)" />
        </div>
      </li>
    </ul>
  </section>
</template>

<script setup lang="ts">
import { isAxiosError } from 'axios'
import { onMounted, onUnmounted, ref } from 'vue'
import api from '@/utils/api'

interface Download {
  modelId: string
  state: string
  message: string
  completed: number
  total: number
}

interface Overview {
  configured: boolean
  reachable: boolean
  catalog: { id: string; name: string; purpose: string; ollamaName: string }[]
  installed: string[]
  download: Download | null
}

const overview = ref<Overview>()
const loading = ref(false)
const error = ref('')
const starting = ref('')
const abort = new AbortController()
const options = { signal: abort.signal, headers: { 'X-Suppress-Error-Toast': 'true' } }
let refreshTimer: ReturnType<typeof setInterval> | undefined

function installed(name: string) {
  return overview.value?.installed.some(model => model.toLowerCase() === name.toLowerCase())
}

function percentage(download: Download) {
  return Math.max(0, Math.min(100, Math.floor(download.completed * 100 / download.total)))
}

async function refresh() {
  if (loading.value || starting.value || abort.signal.aborted) return
  loading.value = true
  try {
    const { data } = await api.get<Overview>('/api/ai-models', options)
    overview.value = data
    error.value = ''
  } catch {
    if (!abort.signal.aborted) error.value = '无法读取 AI 模型状态。'
  } finally {
    loading.value = false
  }
}

async function start(id: string) {
  starting.value = id
  error.value = ''
  try {
    await api.post(`/api/ai-models/${id}/download`, null, options)
  } catch (cause) {
    if (!abort.signal.aborted) {
      error.value = (isAxiosError(cause) && cause.response?.data?.message) || '无法开始下载。'
    }
    return
  } finally {
    starting.value = ''
  }
  await refresh()
}

onMounted(() => {
  void refresh()
  refreshTimer = setInterval(() => {
    if (overview.value?.download?.state === 'running') void refresh()
  }, 2000)
})

onUnmounted(() => {
  abort.abort()
  clearInterval(refreshTimer)
})
</script>

<style scoped>
.model-management {
  display: grid;
  gap: 12px;
}

.model-management header,
.models li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.model-management h2,
.model-management p {
  margin: 0;
}

.models {
  display: grid;
  gap: 12px;
  padding: 0;
  margin: 0;
  list-style: none;
}

.models li {
  border: 1px solid var(--el-border-color);
  padding: 12px;
  border-radius: 8px;
}

.model-info {
  display: grid;
  min-width: 0;
  gap: 4px;
}

.model-info code {
  overflow-wrap: anywhere;
}

.download-state {
  flex-basis: 100%;
}
</style>
