import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

const [pipeline, guide] = await Promise.all([
  readFile(new URL('../Jenkinsfile', import.meta.url), 'utf8'),
  readFile(new URL('../docs/jenkins-nas-deployment.md', import.meta.url), 'utf8'),
])

assert.doesNotMatch(pipeline, /^\s*pipeline\s*\{/m, 'the job must run without Declarative Pipeline')
assert.doesNotMatch(pipeline, /\bproperties\s*\(/, 'build parameters are configured in the Jenkins job')
assert.match(pipeline, /deployBranch = params\.DEPLOY_BRANCH \?: 'main'/)
assert.match(pipeline, /timeout\(time: 45, unit: 'MINUTES'\)/)

const checkoutStage = pipeline.match(/stage\('Checkout'\)\s*\{([\s\S]*?)\n\s*stage\('Validate'\)/)?.[1]
assert.ok(checkoutStage, 'the named Checkout stage must exist')
assert.match(checkoutStage, /timeout\(time: 10, unit: 'MINUTES'\)/, 'checkout must have a bounded timeout')
assert.match(checkoutStage, /retry\(3\)\s*\{[\s\S]*?deleteDir\(\)[\s\S]*?git branch: deployBranch/, 'GitHub checkout must retry the selected branch from a clean workspace')

assert.match(guide, /DEPLOY_BRANCH/, 'the deployment guide must explain branch selection')
assert.match(guide, /origin\/\(\.\+\)/, 'the deployment guide must cover the remote branch filter')
assert.match(guide, /Do not allow concurrent builds/, 'the job must serialize deployments')
assert.match(pipeline, /catch \(Exception failure\)[\s\S]*?rollback\.sh[\s\S]*?throw failure[\s\S]*?deploy\.sh cleanup[\s\S]*?finally\s*\{\s*deleteDir\(\)/)

assert.match(guide, /读取 Jenkinsfile/, 'the deployment guide must explain the SCM bootstrap boundary')
assert.match(guide, /SCM checkout retry count/, 'the deployment guide must document bootstrap checkout retries')

console.log('Jenkins checkout runs once in a named, bounded, retryable stage')
