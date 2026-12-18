<template>
  <button
    type="button"
    class="btn"
    :disabled="disabled || !items.length"
    @click="open"
  >
    导出{{ kind }}
  </button>
  <el-dialog
    v-model="visible"
    :title="'导出' + kind"
    width="min(460px, 94vw)"
    append-to-body
    destroy-on-close
  >
    <div class="export-form">
      <p>{{ scope }} · 共 {{ items.length }} 个{{ kind }}</p>
      <el-checkbox v-if="kind === '分类'" v-model="includeParents">
        包含上级分类路径
      </el-checkbox>
      <div>
        <p class="field-label">分隔符</p>
        <el-select v-model="separator" aria-label="分隔符">
          <el-option
            v-for="option in separators"
            :key="option.label"
            :value="option.value"
            :label="option.label"
          />
        </el-select>
      </div>
      <el-input
        v-if="separator === 'custom'"
        v-model="custom"
        placeholder="输入分隔符，例如 | 或 ##"
        aria-label="自定义分隔符"
      />
      <div>
        <p class="field-label">文本预览{{ items.length > 10 ? '（前 10 项）' : '' }}</p>
        <pre>{{ delimiter ? preview : '请先输入分隔符' }}</pre>
      </div>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :disabled="!delimiter || !items.length" @click="download">
        下载 TXT
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'

type Item = { name: string, path?: string }

const props = defineProps<{
  kind: '标签' | '分类'
  items: Item[]
  scope: string
  disabled?: boolean
}>()

const separators = [
  { label: '回车换行（每行一项）', value: '\r\n' },
  { label: '英文逗号 ,', value: ',' },
  { label: '中文逗号 ，', value: '，' },
  { label: '英文分号 ;', value: ';' },
  { label: '中文分号 ；', value: '；' },
  { label: '顿号 、', value: '、' },
  { label: '空格', value: ' ' },
  { label: '制表符', value: '\t' },
  { label: '自定义', value: 'custom' },
]
const visible = ref(false)
const includeParents = ref(false)
const separator = ref('\r\n')
const custom = ref('')
const delimiter = computed(() => separator.value === 'custom' ? custom.value : separator.value)
const preview = computed(() => formatText(props.items.slice(0, 10)))

function open() {
  includeParents.value = false
  separator.value = '\r\n'
  custom.value = ''
  visible.value = true
}

function formatText(items: Item[]) {
  return items
    .map(item => includeParents.value ? item.path ?? item.name : item.name)
    .join(delimiter.value)
}

function download() {
  if (!delimiter.value || !props.items.length) return
  const file = new Blob([formatText(props.items)], { type: 'text/plain;charset=utf-8' })
  const url = URL.createObjectURL(file)
  const link = document.createElement('a')
  link.href = url
  link.download = `书籍${props.kind}.txt`
  document.body.appendChild(link)
  try {
    link.click()
    visible.value = false
  } finally {
    link.remove()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  }
}
</script>

<style scoped>
.export-form {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 14px;
}

.export-form p {
  margin: 0;
  color: var(--text-secondary);
}

.export-form .field-label {
  margin-bottom: 6px;
  color: var(--text-primary);
  font-weight: 600;
}

.export-form pre {
  margin: 0;
  padding: 12px;
  max-height: 9em;
  overflow: auto;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  background: var(--el-fill-color-light);
  border-radius: var(--radius-md);
  font: inherit;
  line-height: 1.65;
}
</style>
