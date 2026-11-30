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
    <p v-if="overview?.defaultMetadataModel">
      当前整理模型：<code>{{ overview.defaultMetadataModel }}</code>
    </p>
    <p v-if="success" role="status">{{ success }}</p>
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
          :disabled="!overview.reachable || loading || !!starting || overview.download?.state === 'running'"
          @click="start(model.id)"
        >
          {{ isRetry(model.id) ? '重试' : '下载' }}
        </el-button>
        <el-button
          v-else-if="model.supportsMetadata && !isDefault(model.ollamaName)"
          :loading="activating === model.id"
          :disabled="!overview.reachable || loading || !!activating"
          @click="activate(model.id)"
        >
          测试并设为默认
        </el-button>
        <el-tag v-else-if="isDefault(model.ollamaName)">默认整理模型</el-tag>
        <el-button
          v-if="overview.download?.modelId === model.id && overview.download.state === 'running'"
          :loading="cancelling === model.id"
          :disabled="loading || !!cancelling"
          @click="cancel(model.id)"
        >
          取消下载
        </el-button>
        <div v-if="overview.download?.modelId === model.id" class="download-state" role="status">
          {{ overview.download.message }}
          <el-progress v-if="overview.download.state === 'running' && overview.download.total > 0" :percentage="percentage(overview.download)" />
        </div>
      </li>
    </ul>
    <section v-if="overview?.downloadHistory?.length" class="download-history">
      <h3>下载历史</h3>
      <ol class="models">
        <li v-for="(entry, index) in overview.downloadHistory" :key="index">
          <div class="model-info">
            <strong>{{ overview.catalog.find(model => model.id === entry.modelId)?.name ?? entry.modelId }}</strong>
            <span>{{ entry.message }}</span>
          </div>
          <time v-if="entry.finishedAt" :datetime="entry.finishedAt">{{ formatTime(entry.finishedAt) }}</time>
        </li>
      </ol>
    </section>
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
  finishedAt: string | null
}

interface Overview {
  configured: boolean
  reachable: boolean
  catalog: { id: string; name: string; purpose: string; ollamaName: string; supportsMetadata: boolean }[]
  installed: string[]
  download: Download | null
  defaultMetadataModel: string
  downloadHistory: Download[]
}

const overview = ref<Overview>()
const loading = ref(false)
const error = ref('')
const success = ref('')
const activating = ref('')
const starting = ref('')
const cancelling = ref('')
const abort = new AbortController()
const options = { signal: abort.signal, headers: { 'X-Suppress-Error-Toast': 'true' } }
let refreshTimer: ReturnType<typeof setInterval> | undefined

function formatTime(value: string) {
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}

function installed(name: string) {
  return overview.value?.installed.some(model => model.toLowerCase() === name.toLowerCase())
}

function isRetry(id: string) {
  const download = overview.value?.download
  return download?.modelId === id && ['failed', 'interrupted', 'cancelled'].includes(download.state)
}

function isDefault(name: string) {
  return overview.value?.defaultMetadataModel.toLowerCase() === name.toLowerCase()
}

async function activate(id: string) {
  activating.value = id
  error.value = ''
  success.value = ''
  try {
    const { data } = await api.post<{ defaultMetadataModel: string }>(
      `/api/ai-models/${id}/activate`, null, { ...options, timeout: 50000 },
    )
    if (overview.value) overview.value.defaultMetadataModel = data.defaultMetadataModel
    success.value = '测试通过，已保存默认整理模型。'
  } catch (cause) {
    if (!abort.signal.aborted) {
      error.value = (isAxiosError(cause) && cause.response?.data?.message) || '模型测试或保存失败。'
    }
  } finally {
    activating.value = ''
  }
}

function percentage(download: Download) {
  return Math.max(0, Math.min(100, Math.floor(download.completed * 100 / download.total)))
}

async function refresh() {
  if (loading.value || starting.value || activating.value || cancelling.value || abort.signal.aborted) return
  loading.value = true
  try {
    const { data } = await api.get<Overview>('/api/ai-models', options)
    if (cancelling.value) return
    overview.value = data
    error.value = ''
  } catch {
    if (!abort.signal.aborted) error.value = '无法读取 AI 模型状态。'
  } finally {
    loading.value = false
  }
}

async function cancel(id: string) {
  cancelling.value = id
  error.value = ''
  try {
    const { data } = await api.post<Download>(`/api/ai-models/${id}/download/cancel`, null, options)
    if (overview.value) {
      overview.value.download = data
      overview.value.downloadHistory = [data, ...overview.value.downloadHistory].slice(0, 20)
    }
  } catch (cause) {
    if (!abort.signal.aborted) {
      error.value = (isAxiosError(cause) && cause.response?.data?.message) || '无法取消下载。'
    }
  } finally {
    cancelling.value = ''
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
