import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { createRequire } from 'node:module'
import { compileScript, parse } from 'vue/compiler-sfc'
import ts from 'typescript'

const source = await readFile(new URL('../src/components/PlainTextExport.vue', import.meta.url), 'utf8')
const script = compileScript(parse(source).descriptor, { id: 'export' })
const code = ts.transpile(script.content, { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 })
const exports = {}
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
  exports, createRequire(import.meta.url), document, urls, { setTimeout: fn => fn() },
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
