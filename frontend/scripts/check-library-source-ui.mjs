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
    page.on('pageerror', error => errors.push(error.message))
    await page.addInitScript(() => localStorage.setItem('token', 'source-test'))
    await page.route('**/api/**', route => {
      const path = new URL(route.request().url()).pathname
      const data = {
        '/api/user/profile': { id: 1, username: 'reader', role: 'ADMIN' },
        '/api/user/preferences': {},
        '/api/user/dock-icons': { userId: 1, icons: [], versions: {} },
        '/api/books': { content: [], totalElements: 0, totalPages: 0, size: 10, number: 0 },
        '/api/books/source-sites': ['网站甲', '网站乙'],
        '/api/scan-directories': [
          { id: 5, path: '/书籍/小说' },
          { id: 6, path: '/隐藏', libraryVisible: false },
        ],
      }
      return route.fulfill({ json: data[path] ?? [] })
    })
    await page.goto(server.resolvedUrls.local[0] + 'books')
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
    await menu.getByRole('checkbox', { name: '/书籍/小说' }).check()
    assert.equal(await menu.getByRole('checkbox').count(), 1)
    assert.equal(await trigger.getAttribute('title'), '/书籍/小说')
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
