<template>
  <div class="search-match">
    <span class="match-sources">{{ sources.join(' · ') }}</span>
    <p v-if="showExcerpt && match.descriptionExcerpt" class="match-excerpt">
      简介片段：{{ match.descriptionExcerpt }}
    </p>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { BookSearchMatch } from '@/stores/book'
import { usePreferencesStore } from '@/stores/preferences'

const props = defineProps<{ match: BookSearchMatch }>()
const preferences = usePreferencesStore()

const labels = { title: '书名', author: '作者', isbn: 'ISBN', description: '简介' }
const showExcerpt = computed(() => preferences.hydrated && !preferences.hideBookNames)
const sources = computed(() => {
  const result: string[] = []
  if (props.match.exact) result.push('精确匹配')
  if (props.match.keywordFields.length) {
    result.push(`关键词：${props.match.keywordFields.map(field => labels[field]).join('、')}`)
  } else if (props.match.keyword) {
    result.push('关键词匹配')
  }
  if (props.match.semantic) result.push('语义索引')
  return result
})
</script>

<style scoped>
.search-match {
  min-width: 0;
  margin-block-start: 4px;
  font-size: 0.8rem;
}

.match-sources {
  color: var(--text-secondary, var(--el-text-color-regular));
  overflow-wrap: anywhere;
}

.match-excerpt {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  margin: 3px 0 0;
  overflow: hidden;
  overflow-wrap: anywhere;
  color: var(--text-secondary, var(--el-text-color-regular));
}
</style>
