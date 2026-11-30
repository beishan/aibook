<template>
  <el-dialog
    :model-value="true"
    title="整理书籍元信息"
    width="min(680px, 94vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!applying"
    :show-close="!applying"
    @close="emit('close')"
  >
    <p>根据当前书目生成建议，也可从已有分类和标签中给出推荐。勾选需要采纳的字段，再确认应用。</p>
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
    <template #footer>
      <el-button :disabled="applying" @click="emit('close')">关闭</el-button>
      <el-button :loading="loading" :disabled="applying" @click="generate">
        {{ generated ? '重新生成' : '生成建议' }}
      </el-button>
      <el-button
        type="primary"
        :loading="applying"
        :disabled="loading || !selected.length"
        @click="apply"
      >
        应用所选建议
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { isAxiosError } from 'axios'
import { onUnmounted, ref } from 'vue'
import api from '@/utils/api'
import type { Book } from '@/stores/book'
import { message } from '@/utils/message'

const props = defineProps<{ bookId: number }>()
const emit = defineEmits<{ close: []; applied: [book: Book] }>()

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

const suggestions = ref<Suggestion[]>([])
const selected = ref<Field[]>([])
const generated = ref(false)
const loading = ref(false)
const applying = ref(false)
const error = ref('')
const abort = new AbortController()
const endpoint = `/api/books/${props.bookId}/metadata-organization`
const options = { headers: { 'X-Suppress-Error-Toast': 'true' }, signal: abort.signal }

onUnmounted(() => abort.abort())

function showError(cause: unknown, fallback: string) {
  if (!abort.signal.aborted) {
    error.value = (isAxiosError(cause) && cause.response?.data?.message) || fallback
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
      timeout: 50000,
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
</style>
