<template>
  <button type="button" class="btn" :disabled="disabled" @click="open">
    导入{{ kind }}
  </button>
  <el-dialog
    v-model="visible"
    :title="'导入' + kind"
    width="min(530px, 94vw)"
    append-to-body
    destroy-on-close
    :show-close="!busy"
    :close-on-click-modal="false"
    :close-on-press-escape="!busy"
  >
    <div class="import-form">
      <div class="input-heading">
        <span>粘贴名称或读取 UTF-8 文本</span>
        <input ref="picker" type="file" accept=".txt" hidden @change="chooseFile" />
        <el-button :disabled="busy" @click="picker?.click()">选择 TXT 文件</el-button>
      </div>
      <el-input
        v-model="text"
        type="textarea"
        :rows="5"
        :disabled="busy"
        :aria-label="kind + '文本'"
        :placeholder="'在这里粘贴' + kind + '，默认每行一项。选择文件会替换此处内容。'"
      />
      <el-select v-model="separator" aria-label="分隔符" :disabled="busy">
        <template #prefix>分隔符</template>
        <el-option label="自动识别（混合分隔符）" value="auto" />
        <el-option
          v-for="option in separators"
          :key="option.label"
          :label="option.label"
          :value="option.value"
        />
      </el-select>
      <p v-if="separator === 'auto'">
        可混用中英文逗号、分号、顿号、换行和制表符。名称里含这些符号时，请手动选择分隔符。
      </p>
      <el-input
        v-if="separator === 'custom'"
        v-model="custom"
        :disabled="busy"
        placeholder="输入分隔符，例如 | 或 ##"
        aria-label="自定义分隔符"
      />
      <el-checkbox v-if="kind === '分类'" v-model="paths" :disabled="busy">
        按完整路径导入（文学 / 小说）
      </el-checkbox>
      <p v-if="kind === '标签'">每项最多 30 个字符。已有标签和待加入标签会自动跳过。</p>
      <p v-else-if="paths">最多 3 层，每层最多 50 个字符。用“ / ”分层，自动补齐上级，跳过同级重名项。</p>
      <p v-else>每项最多 50 个字符。新增为一级分类，跳过任意层级已有的名称。</p>
      <div v-if="names.length" class="preview">
        <strong>识别到 {{ names.length }} 项{{ names.length > 10 ? '（预览前 10 项）' : '' }}</strong>
        <div class="names">
          <span v-for="(name, index) in names.slice(0, 10)" :key="index">{{ name }}</span>
        </div>
      </div>
    </div>
    <template #footer>
      <p v-if="feedback" role="status" class="notice">{{ feedback }}</p>
      <el-button :disabled="busy" @click="visible = false">关闭</el-button>
      <el-button type="primary" :disabled="!canImport" :loading="saving" @click="submit">
        {{ saving ? '正在导入' : '确认导入' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import api from '@/utils/api'
import { readTextFile, separators, splitNames } from '../utils/plainText'

const props = defineProps<{
  kind: '标签' | '分类'
  disabled?: boolean
  refresh: () => Promise<unknown>
}>()

const visible = ref(false)
const picker = ref<HTMLInputElement>()
const text = ref('')
const separator = ref('\r\n')
const custom = ref('')
const paths = ref(false)
const reading = ref(false)
const saving = ref(false)
const busy = computed(() => reading.value || saving.value)
const notice = ref('')
const delimiter = computed(() => separator.value === 'custom' ? custom.value : separator.value)
const names = computed(() => splitNames(text.value, separator.value === 'auto' ? null : delimiter.value))
const fileError = ref('')
const conflict = computed(() => paths.value && delimiter.value && ' / '.includes(delimiter.value)
  ? '分隔符与分类路径冲突，请改用回车换行或其他符号。'
  : '')
const feedback = computed(() => fileError.value || conflict.value || notice.value)
const canImport = computed(() =>
  !busy.value && !fileError.value && !conflict.value && names.value.length > 0
)

watch(text, () => {
  fileError.value = ''
}, { flush: 'sync' })

watch([text, separator, custom, paths], () => {
  notice.value = ''
}, { flush: 'sync' })

function open() {
  text.value = ''
  separator.value = '\r\n'
  custom.value = ''
  paths.value = false
  fileError.value = ''
  notice.value = ''
  visible.value = true
}

async function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  input.value = ''
  reading.value = true
  try {
    const content = await readTextFile(file)
    fileError.value = ''
    notice.value = ''
    text.value = content
    if (!names.value.length) notice.value = '没有识别到名称，请检查文件内容和分隔符。'
  } catch (error) {
    fileError.value = (error as Error).message
  } finally {
    reading.value = false
  }
}

async function submit() {
  const entries = names.value
  if (!canImport.value) return
  saving.value = true
  const endpoint = props.kind === '标签' ? '/api/tags/import' : '/api/categories/import'
  const batchSize = 500
  const totals = { created: 0, skipped: 0, invalid: 0 }
  let completed = 0
  let interrupted = false
  try {
    while (completed < entries.length) {
      notice.value = `已处理 ${completed} / ${entries.length} 项`
      const batch = entries.slice(completed, completed + batchSize)
      const { data } = await api.post<typeof totals>(endpoint, { names: batch, paths: paths.value })
      totals.created += data.created
      totals.skipped += data.skipped
      totals.invalid += data.invalid
      completed += batch.length
    }
  } catch {
    interrupted = true
  }
  const prefix = interrupted ? `导入中断，已确认 ${completed} 项，可重试。` : '导入完成。'
  notice.value = prefix + `新增 ${totals.created}，跳过重复 ${totals.skipped}，无效 ${totals.invalid}。`
  try {
    await props.refresh()
  } catch {
    notice.value += '列表刷新失败，请重新打开管理页面。'
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.import-form {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
  max-height: 62dvh;
  overflow-y: auto;
}

.input-heading,
.names {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.input-heading {
  justify-content: space-between;
}

.import-form p {
  margin: 0;
  line-height: 1.6;
  color: var(--el-text-color-regular);
}

.names {
  margin-top: 8px;
  max-height: 96px;
  overflow: auto;
}

.names span {
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--el-fill-color-light);
  overflow-wrap: anywhere;
}

.notice {
  margin: 0 0 12px;
  text-align: left;
  font-weight: 600;
  color: var(--el-text-color-primary);
}
</style>
