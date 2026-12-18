<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import MetadataSearch from '@/components/MetadataSearch.vue'
import api from '@/utils/api'
import { message, confirm } from '@/utils/message'
import { getCoverUrl } from '@/utils/cover'
import { shouldLoadBookCover } from '@/utils/imagePrivacy'
import { base, cover, type Overview, type Row } from './curation'

const props = defineProps<{ stats: Overview }>()
const emit = defineEmits<{ refresh: []; back: [] }>()
const router = useRouter()
const fields = {
  title: '书名', author: '作者', publisher: '出版社', publishDate: '出版时间',
  isbn: 'ISBN', description: '简介', seriesName: '系列名称', coverUrl: '封面',
}
type Key = keyof typeof fields
type Draft = Record<Key, string> & {
  id: number
  owner: number
  version: string
  filename: string
  own: boolean
  categoryId?: number
  tagIds: (number | string)[]
  seriesIndex?: number
}

const queue = ref<Row[]>([])
const search = ref('')
const draft = ref<Draft>()
const initial = ref('')
const file = ref<File>()
const image = ref('')
const busy = ref(false)
const failed = ref(false)
const current = computed(() => queue.value.findIndex(b => b.id === draft.value?.id))
const dirty = computed(() => !!draft.value && (!!file.value || JSON.stringify(draft.value) !== initial.value))
const visible = computed(() => queue.value.filter(b =>
  [b.title, b.author, b.library].join(' ').toLowerCase().includes(search.value.trim().toLowerCase())))
const queuePage = ref(1)
const queueSize = 50
const queueList = ref<HTMLElement>()
const portion = computed(() => visible.value.slice((queuePage.value - 1) * queueSize, queuePage.value * queueSize))
watch(search, () => { queuePage.value = 1 })
watch(queuePage, () => queueList.value?.scrollTo(0, 0))
const categories = computed(() => props.stats.categories.filter(c => c.owner === draft.value?.owner))
const tags = computed(() => props.stats.tags.filter(t => t.owner === draft.value?.owner))
const missing = computed(() => {
  const d = draft.value
  if (!d) return []
  return [
    (!d.author.trim() || /^(未知作者|未知|佚名|unknown( author)?)$/i.test(d.author.trim())) && '作者',
    !d.categoryId && '分类', !d.tagIds.length && '标签',
    !d.coverUrl && !file.value && '封面', !d.description.trim() && '简介',
  ].filter(Boolean)
})
const lookup = ref(false)
const candidate = ref<Partial<Record<Key, string>>>()
const selected = ref<Key[]>([])
const preview = ref('')
const compare = ref(false)
const changes = computed(() => (Object.keys(fields) as Key[]).filter(key =>
  candidate.value?.[key] && candidate.value[key] !== draft.value?.[key]))

function compareCandidate(value: Partial<Record<Key, string>>) {
  candidate.value = value
  selected.value = []
  compare.value = true
}

function accept() {
  if (!draft.value) return
  for (const key of selected.value) {
    draft.value[key] = String(candidate.value?.[key] ?? '')
    if (key === 'coverUrl') setImage()
  }
  compare.value = false
}

function setImage(next?: File) {
  if (image.value) URL.revokeObjectURL(image.value)
  image.value = next ? URL.createObjectURL(next) : ''
  file.value = next
}

function upload(event: Event) {
  const input = event.target as HTMLInputElement
  const next = input.files?.[0]
  input.value = ''
  if (!next) return
  if (next.size > 10 * 1024 * 1024) return message.warning('封面不能超过 10 MB')
  setImage(next)
}

async function authors(q: string, done: (items: { value: string }[]) => void) {
  const { data } = await api.get<string[]>(base + '/authors', {
    params: { q, owner: draft.value?.owner },
  })
  done(data.map(value => ({ value })))
}

async function read() {
  const d = draft.value!
  if (d.own) {
    window.open(router.resolve('/reader/' + d.id).href, '_blank', 'noopener')
    return
  }
  preview.value = (await api.get(base + '/preview/' + d.id)).data
}

function restore() {
  draft.value = JSON.parse(initial.value)
  setImage()
}

async function open(id: number) {
  const { data } = await api.post<Draft>(base + '/open/' + id)
  for (const key of Object.keys(fields) as Key[]) data[key] ??= ''
  initial.value = JSON.stringify(data)
  restore()
  failed.value = false
  const index = visible.value.findIndex(b => b.id === id)
  if (index >= 0) queuePage.value = Math.floor(index / queueSize) + 1
  else queuePage.value = 1
  await nextTick()
  const list = queueList.value
  const active = list?.querySelector<HTMLElement>('[aria-pressed="true"]')
  if (list && active) {
    const top = active.getBoundingClientRect().top - list.getBoundingClientRect().top
    if (top < 0 || top + active.offsetHeight > list.clientHeight) list.scrollTop += top
  }
}

async function reload() {
  const { data } = await api.get<Row[]>(base + '/queue')
  queue.value = data
  const target = data.find(b => b.resume) ?? data[0]
  if (target) await open(target.id)
  else {
    draft.value = undefined
    setImage()
  }
  failed.value = false
}

async function run(task: () => Promise<void>) {
  if (busy.value) return false
  busy.value = true
  try {
    await task()
    return true
  } catch {
    failed.value = true
    return false
  } finally {
    busy.value = false
  }
}

async function submit(action: string) {
  const d = draft.value!
  const form = new FormData()
  const data = {
    ...d, action,
    tagIds: d.tagIds.filter(id => typeof id === 'number'),
    newTags: d.tagIds.filter(id => typeof id === 'string'),
  }
  form.append('edit', new Blob([JSON.stringify(data)], { type: 'application/json' }))
  if (file.value) form.append('file', file.value)
  await api.post(base + '/submit', form)
  initial.value = JSON.stringify(d)
  setImage()
  emit('refresh')
  if (action === 'save') {
    await open(d.id)
    message.success('已保存，仍在待整理队列')
  } else {
    draft.value = undefined
    await reload()
  }
}

async function leave(): Promise<boolean> {
  if (busy.value) return false
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm('当前书籍有未保存的修改。关闭此窗口可取消切换。', '保存后离开？', {
      distinguishCancelAndClose: true,
      confirmButtonText: '保存并继续',
      cancelButtonText: '放弃修改',
      showClose: true,
    })
    return await run(() => submit('save'))
  } catch (action) {
    return action === 'cancel'
  }
}

async function change(id?: number) {
  if (!await leave()) return
  await run(() => id ? open(id) : reload())
}

async function act(action: string) {
  if (!draft.value || busy.value) return
  if (action === 'remove' && !await confirm('移出待整理队列？书籍及已保存的信息会保留。')) return
  if (['remove', 'skip'].includes(action) && !await leave()) return
  await run(() => submit(action))
}

function shortcut(e: KeyboardEvent) {
  if (e.repeat || e.isComposing || busy.value || !draft.value || lookup.value || compare.value ||
    document.querySelector('.el-overlay:not([style*="display: none"])') ||
    (e.target as HTMLElement)?.closest('input,textarea,select,[contenteditable=true],.el-select')) return
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') {
    e.preventDefault()
    void act('save')
  }
  if (!e.altKey) return
  if (e.key.toLowerCase() === 'j') void act('skip')
  else if (e.key === 'ArrowUp' && current.value > 0) void change(queue.value[current.value - 1].id)
  else if (e.key === 'ArrowDown' && current.value + 1 < queue.value.length) {
    void change(queue.value[current.value + 1].id)
  } else return
  e.preventDefault()
}

function unloading(e: BeforeUnloadEvent) {
  if (dirty.value) {
    e.preventDefault()
    e.returnValue = true
  }
}
onMounted(() => {
  void run(reload)
  window.addEventListener('keydown', shortcut)
  window.addEventListener('beforeunload', unloading)
})
onUnmounted(() => {
  setImage()
  window.removeEventListener('keydown', shortcut)
  window.removeEventListener('beforeunload', unloading)
})
onBeforeRouteLeave(leave)
defineExpose({ leave })
</script>

<template>
  <div v-loading="busy" class="workspace panel">
    <aside>
      <el-input v-model="search" clearable placeholder="搜索队列中的书名、作者" />
      <div ref="queueList" class="queue">
        <button v-for="book in portion" :key="book.id" class="entry"
          :aria-pressed="draft?.id === book.id" @click="change(book.id)">
          <img v-if="cover(book)" :src="cover(book)" loading="lazy" alt="" />
          <span v-else class="blank">{{ book.title[0] }}</span>
          <span>{{ book.title }}<small>{{ book.author || '未知作者' }} · {{ book.library }}</small></span>
        </button>
        <small v-if="!visible.length && search">队列中没有匹配项</small>
      </div>
      <el-pagination v-if="visible.length > queueSize" v-model:current-page="queuePage"
        :page-size="queueSize" :total="visible.length" layout="prev, slot, next">
        {{ queuePage }} / {{ Math.ceil(visible.length / queueSize) }}
      </el-pagination>
    </aside>
    <section v-if="draft" class="edit">
      <div class="line">
        <b>第 {{ current + 1 }} / {{ queue.length }} 本</b>
        <span class="grow" />
        <el-button text @click="change()">刷新队列</el-button>
        <el-button :disabled="current <= 0" @click="change(queue[current-1].id)">上一本</el-button>
        <el-button :disabled="current + 1 >= queue.length" @click="change(queue[current+1].id)">下一本</el-button>
      </div>
      <el-alert v-if="failed" type="warning" :closable="false"
        title="操作未完成，请核对输入。若书籍已变化，请先复制需保留的修改，再刷新队列。" />
      <small>原文件 · {{ draft.filename || '未记录' }}</small>
      <div class="sheet">
        <div class="art">
          <img v-if="image || cover(draft)" :src="image || cover(draft)" alt="当前封面" />
          <div v-else class="blank">{{ draft.title }}</div>
          <label class="upload">
            更换封面
            <input type="file" accept="image/jpeg,image/png,image/webp,image/gif" @change="upload" />
          </label>
          <el-button link @click="read">查看原书 ↗</el-button>
        </div>
        <el-form class="form" label-position="top">
          <el-form-item label="书名" class="wide">
            <el-input v-model="draft.title" maxlength="255" />
          </el-form-item>
          <el-form-item label="作者">
            <el-autocomplete v-model="draft.author" :fetch-suggestions="authors" clearable />
          </el-form-item>
          <el-form-item label="分类">
            <el-select v-model="draft.categoryId" filterable clearable placeholder="搜索分类">
              <el-option v-for="c in categories" :key="c.id" :value="c.id" :label="c.name" />
            </el-select>
          </el-form-item>
          <el-form-item label="标签" class="wide">
            <el-select v-model="draft.tagIds" multiple filterable allow-create default-first-option
              :reserve-keyword="false" placeholder="选择标签，或输入新名称并回车">
              <el-option v-for="t in tags" :key="t.id" :label="t.name" :value="t.id" />
            </el-select>
          </el-form-item>
          <div v-if="categories[0]?.recent || tags[0]?.recent" class="line wide">
            <small>最近使用</small>
            <el-button v-for="c in categories.filter(x => x.recent).slice(0,3)" :key="'c'+c.id"
              link type="primary" @click="draft.categoryId = c.id">{{ c.name }}</el-button>
            <el-button v-for="t in tags.filter(x => x.recent).slice(0,5)" :key="'t'+t.id"
              link :disabled="draft.tagIds.includes(t.id)" @click="draft.tagIds.push(t.id)">#{{ t.name }}</el-button>
          </div>
        </el-form>
      </div>
      <el-form class="form details" label-position="top">
        <el-form-item v-for="key in (['publisher','publishDate','isbn','seriesName'] as const)"
          :key="key" :label="fields[key]">
          <el-input v-model="draft[key]" />
        </el-form-item>
        <el-form-item label="卷序">
          <el-input-number v-model="draft.seriesIndex" :min="0" :max="9999.99" :controls="false" />
        </el-form-item>
        <el-form-item label="简介" class="wide">
          <el-input v-model="draft.description" type="textarea" :rows="4" />
        </el-form-item>
      </el-form>
      <div class="line">
        <el-button @click="lookup = true">搜索元数据</el-button>
        <el-button text :disabled="!dirty" @click="restore">恢复原始信息</el-button>
        <small v-if="missing.length">待补充 · {{ missing.join('、') }}</small>
      </div>
      <footer>
        <div class="line">
          <el-button text @click="act('remove')">移出队列</el-button>
          <span class="grow" />
          <el-button @click="act('skip')">跳过</el-button>
          <el-button @click="act('save')">仅保存</el-button>
          <el-button type="primary" :disabled="!draft.title.trim()" @click="act('finish')">
            整理完成并下一本
          </el-button>
        </div>
        <small>Ctrl / ⌘ + S 保存　 Alt + J 跳过　 Alt + ↑ / ↓ 切换书籍</small>
      </footer>
      <MetadataSearch v-model="lookup" :initial-title="draft.title" :initial-author="draft.author"
        :initial-isbn="draft.isbn" @apply="compareCandidate" />
      <el-dialog v-model="compare" title="选择要填入的字段" width="min(720px,94vw)">
        <p v-if="!changes.length">候选结果与当前信息一致。</p>
        <div v-for="key in changes" :key="key" class="difference">
          <el-checkbox v-model="selected" :value="key">{{ fields[key] }}</el-checkbox>
          <template v-if="key === 'coverUrl'">
            <img v-if="image || cover(draft)" :src="image || cover(draft)" alt="当前封面" />
            <span v-else>无封面</span>
            <img v-if="shouldLoadBookCover(draft.id)" :src="getCoverUrl(candidate?.coverUrl)" alt="候选封面" />
            <span v-else>候选封面已隐藏</span>
          </template>
          <template v-else>
            <span>{{ draft[key] || '空' }}</span>
            <b>{{ candidate?.[key] }}</b>
          </template>
        </div>
        <template #footer>
          <el-button @click="compare = false">取消</el-button>
          <el-button type="primary" :disabled="!selected.length" @click="accept">填入表单</el-button>
        </template>
      </el-dialog>
      <el-dialog :model-value="!!preview" title="原书预览" @close="preview = ''">
        {{ preview }}
      </el-dialog>
    </section>
    <el-empty v-else :description="failed ? '队列加载失败' : '待整理队列已清空'">
      <el-button v-if="failed" @click="change()">重试</el-button>
      <el-button @click="emit('back')">返回全部书籍</el-button>
    </el-empty>
  </div>
</template>

<style scoped src="./curation.css"></style>
