<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import api from '@/utils/api'
import { confirm, message } from '@/utils/message'
import Segments from '@/components/audio/AudioSegmented.vue'
import CurationEditor from './CurationEditor.vue'
import {
  base, cover, status, validAmount, eligible,
  type Filter, type Row, type Overview,
} from './curation'

const stats = ref<Overview>()
const editor = ref<InstanceType<typeof CurationEditor>>()
const tab = ref('all')
const layout = ref('list')
const tabs = [
  { value: 'all', label: '全部书籍' },
  { value: 'pending', label: '待整理' },
  { value: 'done', label: '已整理' },
]
const modes = [{ value: 'list', label: '列表' }, { value: 'grid', label: '卡片' }]
const filter = ref<Filter>({})
const query = computed(() => ({
  ...filter.value,
  status: tab.value === 'done' ? 'done' : filter.value.status,
}))
const rows = ref<Row[]>([])
const total = ref(0)
const page = ref(1)
const size = 36
const loading = ref(false)
const busy = ref(false)
const selected = ref(new Map<number, number>())
const checked = computed(() => rows.value.filter(row => selected.value.has(row.id)).length)
const percent = computed(() => stats.value?.total
  ? Math.round(stats.value.done / stats.value.total * 10000) / 100 : 0)
const shareDialog = ref(false)
const username = ref('')
let serial = 0

async function overview() {
  stats.value = (await api.get<Overview>(base)).data
  layout.value = stats.value.layout
}

async function load(next = 1) {
  const request = ++serial
  loading.value = true
  try {
    const { data } = await api.post(base + '/books', query.value, { params: { page: next, size } })
    if (request !== serial) return
    rows.value = data.rows
    page.value = data.page
    total.value = data.total
  } finally {
    if (request === serial) loading.value = false
  }
}

watch(query, (_, __, cleanup) => {
  ++serial
  selected.value.clear()
  if (tab.value === 'pending') return
  loading.value = true
  const timer = window.setTimeout(() => load(), 220)
  cleanup(() => window.clearTimeout(timer))
}, { deep: true })

onMounted(() => Promise.all([overview(), load()]))

async function switchTab(value: string) {
  if (value === tab.value || busy.value || (editor.value && !await editor.value.leave())) return
  tab.value = value
  filter.value = {}
  rows.value = []
  await overview()
}

async function setLayout(value: string) {
  await api.put(base + '/layout', null, { params: { layout: value } })
  layout.value = value
}

function toggle(row: Row, check: boolean) {
  if (check) selected.value.set(row.id, row.revision ?? 0)
  else selected.value.delete(row.id)
}

async function batch(mode: 'selected' | 'all' | 'random' | 'reset') {
  if (busy.value) return
  busy.value = true
  try {
    if (mode === 'reset') {
      if (!await confirm('将选中的 ' + selected.value.size + ' 本书重置为未整理？书籍信息不会回退。')) return
      await api.post(base + '/reset', Object.fromEntries(selected.value))
      message.success('已重置整理状态')
    } else {
      if (mode === 'all' && !await confirm('加入全部 ' + total.value + ' 本筛选结果？已在队列中的书将跳过。')) return
      if (mode === 'random' && amount.value > available.value &&
        !await confirm('仅剩 ' + available.value + ' 本符合条件，全部加入？')) return
      const payload = mode === 'random' ? { ...draw.value, amount: amount.value }
        : mode === 'all' ? { filter: query.value, allMatching: true } : { ids: [...selected.value.keys()] }
      const { data } = await api.post(base + '/enqueue', payload)
      message.success('已加入 ' + data.added + ' 本，跳过 ' + data.skipped + ' 本')
      randomDialog.value = false
    }
    selected.value.clear()
    await Promise.all([overview(), load(page.value)])
  } finally {
    busy.value = false
  }
}

const randomDialog = ref(false)
const owner = ref<number>()
const useFilter = ref(true)
const excludeDone = ref(true)
const preset = ref('20')
const customAmount = ref(20)
const presets = ['10','20','50','100','自定义'].map(value => ({ value, label: value }))
const amount = computed(() => preset.value === '自定义' ? customAmount.value : Number(preset.value))
const available = ref(0)
const draw = computed(() => ({
  filter: eligible(query.value, useFilter.value, owner.value),
  excludeDone: excludeDone.value,
}))
watch([draw, randomDialog], async (_, __, cleanup) => {
  if (!randomDialog.value) return
  available.value = 0
  let active = true
  cleanup(() => { active = false })
  const { data } = await api.post(base + '/available', draw.value)
  if (active) available.value = data
})

async function access(id?: number) {
  if (id) {
    if (!await confirm('撤销该账号对你书库的整理权限？')) return
    await api.delete(base + '/members/' + id)
  } else {
    if (!await confirm('允许 ' + username.value + ' 查看和修改你全部书籍的元数据、封面及整理状态，并预览正文？')) return
    await api.post(base + '/members', null, { params: { username: username.value } })
    username.value = ''
  }
  await overview()
}
</script>

<template>
  <main v-if="stats" class="curation">
    <header class="line">
      <h1>书库整理</h1>
      <span class="grow" />
      <el-button text @click="shareDialog = true">协作权限</el-button>
      <el-button v-if="tab !== 'pending'" type="primary" @click="owner = filter.owner; randomDialog = true">
        随机加入
      </el-button>
    </header>
    <section class="overview panel">
      <div>
        <div class="line">
          <strong>{{ percent }}%</strong>
          <span>已整理 {{ stats.done }} / {{ stats.total }} 本</span>
        </div>
        <el-progress :percentage="percent" :show-text="false" color="var(--primary)" />
      </div>
      <div v-for="[name, value] in [
        ['未整理', stats.total - stats.pending - stats.done], ['待整理', stats.pending],
        ['今日完成', stats.today], ['本周完成', stats.week],
      ]" :key="name">
        <small>{{ name }}</small>
        <b>{{ value }}</b>
      </div>
    </section>
    <nav class="line">
      <Segments :model-value="tab" :options="tabs" label="整理状态" @update:model-value="switchTab" />
      <span class="grow" />
      <Segments v-if="tab !== 'pending'" compact :model-value="layout" :options="modes"
        label="书籍视图" @update:model-value="setLayout" />
    </nav>
    <CurationEditor v-if="tab === 'pending'" ref="editor" :stats="stats"
      @refresh="overview" @back="switchTab('all')" />
    <section v-else class="panel">
      <div class="filters">
        <el-input v-model="filter.keyword" placeholder="搜索书名、作者" clearable />
        <el-select v-model="filter.owner" clearable placeholder="全部书库">
          <el-option v-for="o in stats.owners" :key="o.id" :value="o.id" :label="o.name" />
        </el-select>
        <el-select v-if="tab === 'all'" v-model="filter.status" clearable placeholder="整理状态">
          <el-option label="未整理" value="new" />
          <el-option label="待整理" value="pending" />
          <el-option label="已整理" value="done" />
        </el-select>
        <el-select v-else v-model="filter.curator" clearable filterable placeholder="整理人">
          <el-option v-for="name in stats.curators" :key="name" :value="name" />
        </el-select>
        <el-select v-model="filter.format" clearable placeholder="格式">
          <el-option v-for="format in stats.formats" :key="format" :value="format" />
        </el-select>
        <el-select v-model="filter.author" clearable placeholder="作者信息">
          <el-option label="未知作者" value="unknown" />
          <el-option label="作者为空" value="empty" />
        </el-select>
        <el-select v-for="key in (['category', 'tag'] as const)" :key="key" v-model="filter[key]"
          clearable filterable :placeholder="key === 'category' ? '分类' : '标签'">
          <el-option :label="key === 'category' ? '未分类' : '无标签'" :value="0" />
          <el-option v-for="item in (key === 'category' ? stats.categories : stats.tags)"
            :key="item.id" :value="item.id"
            :label="item.name + (stats.owners.length > 1 ? ' · ' + item.username : '')" />
        </el-select>
        <el-select v-for="key in (['cover', 'description'] as const)" :key="key" v-model="filter[key]"
          clearable :placeholder="key === 'cover' ? '封面' : '简介'">
          <el-option v-for="yes in [true,false]" :key="String(yes)" :value="yes"
            :label="(yes ? '有' : '无') + (key === 'cover' ? '封面' : '简介')" />
        </el-select>
        <el-button text @click="filter = {}">重置筛选</el-button>
      </div>
      <div class="line actions">
        <el-checkbox :model-value="checked > 0 && checked === rows.length"
          :indeterminate="checked > 0 && checked < rows.length"
          @change="(value: unknown) => rows.forEach(row => toggle(row, !!value))">全选本页</el-checkbox>
        <span>已选 {{ selected.size }} / {{ total }} 本</span>
        <el-button v-if="selected.size" link @click="selected.clear()">清空</el-button>
        <span class="grow" />
        <el-button v-if="tab === 'done'" :disabled="busy || !selected.size" @click="batch('reset')">
          重置为未整理
        </el-button>
        <el-button :disabled="busy || loading || !total" @click="batch('all')">全部筛选结果加入</el-button>
        <el-button type="primary" :disabled="busy || !selected.size" @click="batch('selected')">
          {{ tab === 'done' ? '重新加入' : '加入待整理' }}
        </el-button>
      </div>
      <div v-loading="loading" :class="layout">
        <button v-for="book in rows" :key="book.id" class="book" :aria-pressed="selected.has(book.id)"
          @click="toggle(book, !selected.has(book.id))">
          <span class="tick">{{ selected.has(book.id) ? '✓' : '' }}</span>
          <img v-if="cover(book)" :src="cover(book)" loading="lazy" alt="" />
          <span v-else class="blank">{{ book.title.slice(0, 1) }}</span>
          <span class="meta">
            <b>{{ book.title }}</b>
            <small>{{ book.author || '作者为空' }} · {{ book.library }} · {{ book.format }}</small>
          </span>
          <span>{{ book.category || '未分类' }}<small>{{ book.tags || '无标签' }}</small></span>
          <span :class="{ accent: book.position || book.finished }">
            {{ status(book) }}
            <small v-if="book.finished">{{ book.curator }} · {{ String(book.finished).replace('T',' ').slice(0,16) }}</small>
          </span>
        </button>
      </div>
      <el-empty v-if="!loading && !total" description="没有符合条件的书籍" />
      <el-pagination v-if="total" :current-page="page" :page-size="size" :total="total"
        layout="prev, pager, next" :pager-count="5" @current-change="load" />
    </section>

    <el-dialog v-model="randomDialog" title="随机加入待整理区" width="min(430px, 94vw)">
      <el-form label-position="top">
        <el-form-item label="抽取范围">
          <el-select v-model="owner" clearable placeholder="全部书库">
            <el-option v-for="o in stats.owners" :key="o.id" :value="o.id" :label="o.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="抽取数量">
          <Segments v-model="preset" compact :options="presets" label="抽取数量" />
          <el-input-number v-if="preset === '自定义'" v-model="customAmount"
            :controls="false" placeholder="输入正整数" />
        </el-form-item>
        <el-checkbox v-model="excludeDone">排除已整理书籍</el-checkbox>
        <el-checkbox v-model="useFilter">使用当前筛选条件</el-checkbox>
        <p>可抽取 {{ available }} 本，已自动排除待整理书籍。</p>
      </el-form>
      <template #footer>
        <el-button @click="randomDialog = false">取消</el-button>
        <el-button type="primary" :disabled="!available || !validAmount(amount) || busy"
          @click="batch('random')">随机加入</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="shareDialog" title="我的书库 · 协作权限" width="min(440px, 94vw)">
      <p>授权账号可整理你书库的全部书籍，包括查看正文预览和修改书籍信息。</p>
      <div class="line">
        <el-input v-model="username" class="grow" placeholder="输入家庭成员的用户名" />
        <el-button type="primary" :disabled="!username.trim()" @click="access()">授权</el-button>
      </div>
      <p v-for="member in stats.members" :key="member.id" class="line">
        <span class="grow">{{ member.name }}</span>
        <el-button @click="access(member.id)">撤销</el-button>
      </p>
    </el-dialog>
  </main>
</template>

<style scoped src="./curation.css"></style>
