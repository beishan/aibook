import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { createServer } from 'vite'

const require = createRequire(import.meta.url)
const { chromium } = require(process.env.MOBILE_PLAYWRIGHT_PATH || 'playwright')
const server = await createServer({ server: { host: '127.0.0.1', port: 3196, open: false } })
const browser = await chromium.launch({ headless: true, channel: process.env.MOBILE_BROWSER_CHANNEL || 'chrome' })
try {
  await server.listen()
  for (const width of [1440, 360]) {
    const page = await browser.newPage({ viewport: { width, height: 820 } })
    page.setDefaultTimeout(6500)
    const errors = []
    const directory = { id: 5, path: '/书籍/小说', enabled: true, alias: '' }
    let added
    page.on('pageerror', error => errors.push(error.stack || error.message))
    await page.addInitScript(() => localStorage.setItem('token', 'source-test'))
    await page.route('**/api/**', route => {
      const path = new URL(route.request().url()).pathname
      if (path === '/api/scan-directories' && route.request().method() === 'POST') {
        added = route.request().postDataJSON()
        return route.fulfill({ json: { ...added, id: 7 } })
      }
      if (path === '/api/scan-directories/5/alias') {
        directory.alias = route.request().postDataJSON().alias
        return route.fulfill({ json: directory })
      }
      const data = {
        '/api/user/profile': { id: 1, username: 'reader', role: 'ADMIN' },
        '/api/user/preferences': {},
        '/api/operation-logs': { content: [], totalElements: 0, number: 0 },
        '/api/audiobooks': { content: [], totalElements: 0 },
        '/api/user/dock-icons': { userId: 1, icons: [], versions: {} },
        '/api/books': { content: [], totalElements: 0, totalPages: 0, size: 10, number: 0 },
        '/api/books/source-sites': ['网站甲', '网站乙'],
        '/api/scan-directories': [
          directory,
          { id: 6, path: '/隐藏', libraryVisible: false },
        ],
        '/api/scan-directories/scan-history': {
          content: [{ id: 1, directoryId: 5, directoryPath: directory.path, status: 'COMPLETED' }],
          totalElements: 1,
        },
      }
      return route.fulfill({ json: data[path] ?? [] })
    })
    const base = server.resolvedUrls.local[0]
    await page.goto(base + 'settings?tab=directories')
    await page.locator('.directory-header-actions').getByText('添加目录').click()
    await page.locator('#new-directory-alias').fill(' 儿童图书 ')
    await page.locator('#scan-manual-path').fill('/儿童书')
    await page.locator('#scan-manual-path').press('Enter')
    await page.locator('.scan-directory-dialog .dialog-footer .btn-primary').click()
    await page.locator('.scan-directory-dialog').waitFor({ state: 'hidden' })
    assert.equal(added.alias, '儿童图书')
    assert.equal(added.path, '/儿童书')
    const heading = page.locator('.directory-heading').first()
    async function saveAlias(name) {
      await heading.getByRole('button').click()
      const dialog = page.getByRole('dialog', { name: '扫描目录别名' })
      await dialog.getByRole('textbox').fill(name)
      await dialog.getByRole('button', { name: '保存' }).click()
      await dialog.waitFor({ state: 'hidden' })
      assert.equal(directory.alias, name.trim())
      assert.equal(await heading.locator('strong').textContent(), name.trim() || directory.path)
    }
    await saveAlias(' 临时名称 ')
    await saveAlias('')
    await saveAlias('家庭书房')
    await page.reload()
    await heading.getByText('家庭书房').waitFor()
    await page.getByRole('button', { name: /扫描记录/ }).click()
    await page.locator('.el-table__body').getByText('家庭书房').first().waitFor()
    await page.goto(base + 'audiobooks')
    await page.getByRole('button', { name: /导入有声书/ }).first().click()
    await page.getByText('NAS 目录', { exact: true }).click()
    await page.locator('.audio-import-source select option').filter({ hasText: '家庭书房' })
      .waitFor({ state: 'attached' })
    await page.goto(base + 'books')
    const trigger = page.locator('.source-trigger')
    const menu = page.locator('.source-menu')
    await trigger.click()
    await menu.getByText('爬取', { exact: true }).click()
    await menu.getByRole('checkbox', { name: '网站甲' }).check()
    assert.equal(await trigger.getAttribute('title'), '网站甲')
    await menu.getByRole('searchbox').fill('乙')
    assert.equal(await menu.getByRole('checkbox').count(), 1)
    await menu.getByText('全选', { exact: true }).click()
    assert.equal(await trigger.getAttribute('title'), '爬取 (2)')
    await menu.getByText('目录扫描', { exact: true }).click()
    await menu.getByRole('searchbox').fill('/书籍')
    await menu.getByRole('checkbox', { name: /家庭书房/ }).check()
    assert.equal(await menu.getByRole('checkbox').count(), 1)
    assert.equal(await trigger.getAttribute('title'), '家庭书房')
    const box = await menu.boundingBox()
    assert.ok(box.x >= 0 && box.x + box.width <= width, JSON.stringify(box))
    await menu.getByText('清空', { exact: true }).click()
    assert.equal(await trigger.getAttribute('title'), '目录扫描')
    await page.keyboard.press('Escape')
    await menu.waitFor({ state: 'hidden' })
    await trigger.press('ArrowDown')
    await menu.locator('button[aria-pressed=true]:focus').waitFor()
    await page.keyboard.press('ArrowDown')
    await page.keyboard.press('ArrowRight')
    await menu.locator('input[type=search]:focus').waitFor()
    await menu.getByText('全部来源', { exact: true }).click()
    await menu.waitFor({ state: 'hidden' })
    assert.equal(await trigger.getAttribute('title'), '全部来源')
    assert.deepEqual(errors, [])
    console.log('书库来源级联下拉框通过', width)
    await page.close()
  }
} finally {
  await browser.close()
  await server.close()
}
