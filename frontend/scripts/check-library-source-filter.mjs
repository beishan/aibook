import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const view = await readFile(new URL('../src/views/BooksView.vue', import.meta.url), 'utf8')
const sources = view.slice(view.indexOf('const filterSource ='), view.indexOf('const filterFormat ='))
const actions = view.slice(view.indexOf('const loadBooks = async'), view.indexOf('const handleToggleFavorite'))
const ref = value => ({ value })
const calls = []
const context = vm.createContext({
  ref,
  computed: getter => ({ get value() { return getter() } }),
  api: {
    async get(url) {
      if (url === '/api/books/source-sites') return { data: ['甲,乙', '示例网站'] }
      assert.equal(url, '/api/scan-directories')
      return { data: [
        { id: 3, path: '/books' },
        { id: 4, path: '/hidden', libraryVisible: false },
        { id: 5, path: '/other', alias: '家庭书房' },
      ] }
    },
  },
  loadBooksSequence: 0,
  coversPreparing: ref(false),
  searchKeyword: ref(' 三体 '),
  semanticSearch: ref(false),
  searchResultMode: ref(''),
  currentPage: ref(3),
  pageSize: ref(20),
  sortBy: ref('title'),
  filterFormat: ref('epub'),
  filterStatus: ref('READING'),
  filterCategoryId: ref('7'),
  filterIncludeChildren: ref(true),
  filterTagId: ref('9'),
  bookStore: {
    async fetchBooks(...args) {
      calls.push(args)
      return { content: [] }
    },
  },
  prepareBookCovers: async () => {},
})
const run = code => vm.runInContext(code, context)
run(ts.transpile(sources + actions, { target: ts.ScriptTarget.ES2022 }))
const filters = () => calls.at(-1)[4]

await run("chooseSource('CRAWLER')")
assert.equal(calls.at(-1)[0], 0)
assert.equal(filters().sourceType, 'CRAWLER')
assert.equal(filters().sourceSiteName, undefined)
run("sourceSearch.value = '示例'")
assert.equal(run('visibleSourceOptions.value.length'), 1)
run('selectAllSources()')
assert.equal(run('sourceSummary.value'), '爬取 (2)')
assert.deepEqual([...filters().sourceSiteName], ['甲,乙', '示例网站'])
assert.equal(filters().keyword, '三体')
assert.equal(filters().categoryId, 7)
assert.equal(filters().tagId, 9)
assert.equal(filters().format, 'epub')

await run("chooseSource('DIRECTORY_SCAN')")
assert.equal(run('sourceSearch.value'), '')
assert.equal(filters().sourceSiteName, undefined)
assert.equal(filters().scanDirectoryIds, undefined)
assert.equal(run('sourceOptions.value[0].label'), '/books')
run('selectAllSources()')
assert.deepEqual([...filters().scanDirectoryIds], ['3', '5'])
run("setSourceDetails(['5']); handleSemanticSearch()")
assert.equal(run('sourceSummary.value'), '家庭书房')
for (const query of ['书房', '/OTHER']) {
  run(`sourceSearch.value = '${query}'`)
  assert.equal(run('visibleSourceOptions.value[0].value'), '5')
}
assert.deepEqual([...filters().scanDirectoryIds], ['5'])
assert.equal(filters().semantic, true)
run('setSourceDetails([])')
assert.equal(filters().sourceType, 'DIRECTORY_SCAN')
assert.equal(filters().scanDirectoryIds, undefined)
run("chooseSource('UPLOAD')")
assert.equal(filters().sourceType, 'UPLOAD')
assert.equal(filters().scanDirectoryIds, undefined)
run('resetFilters()')
assert.equal(filters().sourceType, undefined)
assert.equal(filters().keyword, undefined)
console.log('书库来源二级筛选、全选、组合搜索、分页归位及重置验证通过')
