import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { createRequire } from 'node:module'
import { compileScript, parse } from 'vue/compiler-sfc'
import ts from 'typescript'

const source = await readFile(new URL('../src/components/PlainTextExport.vue', import.meta.url), 'utf8')
const script = compileScript(parse(source).descriptor, { id: 'export' })
const code = ts.transpile(script.content, { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 })
const exports = {}
const utils = {}
const utilsSource = await readFile(new URL('../src/utils/plainText.ts', import.meta.url), 'utf8')
new Function('exports', ts.transpile(utilsSource, { module: ts.ModuleKind.CommonJS }))(utils)
const requireModule = createRequire(import.meta.url)
const resolve = name => name === '../utils/plainText' ? utils : requireModule(name)
let file
let downloads = 0
let released = false
const anchor = {
  click() { downloads++ },
  remove() {},
}
const document = {
  createElement: () => anchor,
  body: { appendChild() {} },
}
const urls = {
  createObjectURL(blob) {
    file = blob
    return 'blob:export'
  },
  revokeObjectURL(url) {
    assert.equal(url, 'blob:export')
    released = true
  },
}
new Function('exports', 'require', 'document', 'URL', 'window', code)(
  exports, resolve, document, urls, { setTimeout: fn => fn() },
)
const items = Array.from({ length: 12 }, (_, i) => ({
  name: '科幻，小说' + i,
  path: '文学 / 科幻，小说' + i,
}))
const setup = kind => exports.default.setup({ kind, items }, { expose() {} })
const tags = setup('标签')
tags.open()
const names = items.map(item => item.name)
assert.equal(tags.preview.value, names.slice(0, 10).join('\r\n'))
for (const delimiter of ['\r\n', ',', '，', ';', '；', '、', ' ', '\t']) {
  assert.ok(tags.separators.some(option => option.value === delimiter))
  tags.separator.value = delimiter
  tags.download()
  assert.equal(anchor.download, '书籍标签.txt')
  assert.equal(file.type, 'text/plain;charset=utf-8')
  assert.equal(await file.text(), names.join(delimiter))
}
assert.ok(released)
const categories = setup('分类')
categories.open()
categories.separator.value = 'custom'
categories.download()
assert.equal(downloads, 8)
categories.custom.value = ' | '
categories.includeParents.value = true
categories.download()
assert.equal(anchor.download, '书籍分类.txt')
assert.equal(await file.text(), items.map(item => item.path).join(' | '))
categories.open()
assert.equal(categories.preview.value, names.slice(0, 10).join('\r\n'))
console.log('标签和分类 TXT 导出、分隔符、预览范围、路径和下载清理通过')

const importSource = await readFile(new URL('../src/components/PlainTextImport.vue', import.meta.url), 'utf8')
const importScript = compileScript(parse(importSource).descriptor, { id: 'import' })
const importCode = ts.transpile(importScript.content, {
  module: ts.ModuleKind.CommonJS,
  target: ts.ScriptTarget.ES2022,
})
const calls = []
const api = {
  async post(url, body) {
    calls.push({ url, ...body })
    return { data: { created: body.names.length, skipped: 0, invalid: 0 } }
  },
}
const importer = {}
new Function('exports', 'require', importCode)(importer, name =>
  name === '@/utils/api' ? { default: api } : resolve(name))
let refreshed = 0
const importSetup = kind => importer.default.setup({
  kind,
  refresh: async () => { refreshed++ },
}, { expose() {} })
const tagImport = importSetup('标签')
tagImport.open()
tagImport.text.value = 'A\r\n B \rC\n\n'
assert.deepEqual(tagImport.names.value, ['A', 'B', 'C'])
assert.ok(!utils.separators.some(option => option.value === 'auto'))
tagImport.separator.value = 'auto'
tagImport.text.value = ' 科幻,历史；\r\n，文学、 传记;\tScience Fiction\r随笔\n\n'
assert.deepEqual(tagImport.names.value, ['科幻', '历史', '文学', '传记', 'Science Fiction', '随笔'])
tagImport.text.value = '，；\r\n,、\t'
assert.equal(tagImport.canImport.value, false)
tagImport.separator.value = 'custom'
tagImport.custom.value = 'auto'
tagImport.text.value = '甲，乙auto丙'
assert.deepEqual(tagImport.names.value, ['甲，乙', '丙'])
tagImport.separator.value = '\r\n'
assert.deepEqual(tagImport.names.value, ['甲，乙auto丙'])
for (const { value } of utils.separators) {
  tagImport.separator.value = value
  tagImport.custom.value = '.*'
  const separator = value === 'custom' ? '.*' : value
  tagImport.text.value = ['历史', '文学', '', '科幻'].join(separator)
  assert.deepEqual(tagImport.names.value, ['历史', '文学', '科幻'])
}
tagImport.custom.value = ''
assert.equal(tagImport.canImport.value, false)
tagImport.separator.value = '\r\n'
const select = (dialog, file) => dialog.chooseFile({ target: { files: [file] } })
await select(tagImport, new File([new Uint8Array([255])], 'bad.txt'))
assert.equal(tagImport.canImport.value, false)
assert.match(tagImport.feedback.value, /UTF-8/)
const many = Array.from({ length: 501 }, (_, index) => '名称' + index)
await select(tagImport, new File(['\ufeff' + many.join('\n')], '列表.TXT'))
await tagImport.submit()
assert.deepEqual(calls.map(call => call.names.length), [500, 1])
assert.equal(calls[0].url, '/api/tags/import')
assert.equal(calls[0].names[0], '名称0')
assert.match(tagImport.feedback.value, /新增 501/)
assert.equal(refreshed, 1)
const categoryImport = importSetup('分类')
categoryImport.open()
categoryImport.paths.value = true
categoryImport.separator.value = 'auto'
const mixed = new File(['文学 / 小说，文学 / 诗歌;\r\n外语 / New York'], '混合分类.txt')
await select(categoryImport, mixed)
assert.deepEqual(categoryImport.names.value, ['文学 / 小说', '文学 / 诗歌', '外语 / New York'])
assert.equal(categoryImport.canImport.value, true)
categoryImport.separator.value = ' '
await select(categoryImport, new File([file], '分类.txt'))
assert.equal(categoryImport.canImport.value, false)
categoryImport.separator.value = 'custom'
categoryImport.custom.value = ' | '
await categoryImport.submit()
assert.deepEqual(calls.at(-1), {
  url: '/api/categories/import',
  paths: true,
  names: items.map(item => item.path),
})
api.post = async () => { throw new Error('offline') }
await categoryImport.submit()
assert.match(categoryImport.feedback.value, /导入中断/)
assert.equal(categoryImport.canImport.value, true)
console.log('粘贴和文件导入、分隔符、分类路径往返、分批提交及中断重试通过')
