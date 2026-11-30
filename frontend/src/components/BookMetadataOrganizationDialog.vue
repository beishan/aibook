<template>
  <el-dialog
    :model-value="true"
    title="整理书籍元信息"
    width="min(680px, 94vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!applying && !applyingCount"
    :show-close="!applying && !applyingCount"
    @close="emit('close')"
  >
    <p v-if="aiConfigured">根据当前书目生成建议，也可从已有分类和标签中给出推荐。勾选需要采纳的字段，再确认应用。</p>
    <BookOrganizationModelPicker
      v-if="aiConfigured"
      v-model="modelId"
      :disabled="loading || applying || applyingCount"
      @availability="modelAvailable = $event"
    />
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-else-if="generated && !suggestions.length" role="status">没有可供采纳的修改建议。</p>
    <section v-for="suggestion in suggestions" :key="suggestion.field" class="suggestion">
      <label>
        <input v-model="selected" type="checkbox" :value="suggestion.field" :disabled="applying">
        <strong>{{ fieldNames[suggestion.field] }}</strong>
      </label>
      <dl>
        <dt>原值</dt>
        <dd>{{ (suggestion.originalLabel ?? suggestion.original) || '未填写' }}</dd>
        <dt>建议</dt>
        <dd>{{ suggestion.proposedLabel ?? suggestion.proposed }}</dd>
        <dt>依据</dt>
        <dd>{{ suggestion.evidence }}</dd>
      </dl>
    </section>
    <section v-if="directoryVersionId !== null" class="suggestion">
      <h3>章节数和目录</h3>
      <p v-if="directoryVersionName">当前版本：{{ directoryVersionName }}</p>
      <el-button :loading="directoryLoading" :disabled="applyingCount" @click="loadDirectory">解析目录预览</el-button>
      <p v-if="directoryError" role="alert">{{ directoryError }}</p>
      <template v-if="directory">
        <dl>
          <dt>已保存的章节数</dt>
          <dd>{{ directory.storedChapterCount ?? '未记录' }}</dd>
          <template v-if="directory.storedDirectoryCount !== null">
            <dt>已保存的目录条目</dt>
            <dd>{{ directory.storedDirectoryCount }}</dd>
          </template>
          <dt>本次目录条目</dt>
          <dd>{{ directory.directoryCount }}</dd>
          <template v-if="directory.readableChapterCount !== null">
            <dt>识别到的本地章节</dt>
            <dd>{{ directory.readableChapterCount }}</dd>
          </template>
          <template v-if="directory.spineItemCount !== null">
            <dt>EPUB 阅读顺序条目</dt>
            <dd>{{ directory.spineItemCount }}</dd>
          </template>
          <template v-if="directory.sourceChapterCount !== null">
            <dt>采集来源目录总章数</dt>
            <dd>{{ directory.sourceChapterCount }}</dd>
          </template>
        </dl>
        <p v-if="directory.differsFromSaved === true">本次解析与已保存目录不同。</p>
        <p v-else-if="directory.differsFromSaved === false">本次解析与已保存目录一致。</p>
        <p v-if="directory.spineItemCount !== null">阅读顺序条目和目录条目分别计数。</p>
        <p v-if="!directory.entries.length">该版本没有可显示的目录条目。</p>
        <ol v-else class="directory-list">
          <li
            v-for="item in directory.entries"
            :key="item.index"
            :style="{ paddingInlineStart: `${Math.min(6, item.depth ?? 0) * 1.25}em` }"
          >
            {{ item.title }}
          </li>
        </ol>
        <p v-if="directory.directoryCount > directory.entries.length">
          显示前 {{ directory.entries.length }} 项，共 {{ directory.directoryCount }} 项。
        </p>
        <p v-if="directory.countRevision">已保存目录与本次解析一致，可更新章节数。</p>
        <p v-else>当前结果仅供预览。</p>
        <el-button
          v-if="directory.countRevision"
          type="primary"
          :loading="applyingCount"
          :disabled="applying || directoryLoading"
          @click="applyChapterCount"
        >
          应用章节数
        </el-button>
      </template>
    </section>
    <template #footer>
      <el-button :disabled="applying || applyingCount" @click="emit('close')">关闭</el-button>
      <el-button v-if="aiConfigured" :loading="loading" :disabled="applying || applyingCount || !modelAvailable" @click="generate">
        {{ generated ? '重新生成' : '生成建议' }}
      </el-button>
      <el-button
        v-if="aiConfigured"
        type="primary"
        :loading="applying"
        :disabled="loading || applyingCount || !selected.length"
        @click="apply"
      >
        应用所选建议
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { isAxiosError } from 'axios'
import { onUnmounted, ref, watch } from 'vue'
import BookOrganizationModelPicker from '@/components/BookOrganizationModelPicker.vue'
import api from '@/utils/api'
import type { Book } from '@/stores/book'
import { message } from '@/utils/message'

const props = defineProps<{
  bookId: number
  aiConfigured: boolean
  directoryVersionId: number | null
  directoryVersionName?: string
}>()
const emit = defineEmits<{ close: []; applied: [book: Book]; directoryApplied: [] }>()

const fieldNames = { title: '书名', author: '作者', description: '简介', category: '分类', tags: '标签' }
type Field = keyof typeof fieldNames
interface Suggestion {
  field: Field
  original: string | null
  proposed: string
  evidence: string
  originalLabel?: string | null
  proposedLabel?: string | null
}

interface DirectoryPreview {
  storedChapterCount: number | null
  storedDirectoryCount: number | null
  directoryCount: number
  readableChapterCount: number | null
  spineItemCount: number | null
  sourceChapterCount: number | null
  differsFromSaved: boolean | null
  countRevision: string | null
  entries: { index: number; title: string; depth: number | null }[]
}

const directory = ref<DirectoryPreview>()
const directoryLoading = ref(false)
const directoryError = ref('')
const applyingCount = ref(false)

const suggestions = ref<Suggestion[]>([])
const modelId = ref('')
const modelAvailable = ref(false)
const selected = ref<Field[]>([])
const generated = ref(false)
const loading = ref(false)
const applying = ref(false)
const error = ref('')
const abort = new AbortController()
const endpoint = `/api/books/${props.bookId}/metadata-organization`
const options = { headers: { 'X-Suppress-Error-Toast': 'true' }, signal: abort.signal }

onUnmounted(() => abort.abort())

watch(modelId, () => {
  generated.value = false
  suggestions.value = []
  selected.value = []
})

function showError(cause: unknown, fallback: string) {
  if (!abort.signal.aborted) {
    error.value = (isAxiosError(cause) && cause.response?.data?.message) || fallback
  }
}

async function loadDirectory() {
  if (props.directoryVersionId === null) return
  directoryLoading.value = true
  directoryError.value = ''
  directory.value = undefined
  try {
    const { data } = await api.get<DirectoryPreview>(`${endpoint}/chapter-preview`, {
      ...options,
      params: { versionId: props.directoryVersionId },
    })
    directory.value = data
  } catch (cause) {
    if (!abort.signal.aborted) {
      directoryError.value = (isAxiosError(cause) && cause.response?.data?.message) || '目录解析失败，请稍后重试。'
    }
  } finally {
    directoryLoading.value = false
  }
}

async function applyChapterCount() {
  const revision = directory.value?.countRevision
  if (props.directoryVersionId === null || !revision || applyingCount.value) return
  applyingCount.value = true
  directoryError.value = ''
  try {
    const { data } = await api.post<{ versionId: number; chapterCount: number }>(`${endpoint}/chapter-count`, {
      versionId: props.directoryVersionId,
      revision,
    }, options)
    if (directory.value) {
      directory.value.storedChapterCount = data.chapterCount
      directory.value.countRevision = null
    }
    message.success('已更新章节数')
    emit('directoryApplied')
  } catch (cause) {
    if (!abort.signal.aborted) {
      directoryError.value = (isAxiosError(cause) && cause.response?.data?.message) || '更新章节数失败。'
      if (isAxiosError(cause) && cause.response?.status === 409 && directory.value) {
        directory.value.countRevision = null
      }
    }
  } finally {
    applyingCount.value = false
  }
}

async function generate() {
  loading.value = true
  error.value = ''
  generated.value = false
  selected.value = []
  suggestions.value = []
  try {
    const { data } = await api.post<Suggestion[]>(`${endpoint}/preview`, null, {
      ...options,
      timeout: 55000,
      params: { modelId: modelId.value || undefined },
    })
    suggestions.value = data
    generated.value = true
  } catch (cause) {
    showError(cause, '生成建议失败，请稍后重试。')
  } finally {
    loading.value = false
  }
}

async function apply() {
  applying.value = true
  error.value = ''
  try {
    const edits = suggestions.value
      .filter(({ field }) => selected.value.includes(field))
      .map(({ field, original, proposed }) => ({ field, original, proposed }))
    const { data } = await api.post<Book>(`${endpoint}/apply`, edits, options)
    message.success('已应用所选元信息建议')
    emit('applied', data)
  } catch (cause) {
    showError(cause, '应用失败，请稍后重试。')
    if (isAxiosError(cause) && cause.response?.status === 409) {
      selected.value = []
    }
  } finally {
    applying.value = false
  }
}
</script>

<style scoped>
.suggestion {
  margin-block: 12px;
  padding: 12px;
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
}

.suggestion label {
  display: flex;
  align-items: center;
  gap: 8px;
}

.suggestion dl {
  display: grid;
  grid-template-columns: max-content minmax(0, 1fr);
  gap: 6px 12px;
  margin-bottom: 0;
}

.suggestion dd {
  margin: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.directory-list {
  max-height: 260px;
  overflow: auto;
  padding-inline-start: 1.75em;
  overflow-wrap: anywhere;
}
</style>
