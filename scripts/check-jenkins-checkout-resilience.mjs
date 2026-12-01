import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

const [pipeline, guide] = await Promise.all([
  readFile(new URL('../Jenkinsfile', import.meta.url), 'utf8'),
  readFile(new URL('../docs/jenkins-nas-deployment.md', import.meta.url), 'utf8'),
])

assert.match(
  pipeline,
  /options\s*\{[\s\S]*?skipDefaultCheckout\(true\)/,
  'the pipeline must disable the hidden Declarative checkout',
)

const checkoutStage = pipeline.match(/stage\('Checkout'\)\s*\{([\s\S]*?)\n\s*stage\('Validate'\)/)?.[1]
assert.ok(checkoutStage, 'the named Checkout stage must exist')
assert.match(checkoutStage, /timeout\(time: 10, unit: 'MINUTES'\)/, 'checkout must have a bounded timeout')
assert.match(checkoutStage, /retry\(3\)\s*\{[\s\S]*?deleteDir\(\)[\s\S]*?git branch: \(params\.DEPLOY_BRANCH \?: 'main'\)/, 'GitHub checkout must retry the selected branch from a clean workspace')

const branchParameter = pipeline.match(/gitParameter\(([\s\S]*?)\n\s*\)/)?.[1]
assert.ok(branchParameter, 'the build form must use Git Parameter to discover remote branches')
assert.match(branchParameter, /name: 'DEPLOY_BRANCH'/)
assert.match(branchParameter, /type: 'PT_BRANCH'/)
assert.match(branchParameter, /branchFilter: 'origin\/\(\.\+\)'/)
assert.match(branchParameter, /defaultValue: 'main'/)
assert.match(branchParameter, /selectedValue: 'DEFAULT'/)
assert.match(branchParameter, /quickFilterEnabled: true/)
assert.match(guide, /DEPLOY_BRANCH/, 'the deployment guide must explain branch selection')

assert.match(guide, /读取 Jenkinsfile/, 'the deployment guide must explain the SCM bootstrap boundary')
assert.match(guide, /SCM checkout retry count/, 'the deployment guide must document bootstrap checkout retries')

console.log('Jenkins checkout runs once in a named, bounded, retryable stage')
