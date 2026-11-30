<template>
  <el-dialog
    :model-value="true"
    title="批量整理元信息"
    width="min(780px, 94vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="action !== 'apply-many' && action !== 'undo'"
    :show-close="action !== 'apply-many' && action !== 'undo'"
    @close="emit('close')"
  >
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="!configured && bookIds.length">请先在系统设置中配置元信息整理模型。</p>
    <BookOrganizationModelPicker
      v-if="configured && bookIds.length"
      v-model="modelId"
      :disabled="!!action"
      @availability="modelAvailable = $event"
    />
    <div v-if="configured && bookIds.length" class="batch-row">
      <span>已选择 {{ bookIds.length }} 本，每批最多 30 本。</span>
      <el-button
        type="primary"
        :loading="action === 'create'"
        :disabled="!!action || bookIds.length > 30 || !modelAvailable"
        @click="createBatch"
      >
        生成本批建议
      </el-button>
    </div>
    <div class="batch-row">
      <label for="organization-batch-id">最近整理批次</label>
      <el-select
        id="organization-batch-id"
        :model-value="batch?.job.id"
        placeholder="选择批次"
        :disabled="!!action"
        @change="selectBatch"
      >
        <el-option
          v-for="job in jobs"
          :key="job.id"
          :value="job.id"
          :label="`批次 ${job.id} · ${formatTime(job.createdAt)}`"
        />
      </el-select>
      <el-button :loading="refreshing" :disabled="!!action" @click="reload">刷新</el-button>
    </div>
    <template v-if="batch">
      <p class="batch-model">批次模型：{{ batch.job.model }}</p>
      <div class="batch-row">
        <span role="status">已处理 {{ processedCount }} / {{ batch.items.length }} 本</span>
        <el-button
          v-if="hasFailures"
          :loading="action === 'retry'"
          :disabled="!!action"
          @click="retryFailed"
        >
          重试失败书目
        </el-button>
      </div>
      <ul class="batch-items" aria-label="本批书目">
        <li v-for="item in batch.items" :key="item.id">
          <button
            class="batch-book"
            type="button"
            :aria-current="activeItemId === item.id ? 'true' : undefined"
            @click="activeItemId = item.id"
          >
            <span>{{ displayBookName(item.title) }}</span>
            <span>{{ statusLabels[item.status] }}</span>
          </button>
        </li>
      </ul>
      <details v-if="readyItems.length" class="batch-review">
        <summary>多本统一采纳</summary>
        <fieldset class="batch-fields">
          <legend>选择要应用的字段</legend>
          <label v-for="(label, field) in fieldLabels" :key="field">
            <input v-model="bulkFields" type="checkbox" :value="field" :disabled="!!action">
            {{ label }}
          </label>
        </fieldset>
        <div class="batch-row">
          <el-button :disabled="!!action" @click="bulkItemIds = readyItems.map(item => item.id)">
            全选待审核书目
          </el-button>
          <el-button :disabled="!!action" @click="bulkItemIds = []">清空选择</el-button>
        </div>
        <ul class="bulk-items" aria-label="选择待审核书目">
          <li v-for="item in readyItems" :key="item.id">
            <label>
              <input v-model="bulkItemIds" type="checkbox" :value="item.id" :disabled="!!action">
              {{ displayBookName(item.title) }}
            </label>
            <ul v-if="bulkItemIds.includes(item.id)" class="bulk-values">
              <li v-for="suggestion in item.suggestions.filter(entry => bulkFields.includes(entry.field))"
                  :key="suggestion.field">
                {{ fieldLabels[suggestion.field] }}：
                {{ (suggestion.originalLabel ?? suggestion.original) || '未填写' }}
                → {{ suggestion.proposedLabel ?? suggestion.proposed }}
              </li>
            </ul>
          </li>
        </ul>
        <div class="batch-row">
          <span>将应用 {{ bulkSelections.length }} 本书、{{ bulkFieldCount }} 项建议。</span>
          <el-button
            type="primary"
            :disabled="!!action || !bulkSelections.length"
            :loading="action === 'apply-many'"
            @click="applyMany"
          >
            确认应用所选建议
          </el-button>
        </div>
      </details>
      <section v-if="bulkResults.length" class="batch-review" aria-label="多本应用结果">
        <strong>应用结果</strong>
        <ul class="bulk-results" role="status">
          <li v-for="result in bulkResults" :key="result.itemId">
            {{ displayBookName(batch.items.find(item => item.id === result.itemId)?.title ?? `书目 ${result.itemId}`) }}
            · {{ outcomeLabels[result.status] }}
            <span v-if="result.message"> · {{ result.message }}</span>
          </li>
        </ul>
      </section>
      <div v-if="undoableItems.length" class="batch-row">
        <el-button :disabled="!!action" :loading="action === 'undo'" @click="undo(undoableItems)">
          撤销本批已应用字段
        </el-button>
      </div>
      <section v-if="undoResults.length" class="batch-review" aria-label="撤销结果">
        <strong>撤销结果</strong>
        <ul class="bulk-results" role="status">
          <li v-for="result in undoResults" :key="result.itemId">
            {{ displayBookName(batch.items.find(item => item.id === result.itemId)?.title ?? `书目 ${result.itemId}`) }}
            <span v-if="result.restored.length"> · 已恢复 {{ describeFields(result.restored) }}</span>
            <span v-if="result.conflicts.length"> · 跳过 {{ describeFields(result.conflicts) }}</span>
            <span v-if="result.error"> · {{ result.error }}</span>
            <span v-if="!result.restored.length && !result.conflicts.length && !result.error"> · 无可恢复字段</span>
          </li>
        </ul>
      </section>
      <section v-if="activeItem" class="batch-review">
        <strong>{{ displayBookName(activeItem.title) }}</strong>
        <p v-if="activeItem.failure">{{ activeItem.failure }}</p>
        <div v-if="activeItem.status === 'READY'" class="batch-suggestions">
          <div v-for="suggestion in activeItem.suggestions" :key="suggestion.field">
            <label>
              <input
                v-model="selectedFields"
                type="checkbox"
                :value="suggestion.field"
                :disabled="!!action"
              >
              {{ fieldLabels[suggestion.field] ?? suggestion.field }}
            </label>
            <dl>
              <dt>原值</dt>
              <dd>{{ (suggestion.originalLabel ?? suggestion.original) || '未填写' }}</dd>
              <dt>建议</dt>
              <dd>{{ suggestion.proposedLabel ?? suggestion.proposed }}</dd>
              <dt>依据</dt>
              <dd>{{ suggestion.evidence }}</dd>
            </dl>
          </div>
          <div class="batch-row">
            <el-button :loading="action === 'regenerate'" :disabled="!!action" @click="regenerate">
              重新生成本书
            </el-button>
            <el-button
              type="primary"
              :loading="action === 'apply'"
              :disabled="!!action || !selectedFields.length"
              @click="apply"
            >
              应用本书所选建议
            </el-button>
          </div>
        </div>
        <template v-if="activeItem.audit.length">
          <h3>变更记录</h3>
          <ul class="bulk-results">
            <li v-for="entry in activeItem.audit" :key="entry.change.field">
              {{ fieldLabels[entry.change.field] }}：
              {{ entry.change.before.label || '未填写' }} → {{ entry.change.after.label || '未填写' }}
              <span v-if="entry.undoneAt"> · 已撤销</span>
            </li>
          </ul>
          <el-button
            v-if="activeItem.audit.some(entry => !entry.undoneAt)"
            :disabled="!!action"
            @click="undo([activeItem])"
          >
            撤销本书已应用字段
          </el-button>
        </template>
      </section>
      <p>关闭窗口后任务会继续。只应用已确认的字段，目录通过单本书籍详情预览。</p>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { isAxiosError } from 'axios'
import { ElMessageBox } from 'element-plus'
import BookOrganizationModelPicker from '@/components/BookOrganizationModelPicker.vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useBookNameDisplay } from '@/composables/useBookNameDisplay'
import api from '@/utils/api'
import { message } from '@/utils/message'

const props = defineProps<{ bookIds: number[]; configured: boolean }>()
const emit = defineEmits<{ close: []; applied: [] }>()
const { displayBookName } = useBookNameDisplay()

const statusLabels = {
  PENDING: '等待',
  RUNNING: '生成中',
  READY: '待审核',
  EMPTY: '无建议',
  FAILED: '失败',
  APPLIED: '已应用',
}
const outcomeLabels = {
  APPLIED: '已应用', ALREADY_APPLIED: '此前已应用', CONFLICT: '内容冲突', FAILED: '应用失败',
}
const fieldLabels: Record<string, string> = {
  title: '书名', author: '作者', description: '简介', category: '分类', tags: '标签',
}

interface JobSummary {
  id: number
  model: string
  createdAt: string
}

interface Suggestion {
  field: string
  original: string | null
  proposed: string
  evidence: string
  originalLabel?: string | null
  proposedLabel?: string | null
}

interface AuditEntry {
  change: {
    field: string
    before: { label: string | null }
    after: { label: string | null }
  }
  undoneAt: string | null
}

interface UndoOutcome {
  itemId: number
  restored: string[]
  conflicts: string[]
  error: string | null
}

interface Item {
  id: number
  bookId: number
  title: string
  status: keyof typeof statusLabels
  failure: string | null
  suggestionRevision: string | null
  suggestions: Suggestion[]
  audit: AuditEntry[]
}

interface ApplyOutcome {
  itemId: number
  status: keyof typeof outcomeLabels
  message: string | null
}

interface Batch {
  job: JobSummary
  items: Item[]
}

const root = '/api/books/metadata-organization/batches'
const abort = new AbortController()
const options = { signal: abort.signal, headers: { 'X-Suppress-Error-Toast': 'true' } }
const jobs = ref<JobSummary[]>([])
const modelId = ref('')
const modelAvailable = ref(false)
const batch = ref<Batch>()
const activeItemId = ref<number>()
const selectedFields = ref<string[]>([])
const bulkFields = ref<string[]>([])
const bulkItemIds = ref<number[]>([])
const bulkResults = ref<ApplyOutcome[]>([])
const undoResults = ref<UndoOutcome[]>([])
const action = ref('')
const refreshing = ref(false)
const error = ref('')
let poll: ReturnType<typeof setInterval> | undefined
let viewRevision = 0
let batchRefreshing = false

const activeItem = computed(() => batch.value?.items.find(item => item.id === activeItemId.value))
const hasFailures = computed(() => batch.value?.items.some(item => item.status === 'FAILED'))
const processedCount = computed(() => batch.value?.items.filter(item =>
  item.status !== 'PENDING' && item.status !== 'RUNNING').length ?? 0)

const undoableItems = computed(() => batch.value?.items
  .filter(item => item.audit.some(entry => !entry.undoneAt)) ?? [])
const readyItems = computed(() => batch.value?.items.filter(item => item.status === 'READY') ?? [])
const bulkSelections = computed(() => readyItems.value
  .filter(item => item.suggestionRevision && bulkItemIds.value.includes(item.id))
  .map(item => ({
    itemId: item.id,
    suggestionRevision: item.suggestionRevision,
    fields: item.suggestions.filter(suggestion => bulkFields.value.includes(suggestion.field))
      .map(suggestion => suggestion.field),
  }))
  .filter(selection => selection.fields.length > 0))
const bulkFieldCount = computed(() => bulkSelections.value.reduce((total, entry) => total + entry.fields.length, 0))

watch(activeItemId, () => { selectedFields.value = [] })
watch(() => batch.value?.job.id, () => {
  bulkFields.value = []
  bulkItemIds.value = []
  bulkResults.value = []
  undoResults.value = []
})

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

function report(cause: unknown, fallback: string) {
  if (!abort.signal.aborted) {
    error.value = (isAxiosError(cause) && cause.response?.data?.message) || fallback
  }
}

function showBatch(value: Batch) {
  batch.value = value
  if (!value.items.some(item => item.id === activeItemId.value)) {
    activeItemId.value = value.items.find(item => item.status === 'READY')?.id ?? value.items[0]?.id
  }
}

async function selectBatch(id: number) {
  if (action.value) return
  viewRevision += 1
  action.value = 'select'
  error.value = ''
  try {
    const { data } = await api.get<Batch>(`${root}/${id}`, options)
    showBatch(data)
  } catch (cause) {
    report(cause, '无法读取整理批次。')
  } finally {
    action.value = ''
  }
}

async function reload() {
  if (refreshing.value || action.value) return
  refreshing.value = true
  try {
    const response = await api.get<JobSummary[]>(root, options)
    jobs.value = response.data
    if (!batch.value && jobs.value.length) {
      await selectBatch(jobs.value[0].id)
    } else {
      await refreshBatch()
    }
  } catch (cause) {
    report(cause, '无法读取整理任务。')
  } finally {
    refreshing.value = false
  }
}

async function refreshBatch() {
  const id = batch.value?.job.id
  if (!id || action.value || batchRefreshing) return
  const revision = viewRevision
  batchRefreshing = true
  try {
    const { data } = await api.get<Batch>(`${root}/${id}`, options)
    if (revision === viewRevision && batch.value?.job.id === id) showBatch(data)
  } finally {
    batchRefreshing = false
  }
}

async function createBatch() {
  viewRevision += 1
  action.value = 'create'
  error.value = ''
  try {
    const { data } = await api.post<Batch>(root, {
      bookIds: props.bookIds,
      modelId: modelId.value || undefined,
    }, options)
    jobs.value = [data.job, ...jobs.value].slice(0, 20)
    showBatch(data)
  } catch (cause) {
    report(cause, '无法创建整理批次。')
  } finally {
    action.value = ''
  }
}

async function retryFailed() {
  if (!batch.value) return
  viewRevision += 1
  action.value = 'retry'
  error.value = ''
  try {
    const { data } = await api.post<Batch>(`${root}/${batch.value.job.id}/retry`, null, options)
    showBatch(data)
  } catch (cause) {
    report(cause, '重试失败。')
  } finally {
    action.value = ''
  }
}

async function updateItem(operation: 'apply' | 'regenerate', fields?: string[]) {
  const id = batch.value?.job.id
  const item = activeItem.value
  if (!id || !item || action.value) return
  viewRevision += 1
  action.value = operation
  error.value = ''
  try {
    const { data } = await api.post<Item>(`${root}/${id}/items/${item.id}/${operation}`,
      fields ? { fields, suggestionRevision: item.suggestionRevision } : null, options)
    if (batch.value?.job.id === id) {
      batch.value.items = batch.value.items.map(entry => entry.id === data.id ? data : entry)
    }
    selectedFields.value = []
    if (operation === 'apply') {
      message.success('已应用本书所选建议')
      emit('applied')
    }
  } catch (cause) {
    report(cause, '操作失败，请稍后重试。')
  } finally {
    action.value = ''
  }
}

async function applyMany() {
  const id = batch.value?.job.id
  const selections = bulkSelections.value
  if (!id || !selections.length || action.value) return
  viewRevision += 1
  action.value = 'apply-many'
  error.value = ''
  try {
    const fieldCount = selections.reduce((total, entry) => total + entry.fields.length, 0)
    try {
      await ElMessageBox.confirm(
        `将应用 ${selections.length} 本书的 ${fieldCount} 项建议。请确认已检查预览。`,
        '确认多本应用',
        { confirmButtonText: '应用', cancelButtonText: '返回' },
      )
    } catch {
      return
    }
    const { data } = await api.post<ApplyOutcome[]>(`${root}/${id}/apply`, { selections }, options)
    bulkResults.value = data
    bulkItemIds.value = data.filter(entry => entry.status === 'CONFLICT' || entry.status === 'FAILED')
      .map(entry => entry.itemId)
    if (data.some(entry => entry.status === 'APPLIED')) emit('applied')
    const refreshed = await api.get<Batch>(`${root}/${id}`, options)
    showBatch(refreshed.data)
  } catch (cause) {
    report(cause, '无法获取应用结果，请刷新批次确认后再试。')
  } finally {
    action.value = ''
  }
}

function describeFields(fields: string[]) {
  return fields.map(field => fieldLabels[field] ?? field).join('、')
}

async function undo(entries: Item[]) {
  const id = batch.value?.job.id
  const itemIds = entries.map(entry => entry.id)
  if (!id || !itemIds.length || action.value) return
  viewRevision += 1
  action.value = 'undo'
  error.value = ''
  try {
    try {
      await ElMessageBox.confirm(
        `将检查 ${itemIds.length} 本书的已应用字段，恢复仍与整理结果一致的字段。`,
        '确认撤销整理',
        { confirmButtonText: '撤销', cancelButtonText: '返回' },
      )
    } catch {
      return
    }
    const results = itemIds.length === 1
      ? [(await api.post<UndoOutcome>(`${root}/${id}/items/${itemIds[0]}/undo`, null, options)).data]
      : (await api.post<UndoOutcome[]>(`${root}/${id}/undo`, { itemIds }, options)).data
    undoResults.value = results
    if (results.some(result => result.restored.length)) emit('applied')
    const refreshed = await api.get<Batch>(`${root}/${id}`, options)
    showBatch(refreshed.data)
  } catch (cause) {
    report(cause, '无法获取撤销结果，请刷新批次确认后再试。')
  } finally {
    action.value = ''
  }
}

function apply() {
  return updateItem('apply', selectedFields.value)
}

function regenerate() {
  return updateItem('regenerate')
}

onMounted(() => {
  void reload()
  poll = setInterval(() => {
    if (!refreshing.value && batch.value && processedCount.value < batch.value.items.length) {
      void refreshBatch().catch(cause => report(cause, '无法刷新整理进度。'))
    }
  }, 3000)
})

onUnmounted(() => {
  abort.abort()
  clearInterval(poll)
})
</script>

<style scoped>
.batch-model {
  overflow-wrap: anywhere;
}

.batch-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-block: 12px;
}

.batch-items {
  list-style: none;
  padding: 0;
  max-height: 220px;
  overflow: auto;
}

.batch-book {
  display: flex;
  width: 100%;
  justify-content: space-between;
  gap: 8px;
  padding: 8px;
  background: transparent;
  color: inherit;
  border: 1px solid var(--el-border-color);
  text-align: start;
  cursor: pointer;
}

.batch-book[aria-current="true"] {
  background: var(--el-color-primary-light-9);
}

.batch-review {
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  padding: 12px;
}

details.batch-review,
.batch-review + .batch-review {
  margin-block: 12px;
}

.batch-fields {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-top: 8px;
}

.bulk-items,
.bulk-results {
  max-height: 240px;
  overflow: auto;
  padding-inline-start: 1.5em;
  overflow-wrap: anywhere;
}

.bulk-values {
  padding-inline-start: 1.5em;
}

.batch-suggestions dl {
  display: grid;
  grid-template-columns: max-content minmax(0, 1fr);
  gap: 4px 12px;
}

.batch-suggestions dd {
  margin: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
