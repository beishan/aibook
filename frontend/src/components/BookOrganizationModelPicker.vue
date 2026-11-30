<template>
  <label class="model-picker">
    <span>本次整理模型</span>
    <select v-model="model" :disabled="disabled || loading">
      <option value="">{{ defaultLabel }}</option>
      <option v-for="option in options" :key="option.id" :value="option.id">{{ option.name }}</option>
    </select>
    <small v-if="error" role="status">{{ error }}</small>
  </label>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import api from '@/utils/api'

interface ModelOptions {
  defaultModel: string
  reachable: boolean
  options: { id: string; name: string }[]
}

defineProps<{ disabled?: boolean }>()
const model = defineModel<string>({ required: true })
const emit = defineEmits<{ availability: [available: boolean] }>()

const abort = new AbortController()
const loading = ref(true)
const error = ref('')
const defaultModel = ref('')
const options = ref<ModelOptions['options']>([])

const defaultLabel = computed(() => {
  if (loading.value) return '正在读取可用模型'
  return defaultModel.value ? '使用全站默认模型' : '请选择模型'
})

watch([model, loading, defaultModel, options], () => {
  const available = model.value
    ? options.value.some(option => option.id === model.value)
    : !!defaultModel.value
  emit('availability', !loading.value && available)
}, { immediate: true })

onMounted(async () => {
  try {
    const { data } = await api.get<ModelOptions>('/api/books/metadata-organization/models', {
      signal: abort.signal,
      headers: { 'X-Suppress-Error-Toast': 'true' },
    })
    defaultModel.value = data.defaultModel
    options.value = data.options
    if (!data.reachable) {
      error.value = '暂时无法读取已安装模型。'
    } else if (!data.defaultModel && !data.options.length) {
      error.value = '请先在「系统设置 → AI 模型」下载可用模型。'
    }
  } catch {
    if (!abort.signal.aborted) error.value = '无法读取整理模型。'
  } finally {
    loading.value = false
  }
})

onUnmounted(() => abort.abort())
</script>

<style scoped>
.model-picker {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.model-picker select {
  max-width: 100%;
}

.model-picker small {
  flex-basis: 100%;
}
</style>
