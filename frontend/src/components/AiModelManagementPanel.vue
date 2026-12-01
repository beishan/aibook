<template>
  <section class="card glass model-management">
    <header>
      <h2>AI 模型</h2>
      <el-button :loading="loading" @click="refreshPage">刷新</el-button>
    </header>
    <p v-if="error" class="feedback-error" role="alert">{{ error }}</p>
    <p v-if="overview && !overview.configured">请先配置 Ollama 服务地址。</p>
    <p v-else-if="overview && !overview.reachable">当前无法连接 Ollama。</p>
    <div v-if="proxySettings" class="proxy-controls">
      <label for="model-download-proxy">下载代理</label>
      <select id="model-download-proxy" v-model="proxyDraft" :disabled="proxySaving || !!testingProxy">
        <option :value="null">使用 Ollama 的下载配置</option>
        <option v-if="savedProxyUnavailable" :value="proxySettings.proxyId" disabled>
          已配置的代理不可用
        </option>
        <option v-for="option in proxySettings.options" :key="option.id" :value="option.id">
          {{ option.name }}
        </option>
      </select>
      <el-button :loading="proxySaving" :disabled="!!testingProxy || proxyDraft === proxySettings.proxyId" @click="saveProxy">
        保存
      </el-button>
    </div>
    <p v-else>无法读取下载代理设置。</p>
    <p v-if="overview?.defaultMetadataModel">
      当前整理模型：<code>{{ overview.defaultMetadataModel }}</code>
    </p>
    <p v-if="success" class="feedback-success" role="status">{{ success }}</p>
    <ul v-if="overview" class="models">
      <li v-for="model in overview.catalog" :key="model.id">
        <div class="model-info">
          <strong>{{ model.name }}</strong>
          <span>{{ model.purpose }} · {{ installed(model.ollamaName) ? '已下载' : '未下载' }}</span>
          <code>{{ model.ollamaName }}</code>
        </div>
        <div class="model-actions">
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
            v-if="proxySettings?.proxyId != null"
            :disabled="proxySaving || !!testingProxy || savedProxyUnavailable || proxyDraft !== proxySettings.proxyId"
            :loading="testingProxy === model.id"
            @click="testProxy(model.id)"
          >
            测试下载源
          </el-button>
          <el-button
            v-if="overview.download?.modelId === model.id && overview.download.state === 'running'"
            :loading="cancelling === model.id"
            :disabled="loading || !!cancelling"
            @click="cancel(model.id)"
          >
            取消下载
          </el-button>
        </div>
        <div v-if="overview.download?.modelId === model.id" class="download-state" role="status">
          {{ overview.download.message }}
          <el-progress v-if="overview.download.state === 'running' && overview.download.total > 0" :percentage="percentage(overview.download)" />
        </div>
      </li>
    </ul>
    <section v-if="semanticIndex" class="semantic-index" aria-label="语义索引">
      <h3>书库语义索引</h3>
      <p v-if="!semanticIndex.enabled">向量回填未启用。</p>
      <p v-else-if="!semanticIndex.schemaReady">等待准备语义索引数据库结构。</p>
      <p v-else-if="!semanticIndex.embedConfigured">等待配置向量模型服务。</p>
      <p v-else>
        已索引 {{ semanticIndex.indexed ?? 0 }} / {{ semanticIndex.total ?? 0 }} 本
        <span v-if="semanticIndex.running"> · 正在生成向量</span>
      </p>
      <p v-if="semanticIndex.lastError" role="status">{{ semanticIndex.lastError }}</p>
    </section>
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
import { computed, onMounted, onUnmounted, ref } from 'vue'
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

interface ProxySettings {
  proxyId: number | null
  options: { id: number; name: string }[]
}

const proxySettings = ref<ProxySettings>()
const proxyDraft = ref<number | null>(null)
const proxySaving = ref(false)
const testingProxy = ref('')
const savedProxyUnavailable = computed(() => {
  const settings = proxySettings.value
  return !!settings && settings.proxyId !== null && !settings.options.some(option => option.id === settings.proxyId)
})

interface SemanticIndex {
  enabled: boolean
  schemaReady: boolean
  embedConfigured: boolean
  running: boolean
  total: number | null
  indexed: number | null
  lastError: string | null
}

const overview = ref<Overview>()
const semanticIndex = ref<SemanticIndex>()
let indexLoading = false
const loading = ref(false)
const error = ref('')
const success = ref('')
const activating = ref('')
const starting = ref('')
const cancelling = ref('')
const abort = new AbortController()
const options = { signal: abort.signal, headers: { 'X-Suppress-Error-Toast': 'true' } }
let refreshTimer: ReturnType<typeof setInterval> | undefined

async function refreshSemanticIndex() {
  if (indexLoading || abort.signal.aborted) return
  indexLoading = true
  try {
    const { data } = await api.get<SemanticIndex>('/api/ai-models/semantic-index', options)
    semanticIndex.value = data
  } catch {
    semanticIndex.value = undefined
  } finally {
    indexLoading = false
  }
}

function refreshPage() {
  void refresh()
  void refreshSemanticIndex()
}

async function loadProxy() {
  try {
    const { data } = await api.get<ProxySettings>('/api/ai-models/download-proxy', options)
    proxySettings.value = data
    proxyDraft.value = data.proxyId
  } catch {
    proxySettings.value = undefined
  }
}

async function saveProxy() {
  proxySaving.value = true
  error.value = ''
  success.value = ''
  try {
    const { data } = await api.put<ProxySettings>('/api/ai-models/download-proxy', { proxyId: proxyDraft.value }, options)
    proxySettings.value = data
    proxyDraft.value = data.proxyId
    success.value = '已保存模型下载代理。'
  } catch (cause) {
    if (!abort.signal.aborted) {
      error.value = (isAxiosError(cause) && cause.response?.data?.message) || '无法保存下载代理。'
    }
  } finally {
    proxySaving.value = false
  }
}

async function testProxy(id: string) {
  testingProxy.value = id
  error.value = ''
  success.value = ''
  try {
    await api.post(`/api/ai-models/${id}/download-proxy/test`, null, { ...options, timeout: 40000 })
    success.value = '所选代理可以访问该模型的下载源。'
  } catch (cause) {
    if (!abort.signal.aborted) {
      error.value = (isAxiosError(cause) && cause.response?.data?.message) || '下载代理测试失败。'
    }
  } finally {
    testingProxy.value = ''
  }
}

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
  refreshPage()
  void loadProxy()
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
  grid-template-columns: minmax(0, 1fr);
  gap: var(--spacing-md);
  padding: var(--spacing-lg);
  color: var(--text-primary);
  overflow-wrap: anywhere;
}

.model-management header,
.proxy-controls,
.models li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--spacing-sm);
  flex-wrap: wrap;
}

.proxy-controls {
  justify-content: flex-start;
}

.proxy-controls select {
  min-width: 0;
  max-width: 100%;
  min-height: 32px;
  padding: var(--spacing-xs) var(--spacing-sm);
  border: 1px solid var(--el-border-color);
  border-radius: var(--el-border-radius-base);
  background: var(--el-fill-color-blank);
  color: var(--el-text-color-regular);
  font: inherit;
}

.proxy-controls select:focus-visible {
  outline: 2px solid var(--el-color-primary);
  outline-offset: 2px;
}

.proxy-controls select:disabled {
  color: var(--el-text-color-disabled);
  background: var(--el-disabled-bg-color);
}

.model-management h2,
.model-management h3,
.model-management p {
  margin: 0;
}

.model-management h2 {
  font-size: var(--font-size-xl);
}

.model-management h3 {
  font-size: var(--font-size-base);
}

.model-management p,
.model-info span,
.model-info code,
.download-history time {
  color: var(--text-secondary);
}

.model-management .feedback-error {
  color: var(--el-color-danger);
}

.model-management .feedback-success {
  color: var(--el-color-success);
}

.models {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--spacing-sm);
  padding: 0;
  margin: 0;
  list-style: none;
}

.models li {
  border: 1px solid var(--border-color-light);
  padding: var(--spacing-md);
  border-radius: var(--radius-md);
  background: var(--surface-hover);
}

.model-info {
  display: grid;
  flex: 1 1 16rem;
  min-width: 0;
  gap: var(--spacing-xs);
}

.model-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-xs);
  min-width: 0;
}

.model-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.download-state {
  flex-basis: 100%;
  min-width: 0;
}

.semantic-index,
.download-history {
  display: grid;
  gap: var(--spacing-sm);
  padding-top: var(--spacing-md);
  border-top: 1px solid var(--border-color-light);
}

@media (max-width: 600px) {
  .model-management {
    padding: var(--spacing-md);
  }
}
</style>
