<template>
  <section class="backup-settings">
    <div class="backup-hero card glass">
      <div class="backup-hero-copy">
        <p class="backup-eyebrow">RECOVERY POINTS</p>
        <h2>数据备份</h2>
        <p>为数据库与书库文件建立独立备份计划，备份不再占用发版时间。</p>
      </div>
      <div class="backup-hero-actions">
        <button class="btn" :disabled="loading" @click="refreshAll">刷新</button>
        <button class="btn btn-primary" @click="openDialog('run')">立即备份</button>
      </div>
      <div class="backup-path" :class="pathStatusClass">
        <span class="backup-path-dot" />
        <span>NAS 备份目录</span>
        <code>{{ pathInfo?.path || '读取中…' }}</code>
        <strong>{{ pathStatusText }}</strong>
      </div>
    </div>

    <div class="backup-tabs" role="tablist" aria-label="数据备份页面">
      <span
        class="backup-tab-indicator"
        :class="`backup-tab-indicator--${activeTab}`"
        aria-hidden="true"
      />
      <button
        id="backup-tasks-tab"
        ref="taskTabButton"
        type="button"
        role="tab"
        :aria-selected="activeTab === 'tasks'"
        :aria-controls="'backup-tasks-panel'"
        :tabindex="activeTab === 'tasks' ? 0 : -1"
        @click="activateTab('tasks')"
        @keydown="handleTabKeydown($event, 'tasks')"
      >
        备份任务 <span>{{ tasks.length }}</span>
      </button>
      <button
        id="backup-retention-tab"
        ref="retentionTabButton"
        type="button"
        role="tab"
        :aria-selected="activeTab === 'retention'"
        :aria-controls="'backup-retention-panel'"
        :tabindex="activeTab === 'retention' ? 0 : -1"
        @click="activateTab('retention')"
        @keydown="handleTabKeydown($event, 'retention')"
      >
        保留策略
      </button>
      <button
        id="backup-executions-tab"
        ref="executionTabButton"
        type="button"
        role="tab"
        :aria-selected="activeTab === 'executions'"
        :aria-controls="'backup-executions-panel'"
        :tabindex="activeTab === 'executions' ? 0 : -1"
        @click="activateTab('executions')"
        @keydown="handleTabKeydown($event, 'executions')"
      >
        执行结果 <span>{{ executionTotal }}</span>
      </button>
    </div>

    <section
      id="backup-tasks-panel"
      class="backup-tab-panel"
      role="tabpanel"
      aria-labelledby="backup-tasks-tab"
      tabindex="0"
      v-show="activeTab === 'tasks'"
    >
      <div class="backup-section-heading">
        <div><span class="backup-section-kicker">PLANS</span><h3>备份任务</h3></div>
        <button class="btn btn-primary" @click="openDialog('task')">＋ 新建任务</button>
      </div>

      <div v-if="loading && tasks.length === 0" class="backup-empty">正在读取备份计划…</div>
      <div v-else-if="tasks.length === 0" class="backup-empty card glass">
        <span class="backup-empty-mark">＋</span>
        <strong>还没有备份任务</strong>
        <p>创建一个计划，选择备份内容和独立的执行时间。</p>
        <button class="btn btn-primary" @click="openDialog('task')">创建第一个任务</button>
      </div>
      <div v-else class="backup-list-frame card glass">
        <div class="backup-list-scroll">
          <table class="backup-data-table backup-task-table">
            <thead>
              <tr>
                <th scope="col">任务</th>
                <th scope="col">备份内容</th>
                <th scope="col">执行计划</th>
                <th scope="col">状态</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="task in tasks" :key="task.id">
                <th scope="row" class="task-name-cell" data-label="任务">{{ task.name }}</th>
                <td class="task-content-cell" data-label="备份内容">{{ contentLabel(task) }}</td>
                <td class="task-schedule-cell" data-label="执行计划">
                  <strong>{{ task.scheduleEnabled ? task.cronExpression : '仅手动执行' }}</strong>
                  <small v-if="task.scheduleEnabled">下次执行 {{ formatTime(task.nextRunAt) }}</small>
                  <small v-else>定时计划已关闭</small>
                </td>
                <td>
                  <span class="backup-task-state" :class="task.enabled ? 'is-on' : 'is-off'">
                    {{ task.enabled ? '已启用' : '已停用' }}
                  </span>
                </td>
                <td>
                  <div class="backup-task-actions">
                    <button class="btn btn-primary" :disabled="!pathInfo?.writable" @click="runTask(task)">立即备份</button>
                    <button class="btn" @click="openDialog('task', task)">编辑</button>
                    <button class="btn btn-danger" @click="removeTask(task)">删除</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <section
      id="backup-retention-panel"
      class="backup-tab-panel"
      role="tabpanel"
      aria-labelledby="backup-retention-tab"
      tabindex="0"
      v-show="activeTab === 'retention'"
    >
      <div class="backup-section-heading">
        <div><span class="backup-section-kicker">RETENTION</span><h3>备份保留策略</h3></div>
        <button
          class="btn btn-primary"
          :disabled="loading || retentionSaving"
          @click="saveRetention"
        >
          {{ retentionSaving ? '保存中…' : '保存保留设置' }}
        </button>
      </div>
      <section class="backup-retention card glass">
        <label class="backup-inline-check">
          <input v-model="retention.enabled" type="checkbox" />
          <span>启用自动清理</span>
        </label>
        <div class="backup-retention-fields">
          <label class="backup-retention-field">
            <span>最近备份全部保留</span>
            <div>
              <input v-model.number="retention.recentDays" type="number" min="1" max="3650" />
              <small>天</small>
            </div>
          </label>
          <label class="backup-retention-field">
            <span>之后每周保留最新成功备份</span>
            <div>
              <input v-model.number="retention.weeklyWeeks" type="number" min="0" max="520" />
              <small>周</small>
            </div>
          </label>
          <label class="backup-retention-field">
            <span>之后每月保留最新备份</span>
            <div>
              <input v-model.number="retention.monthlyMonths" type="number" min="0" max="120" />
              <small>个月</small>
            </div>
          </label>
          <p class="backup-retention-weekly-note">
            每周按周一至周日归类，保留该周最后一份成功备份；设为 0 可关闭每周保留。
          </p>
        </div>
        <p class="backup-retention-note">
          {{ retentionDescription }} 每天凌晨 04:15 执行清理。关闭自动清理时，备份文件不会自动删除；执行历史会保留。
        </p>
      </section>
    </section>

    <section
      id="backup-executions-panel"
      class="backup-tab-panel"
      role="tabpanel"
      aria-labelledby="backup-executions-tab"
      tabindex="0"
      v-show="activeTab === 'executions'"
    >
      <div class="backup-section-heading">
        <div><span class="backup-section-kicker">RUN HISTORY</span><h3>执行结果</h3></div>
        <span class="backup-history-note">共 {{ executionTotal }} 条记录，每页 20 条</span>
      </div>

      <div v-if="executions.length === 0" class="backup-empty card glass">
        <strong>暂无执行记录</strong>
        <p>手动执行或定时任务开始后，结果会显示在这里。</p>
      </div>
      <div v-else class="backup-list-frame card glass">
        <div class="backup-list-scroll">
          <table class="backup-data-table backup-execution-table">
            <thead>
              <tr>
                <th scope="col">执行时间</th>
                <th scope="col">任务</th>
                <th scope="col">备份内容 / 结果</th>
                <th scope="col">状态</th>
                <th scope="col">耗时</th>
                <th scope="col">文件数</th>
                <th scope="col">大小</th>
                <th scope="col">备份目录</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="execution in executions" :key="execution.id">
                <td class="execution-time-cell" data-label="执行时间">
                  {{ formatTime(execution.finishedAt || execution.startedAt) }}
                </td>
                <th scope="row" class="execution-task-cell" data-label="任务">{{ execution.taskName }}</th>
                <td class="execution-details-cell" data-label="备份内容 / 结果">
                  <div class="execution-summary-heading">
                    <strong>{{ execution.contents }}</strong>
                    <button
                      type="button"
                      class="btn execution-detail-button"
                      @click="openExecutionDetails(execution)"
                    >
                      详情
                    </button>
                  </div>
                  <div class="execution-progress-heading">
                    <span>{{ execution.currentStage || fallbackStage(execution.status) }}</span>
                    <span>{{ displayProgress(execution) }}%</span>
                  </div>
                  <div
                    class="execution-progress-track"
                    :class="{
                      'is-indeterminate': execution.currentStage === '导出 PostgreSQL 数据库'
                        && execution.status === 'RUNNING',
                    }"
                    role="progressbar"
                    :aria-label="`${execution.currentStage || fallbackStage(execution.status)}进度`"
                    :aria-valuenow="displayProgress(execution)"
                    aria-valuemin="0"
                    aria-valuemax="100"
                  >
                    <span :style="{ width: `${displayProgress(execution)}%` }" />
                  </div>
                </td>
                <td>
                  <span class="history-status" :class="`status-${execution.status.toLowerCase()}`">
                    <span>{{ statusGlyph(execution.status) }}</span>
                    {{ statusLabel(execution.status) }}
                  </span>
                  <small v-if="execution.deletionReason" class="execution-deletion-reason">
                    删除原因：{{ execution.deletionReason }}
                  </small>
                </td>
                <td class="execution-duration-cell" data-label="耗时">
                  {{ formatBackupDuration(execution) }}
                </td>
                <td data-label="文件数">{{ execution.fileCount ?? '—' }}</td>
                <td data-label="大小">{{ formatBytes(execution.fileSizeBytes) }}</td>
                <td class="execution-path-cell" data-label="备份目录">
                  <code v-if="execution.outputPath">{{ execution.outputPath }}</code>
                  <span v-else>—</span>
                </td>
                <td data-label="操作">
                  <button
                    v-if="isExecutionActive(execution)"
                    type="button"
                    class="btn"
                    :disabled="cancellingExecutionId !== null"
                    @click="cancelExecution(execution)"
                  >
                    {{ cancellingExecutionId === execution.id ? '提交中…' : '取消备份' }}
                  </button>
                  <button
                    v-if="!isExecutionDeleted(execution)"
                    type="button"
                    class="btn btn-danger backup-execution-delete"
                    :disabled="deletingExecutionId !== null || isExecutionActive(execution)"
                    :title="isExecutionActive(execution) ? '请等待备份执行结束后删除' : '删除记录及备份文件'"
                    @click="removeExecution(execution)"
                  >
                    {{ deletingExecutionId === execution.id ? '删除中…' : '删除' }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <div v-if="executionTotal > 0" class="backup-pagination" aria-label="备份执行结果分页">
        <span>第 {{ executionPage }} / {{ executionPages }} 页</span>
        <div>
          <button
            type="button"
            class="btn"
            :disabled="executionPage <= 1 || executionPageLoading"
            @click="changeExecutionPage(executionPage - 1)"
          >
            上一页
          </button>
          <button
            type="button"
            class="btn"
            :disabled="executionPage >= executionPages || executionPageLoading"
            @click="changeExecutionPage(executionPage + 1)"
          >
            下一页
          </button>
        </div>
      </div>
    </section>

    <el-dialog
      append-to-body
      v-model="executionDetailsVisible"
      title="备份执行详情"
      width="min(680px, calc(100vw - 32px))"
      destroy-on-close
    >
      <div v-if="selectedExecution" class="execution-detail-content">
        <div class="execution-detail-summary">
          <span class="backup-section-kicker">EXECUTION #{{ selectedExecution.id }}</span>
          <strong>{{ selectedExecution.taskName }}</strong>
          <span
            class="history-status"
            :class="'status-' + selectedExecution.status.toLowerCase()"
          >
            <span>{{ statusGlyph(selectedExecution.status) }}</span>
            {{ statusLabel(selectedExecution.status) }}
          </span>
        </div>
        <dl class="execution-detail-grid">
          <div v-if="selectedExecution.status === 'DELETED'" class="execution-detail-wide">
            <dt>删除原因</dt>
            <dd>{{ selectedExecution.deletionReason || '删除原因未知' }}</dd>
          </div>
          <div v-if="selectedExecution.status === 'DELETED'">
            <dt>删除标记时间</dt>
            <dd>{{ formatTime(selectedExecution.deletedAt) }}</dd>
          </div>
          <div v-if="selectedExecution.status === 'DELETED'">
            <dt>原执行状态</dt>
            <dd>{{ statusLabel(selectedExecution.executionStatus) }}</dd>
          </div>
          <div>
            <dt>备份内容</dt>
            <dd>{{ selectedExecution.contents || '—' }}</dd>
          </div>
          <div>
            <dt>当前阶段</dt>
            <dd>{{ selectedExecution.currentStage || fallbackStage(selectedExecution.status) }}</dd>
          </div>
          <div>
            <dt>整体进度</dt>
            <dd>
              {{ displayProgress(selectedExecution) }}%
              <div
                class="execution-progress-track execution-detail-progress-track"
                :class="{
                  'is-indeterminate': selectedExecution.currentStage === '导出 PostgreSQL 数据库'
                    && selectedExecution.status === 'RUNNING',
                }"
                role="progressbar"
                :aria-label="(selectedExecution.currentStage || fallbackStage(selectedExecution.status)) + '进度'"
                :aria-valuenow="displayProgress(selectedExecution)"
                aria-valuemin="0"
                aria-valuemax="100"
              >
                <span :style="{ width: displayProgress(selectedExecution) + '%' }" />
              </div>
            </dd>
          </div>
          <div>
            <dt>执行时间</dt>
            <dd>{{ formatTime(selectedExecution.startedAt) }}</dd>
          </div>
          <div>
            <dt>结束时间</dt>
            <dd>{{ formatTime(selectedExecution.finishedAt) }}</dd>
          </div>
          <div>
            <dt>执行耗时</dt>
            <dd>{{ formatBackupDuration(selectedExecution) }}</dd>
          </div>
          <div>
            <dt>文件数 / 数据大小</dt>
            <dd>{{ selectedExecution.fileCount ?? '—' }} / {{ formatBytes(selectedExecution.fileSizeBytes) }}</dd>
          </div>
          <div class="execution-detail-wide">
            <dt>阶段进度说明</dt>
            <dd>{{ formatExecutionText(selectedExecution.progressDetail) || '暂无进度说明' }}</dd>
          </div>
          <div class="execution-detail-wide">
            <dt>备份结果</dt>
            <dd class="execution-detail-pre">
              {{ formatExecutionText(selectedExecution.details) || '暂无结果详情' }}
            </dd>
          </div>
          <div v-if="selectedExecution.errorMessage" class="execution-detail-wide">
            <dt>错误信息</dt>
            <dd class="execution-detail-pre is-error">{{ selectedExecution.errorMessage }}</dd>
          </div>
          <div v-if="selectedExecution.outputPath" class="execution-detail-wide">
            <dt>备份目录</dt>
            <dd class="execution-detail-pre">{{ selectedExecution.outputPath }}</dd>
          </div>
        </dl>
      </div>
      <template #footer>
        <button
          v-if="selectedExecution && isExecutionActive(selectedExecution)"
          type="button"
          class="btn"
          :disabled="cancellingExecutionId !== null"
          @click="cancelExecution(selectedExecution)"
        >
          {{ cancellingExecutionId === selectedExecution.id ? '提交中…' : '取消备份' }}
        </button>
        <button type="button" class="btn" @click="executionDetailsVisible = false">关闭</button>
      </template>
    </el-dialog>

    <el-dialog
      append-to-body
      v-model="dialogVisible"
      :title="dialogTitle"
      width="min(620px, calc(100vw - 32px))"
      destroy-on-close
    >
      <div class="backup-form">
        <label v-if="dialogMode === 'task'" class="backup-field">
          <span>任务名称</span>
          <el-input v-model="draft.name" maxlength="120" placeholder="例如：每晚数据库备份" />
        </label>
        <fieldset class="backup-content-options">
          <legend>备份内容</legend>
          <label v-for="option in contentOptions" :key="option.key" class="backup-check-option">
            <input v-model="draft[option.key]" type="checkbox" />
            <span><strong>{{ option.label }}</strong><small>{{ option.description }}</small></span>
          </label>
        </fieldset>
        <div v-if="dialogMode === 'task'" class="backup-schedule-options">
          <label class="backup-inline-check">
            <input v-model="draft.enabled" type="checkbox" />
            <span>启用此任务</span>
          </label>
          <label class="backup-inline-check">
            <input v-model="draft.scheduleEnabled" type="checkbox" />
            <span>按计划定时执行</span>
          </label>
          <label v-if="draft.scheduleEnabled" class="backup-field">
            <span>定时规则（Cron）</span>
            <el-input v-model="draft.cronExpression" placeholder="0 0 2 * * ?" />
            <small>示例：每天 02:00 使用 <code>0 0 2 * * ?</code>；每周日 03:30 使用 <code>0 30 3 ? * SUN</code>。</small>
          </label>
        </div>
        <p class="backup-form-path">输出目录：<code>{{ pathInfo?.path || '/app/backups' }}</code></p>
      </div>
      <template #footer>
        <button class="btn" @click="dialogVisible = false">取消</button>
        <button class="btn btn-primary" :disabled="saving || !pathInfo?.writable" @click="submitDialog">
          {{ saving ? '提交中…' : dialogMode === 'run' ? '开始备份' : '保存任务' }}
        </button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { confirm, message } from '@/utils/message'
import {
  backupApi,
  formatBackupDuration,
  type BackupExecution,
  type BackupPath,
  type BackupRetentionSettings,
  type BackupTask,
  type BackupTaskInput,
} from '@/utils/backups'

type ContentKey = 'databaseEnabled' | 'booksEnabled' | 'uploadsEnabled' | 'crawlerDataEnabled'
type DialogMode = 'task' | 'run'
type BackupTab = 'tasks' | 'retention' | 'executions'

const contentOptions: { key: ContentKey; label: string; description: string }[] = [
  { key: 'databaseEnabled', label: 'PostgreSQL 数据库', description: '业务数据、账户与系统配置；使用 pg_dump 一致性归档。' },
  { key: 'booksEnabled', label: '书籍文件', description: '复制 NAS 上配置的主书库目录，文件量较大时耗时较长。' },
  { key: 'uploadsEnabled', label: '用户上传文件', description: '封面、导入文件等应用上传内容。' },
  { key: 'crawlerDataEnabled', label: '采集数据文件', description: '采集任务产生的中间文件和导出内容。' },
]

const tasks = ref<BackupTask[]>([])
const executions = ref<BackupExecution[]>([])
const deletingExecutionId = ref<number | null>(null)
const executionPage = ref(1)
const executionTotal = ref(0)
const executionPages = ref(0)
const executionActive = ref(false)
const executionPageLoading = ref(false)
let executionRequestSequence = 0
const pathInfo = ref<BackupPath | null>(null)
const loading = ref(false)
const saving = ref(false)
const retentionSaving = ref(false)
const dialogVisible = ref(false)
const executionDetailsVisible = ref(false)
const selectedExecutionId = ref<number | null>(null)
const dialogMode = ref<DialogMode>('task')
const editingId = ref<number | null>(null)
const activeTab = ref<BackupTab>('tasks')
const taskTabButton = ref<HTMLButtonElement | null>(null)
const retentionTabButton = ref<HTMLButtonElement | null>(null)
const executionTabButton = ref<HTMLButtonElement | null>(null)
let executionPollingTimer: ReturnType<typeof setTimeout> | null = null
let componentUnmounted = false

const emptyDraft = (): BackupTaskInput => ({
  name: '', databaseEnabled: true, booksEnabled: false, uploadsEnabled: false,
  crawlerDataEnabled: false, scheduleEnabled: true, enabled: true,
  cronExpression: '0 0 2 * * ?',
})
const draft = reactive<BackupTaskInput>(emptyDraft())
const retention = reactive<BackupRetentionSettings>({
  enabled: false,
  recentDays: 7,
  weeklyWeeks: 4,
  monthlyMonths: 12,
})

const dialogTitle = computed(() => dialogMode.value === 'run' ? '立即备份' : editingId.value ? '编辑备份任务' : '新建备份任务')
const selectedExecution = computed(
  () => executions.value.find(execution => execution.id === selectedExecutionId.value) ?? null,
)
const pathStatusText = computed(() => !pathInfo.value ? '正在检查' : pathInfo.value.writable ? '可写入' : pathInfo.value.exists ? '无写入权限' : '目录未挂载')
const pathStatusClass = computed(() => pathInfo.value?.writable ? 'path-ready' : 'path-error')
const retentionDescription = computed(() => {
  const weekly = retention.weeklyWeeks > 0
    ? `之后每周保留最近 ${retention.weeklyWeeks} 个自然周各 1 份最新成功备份；`
    : ''
  const monthly = retention.monthlyMonths > 0
    ? `更早的备份按月保留最新 1 份，共保留最近 ${retention.monthlyMonths} 个月。`
    : '超出以上范围的备份将清理。'
  return `保留最近 ${retention.recentDays} 天的所有备份；${weekly}${monthly}`
})

const activateTab = (tab: BackupTab) => {
  activeTab.value = tab
}

const focusTab = (tab: BackupTab) => {
  activateTab(tab)
  void nextTick(() => {
    const button = {
      tasks: taskTabButton.value,
      retention: retentionTabButton.value,
      executions: executionTabButton.value,
    }[tab]
    button?.focus()
  })
}

const handleTabKeydown = (event: KeyboardEvent, currentTab: BackupTab) => {
  const tabs: BackupTab[] = ['tasks', 'retention', 'executions']
  const currentIndex = tabs.indexOf(currentTab)

  if (event.key === 'ArrowRight' || event.key === 'ArrowLeft') {
    event.preventDefault()
    const step = event.key === 'ArrowRight' ? 1 : -1
    const nextIndex = (currentIndex + step + tabs.length) % tabs.length
    focusTab(tabs[nextIndex])
  } else if (event.key === 'Home') {
    event.preventDefault()
    focusTab('tasks')
  } else if (event.key === 'End') {
    event.preventDefault()
    focusTab('executions')
  }
}

const loadExecutionPage = async () => {
  const sequence = ++executionRequestSequence
  const requestedPage = executionPage.value
  executionPageLoading.value = true
  try {
    const result = await backupApi.executionPage(requestedPage - 1)
    if (componentUnmounted || sequence !== executionRequestSequence) return
    executions.value = result.content
    executionTotal.value = result.totalElements
    executionPages.value = result.totalPages
    executionPage.value = result.number + 1
    executionActive.value = result.active
  } finally {
    if (sequence === executionRequestSequence) executionPageLoading.value = false
  }
}

const changeExecutionPage = async (page: number) => {
  const previous = executionPage.value
  executionPage.value = page
  executionDetailsVisible.value = false
  try {
    await loadExecutionPage()
  } catch (error: any) {
    executionPage.value = previous
    message.error(error.response?.data?.message || '执行记录加载失败')
  } finally {
    syncExecutionPolling()
  }
}

const refreshAll = async (quiet = false) => {
  loading.value = true
  try {
    const [path, taskRows, , retentionSettings] = await Promise.all([
      backupApi.path(), backupApi.tasks(), loadExecutionPage(), backupApi.retention(),
    ])
    pathInfo.value = path
    tasks.value = taskRows
    syncExecutionPolling()
    Object.assign(retention, retentionSettings)
  } catch (error: any) {
    if (!quiet) message.error(error.response?.data?.message || '备份信息加载失败')
  } finally {
    loading.value = false
  }
}

const syncExecutionPolling = () => {
  if (executionPollingTimer) {
    clearTimeout(executionPollingTimer)
    executionPollingTimer = null
  }
  if (
    componentUnmounted
    || !executionActive.value
  ) return
  executionPollingTimer = setTimeout(() => {
    void refreshExecutions()
  }, 2000)
}

const refreshExecutions = async () => {
  try {
    await loadExecutionPage()
  } catch {
    // Keep the last progress snapshot and retry while an execution is active.
  } finally {
    syncExecutionPolling()
  }
}

const saveRetention = async () => {
  if (
    !Number.isInteger(retention.recentDays)
    || retention.recentDays < 1
    || retention.recentDays > 3650
  ) {
    message.warning('最近备份保留天数需设置为 1 到 3650 天')
    return
  }
  if (
    !Number.isInteger(retention.weeklyWeeks)
    || retention.weeklyWeeks < 0
    || retention.weeklyWeeks > 520
  ) {
    message.warning('每周备份保留周数需设置为 0 到 520 周')
    return
  }
  if (
    !Number.isInteger(retention.monthlyMonths)
    || retention.monthlyMonths < 0
    || retention.monthlyMonths > 120
  ) {
    message.warning('月度备份保留月数需设置为 0 到 120 个月')
    return
  }
  retentionSaving.value = true
  try {
    Object.assign(retention, await backupApi.updateRetention({ ...retention }))
    message.success('备份保留设置已保存')
  } catch (error: any) {
    message.error(error.response?.data?.message || '保存备份保留设置失败')
  } finally {
    retentionSaving.value = false
  }
}

const openDialog = (mode: DialogMode, task?: BackupTask) => {
  dialogMode.value = mode
  editingId.value = task?.id ?? null
  Object.assign(draft, task ? {
    name: task.name,
    databaseEnabled: task.databaseEnabled,
    booksEnabled: task.booksEnabled,
    uploadsEnabled: task.uploadsEnabled,
    crawlerDataEnabled: task.crawlerDataEnabled,
    scheduleEnabled: task.scheduleEnabled,
    enabled: task.enabled,
    cronExpression: task.cronExpression,
  } : emptyDraft())
  if (mode === 'run') draft.name = '立即备份'
  dialogVisible.value = true
}

const submitDialog = async () => {
  if (!hasContent()) {
    message.warning('至少选择一种备份内容')
    return
  }
  if (dialogMode.value === 'task' && !draft.name.trim()) {
    message.warning('请填写任务名称')
    return
  }
  saving.value = true
  try {
    if (dialogMode.value === 'run') {
      await backupApi.runImmediately({ ...draft })
      executionPage.value = 1
      message.success('备份已加入执行队列')
    } else if (editingId.value) {
      await backupApi.updateTask(editingId.value, { ...draft })
      message.success('备份任务已更新')
    } else {
      await backupApi.createTask({ ...draft })
      message.success('备份任务已创建')
    }
    dialogVisible.value = false
    await refreshAll(true)
  } catch (error: any) {
    message.error(error.response?.data?.message || '备份操作失败')
  } finally {
    saving.value = false
  }
}

const runTask = async (task: BackupTask) => {
  try {
    await backupApi.runTask(task.id)
    executionPage.value = 1
    message.success(`「${task.name}」已加入执行队列`)
    await refreshAll(true)
  } catch (error: any) {
    message.error(error.response?.data?.message || '无法启动备份任务')
  }
}

const removeTask = async (task: BackupTask) => {
  if (!window.confirm(`删除备份任务「${task.name}」？已有执行记录会保留。`)) return
  try {
    await backupApi.deleteTask(task.id)
    message.success('备份任务已删除')
    await refreshAll(true)
  } catch (error: any) {
    message.error(error.response?.data?.message || '删除备份任务失败')
  }
}

const cancellingExecutionId = ref<number | null>(null)

const cancelExecution = async (execution: BackupExecution) => {
  if (cancellingExecutionId.value !== null || !isExecutionActive(execution)) return
  cancellingExecutionId.value = execution.id
  try {
    const accepted = await confirm(
      '取消本次备份？已经生成的部分文件可能不完整，定时设置仍然生效。',
      '取消备份',
    )
    if (!accepted) return
    await backupApi.cancelExecution(execution.id)
    message.success('已提交取消请求')
    await refreshExecutions()
  } catch (error: any) {
    message.error(error.response?.data?.message || '取消备份失败，请稍后重试')
  } finally {
    cancellingExecutionId.value = null
  }
}

const isExecutionActive = (execution: BackupExecution) =>
  ['QUEUED', 'RUNNING'].includes(execution.executionStatus || execution.status)

const isExecutionDeleted = (execution: BackupExecution) =>
  execution.status === 'DELETED' || execution.deletedAt != null

const removeExecution = async (execution: BackupExecution) => {
  if (deletingExecutionId.value !== null
    || isExecutionActive(execution)
    || isExecutionDeleted(execution)) return
  deletingExecutionId.value = execution.id
  try {
    const accepted = await confirm(
      `确定删除「${execution.taskName}」的备份记录（#${execution.id}）？\n`
      + `执行时间：${formatTime(execution.startedAt)}\n`
      + `备份目录：${execution.outputPath || '无'}\n\n`
      + '此操作会永久删除该执行记录及对应目录内的全部备份文件，无法恢复。',
      '删除备份记录及文件',
    )
    if (!accepted) return
    await backupApi.deleteExecution(execution.id)
    if (selectedExecutionId.value === execution.id) executionDetailsVisible.value = false
    message.success('备份记录及对应文件已删除')
    try {
      await loadExecutionPage()
    } catch {
      message.error('删除已完成，但列表刷新失败，请点击刷新重新加载')
    }
    syncExecutionPolling()
  } catch (error: any) {
    message.error(error.response?.data?.message || '删除备份失败，请稍后重试')
  } finally {
    deletingExecutionId.value = null
  }
}

const hasContent = () => contentOptions.some(option => draft[option.key])
const contentLabel = (task: BackupTask) => contentOptions.filter(option => task[option.key]).map(option => option.label).join(' · ')
const formatTime = (value: string | null) => value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '—'
const formatBytes = (value: number | null) => {
  if (value === null) return '—'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  let size = Math.max(0, value)
  let unit = 0
  while (size >= 1024 && unit < units.length - 1) {
    size /= 1024
    unit += 1
  }
  return `${size >= 10 || unit === 0 ? size.toFixed(0) : size.toFixed(1)} ${units[unit]}`
}
const formatExecutionText = (value: string | null) => {
  if (!value) return ''
  return value
    .replace(/(\d+)\s*\/\s*(\d+)\s*字节/g, (_match, copied, total) => {
      return formatBytes(Number(copied)) + ' / ' + formatBytes(Number(total))
    })
    .replace(/(\d+)\s*字节/g, (_match, bytes) => formatBytes(Number(bytes)))
}

const statusLabel = (status: BackupExecution['status']) => ({
  QUEUED: '排队中',
  RUNNING: '执行中',
  SUCCESS: '成功',
  FAILED: '失败',
  CANCELLED: '已取消',
  DELETED: '已删除',
})[status]
const statusGlyph = (status: BackupExecution['status']) => ({
  QUEUED: '…',
  RUNNING: '↻',
  SUCCESS: '✓',
  FAILED: '!',
  CANCELLED: '×',
  DELETED: '×',
})[status]

const fallbackStage = (status: BackupExecution['status']) => ({
  QUEUED: '排队中',
  RUNNING: '正在处理',
  SUCCESS: '备份完成',
  FAILED: '备份失败',
  CANCELLED: '备份已取消',
  DELETED: '备份已删除',
})[status]

const displayProgress = (execution: BackupExecution) => {
  if (execution.status === 'SUCCESS') return 100
  return Math.max(0, Math.min(100, execution.progressPercent ?? 0))
}

const openExecutionDetails = (execution: BackupExecution) => {
  selectedExecutionId.value = execution.id
  executionDetailsVisible.value = true
}

onMounted(() => {
  void refreshAll()
})

onBeforeUnmount(() => {
  componentUnmounted = true
  if (executionPollingTimer) clearTimeout(executionPollingTimer)
})
</script>

<style scoped>
.backup-pagination {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 16px;
  color: var(--text-secondary);
}

.backup-pagination > div {
  display: flex;
  gap: 8px;
}

.backup-settings {
  display: grid;
  gap: 22px;
  color: var(--text-primary);
}

.backup-hero {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 22px;
  padding: 26px;
  border: 1px solid color-mix(in srgb, var(--primary-color) 18%, var(--border-color));
  background: linear-gradient(
    118deg,
    color-mix(in srgb, var(--primary-color) 9%, var(--surface-card)),
    var(--surface-card) 66%
  );
}

.backup-eyebrow,
.backup-section-kicker {
  margin: 0 0 7px;
  color: var(--primary-color);
  font-size: 10px;
  font-weight: 800;
  letter-spacing: .17em;
}

.backup-hero h2 {
  margin: 0;
  font-size: 24px;
  letter-spacing: -.035em;
}

.backup-hero-copy > p:last-child {
  margin: 7px 0 0;
  color: var(--text-secondary);
  font-size: 13px;
}

.backup-hero-actions {
  display: flex;
  align-items: center;
  gap: 9px;
}

.backup-path {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 9px;
  padding-top: 15px;
  border-top: 1px solid var(--border-color);
  color: var(--text-secondary);
  font-size: 12px;
}

.backup-path-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--warning);
}

.backup-path.path-ready .backup-path-dot {
  background: var(--success);
}

.backup-path.path-error .backup-path-dot {
  background: var(--danger);
}

.backup-path code,
.backup-form-path code {
  color: var(--text-primary);
  font-family: var(--font-mono, monospace);
  font-size: 11px;
  overflow-wrap: anywhere;
}

.backup-path strong {
  margin-left: auto;
  color: var(--text-primary);
  font-size: 11px;
}

.backup-section-heading {
  display: flex;
  justify-content: space-between;
  align-items: end;
  gap: 14px;
}

.backup-section-kicker {
  display: block;
  margin-bottom: 3px;
}

.backup-section-heading h3 {
  margin: 0;
  font-size: 18px;
  letter-spacing: -.02em;
}

.backup-tabs {
  position: relative;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  padding: 4px;
  border: 1px solid var(--border-color);
  border-radius: 15px;
  background: color-mix(in srgb, var(--bg-secondary) 72%, var(--surface-card));
  isolation: isolate;
}

.backup-tab-indicator {
  position: absolute;
  top: 4px;
  bottom: 4px;
  left: 4px;
  z-index: 0;
  width: calc((100% - 8px) / 3);
  border: 1px solid color-mix(in srgb, var(--primary-color) 20%, var(--border-color));
  border-radius: 11px;
  background: var(--surface-card);
  box-shadow: var(--shadow-sm);
  transition: transform .24s cubic-bezier(.2, .8, .2, 1);
}

.backup-tab-indicator--retention {
  transform: translateX(100%);
}

.backup-tab-indicator--executions {
  transform: translateX(200%);
}

.backup-tabs button {
  position: relative;
  z-index: 1;
  display: flex;
  min-width: 0;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 10px 12px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.backup-tabs button[aria-selected="true"] {
  color: var(--primary-color);
  font-weight: 700;
}

.backup-tabs button span {
  min-width: 20px;
  padding: 2px 6px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--primary-color) 10%, transparent);
  color: inherit;
  font-size: 10px;
  line-height: 1.2;
  text-align: center;
}

.backup-tabs button:focus-visible {
  outline: 2px solid var(--primary-color);
  outline-offset: -2px;
}

.backup-tab-panel {
  display: grid;
  align-content: start;
  gap: 14px;
  min-width: 0;
  min-height: 520px;
}

.backup-tab-panel:focus-visible {
  border-radius: 12px;
  outline: 2px solid color-mix(in srgb, var(--primary-color) 55%, transparent);
  outline-offset: 3px;
}

.backup-list-frame {
  overflow: hidden;
  border: 1px solid var(--border-color);
}

.backup-list-scroll {
  overflow-x: auto;
}

.backup-data-table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
}

.backup-task-table {
  min-width: 760px;
}

.backup-execution-table {
  min-width: 1240px;
}

.backup-data-table th,
.backup-data-table td {
  padding: 13px 15px;
  border-bottom: 1px solid var(--border-color);
  vertical-align: middle;
}

.backup-data-table thead th {
  background: color-mix(in srgb, var(--bg-secondary) 48%, transparent);
  color: var(--text-secondary);
  font-size: 10px;
  font-weight: 700;
  white-space: nowrap;
}

.backup-data-table tbody tr:last-child th,
.backup-data-table tbody tr:last-child td {
  border-bottom: 0;
}

.backup-data-table tbody tr:hover {
  background: color-mix(in srgb, var(--primary-color) 4%, transparent);
}

.backup-data-table tbody th {
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 700;
}

.backup-data-table tbody td {
  color: var(--text-secondary);
  font-size: 11px;
}

.task-name-cell {
  min-width: 150px;
}

.task-content-cell {
  min-width: 170px;
}

.task-schedule-cell {
  min-width: 190px;
}

.task-schedule-cell strong,
.task-schedule-cell small,
.execution-details-cell small {
  display: block;
}

.task-schedule-cell strong {
  color: var(--text-primary);
  font-size: 11px;
}

.execution-summary-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.execution-summary-heading > strong {
  display: -webkit-box;
  min-width: 0;
  overflow: hidden;
  color: var(--text-primary);
  font-size: 11px;
  line-height: 1.4;
  overflow-wrap: anywhere;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.execution-progress-heading {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 4px;
  color: var(--text-primary);
  font-size: 10px;
  font-weight: 700;
}

.execution-progress-track {
  height: 4px;
  margin-top: 3px;
  overflow: hidden;
  border-radius: 999px;
  background: color-mix(in srgb, var(--text-secondary) 16%, transparent);
}

.execution-progress-track > span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--primary-color);
  transition: width 250ms ease;
}

.execution-progress-track.is-indeterminate > span {
  width: 38% !important;
  animation: backup-progress-slide 1.2s ease-in-out infinite alternate;
}

.backup-execution-delete {
  color: #fff;
  background: #b91c1c;
  border-color: #b91c1c;
}

.backup-execution-delete:not(:disabled):hover {
  color: #fff;
  background: #991b1b;
  border-color: #991b1b;
}

.backup-execution-delete:focus-visible {
  outline: 3px solid #ef4444;
  outline-offset: 2px;
}

.backup-execution-delete:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.execution-detail-button {
  flex: 0 0 auto;
  padding: 3px 8px;
  font-size: 10px;
}

.execution-detail-progress-track {
  max-width: 220px;
}

.execution-detail-content {
  display: grid;
  gap: 18px;
}

.execution-detail-summary {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 7px 14px;
  padding: 15px 16px;
  border: 1px solid color-mix(in srgb, var(--primary-color) 20%, var(--border-color));
  border-radius: 14px;
  background: color-mix(in srgb, var(--primary-color) 5%, var(--surface-card));
}

.execution-detail-summary .backup-section-kicker {
  grid-column: 1 / -1;
}

.execution-detail-summary > strong {
  min-width: 0;
  overflow-wrap: anywhere;
  color: var(--text-primary);
  font-size: 15px;
}

.execution-detail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1px;
  margin: 0;
  overflow: hidden;
  border: 1px solid var(--border-color);
  border-radius: 14px;
  background: var(--border-color);
}

.execution-detail-grid > div {
  min-width: 0;
  padding: 13px 15px;
  background: var(--surface-card);
}

.execution-detail-grid dt {
  margin-bottom: 6px;
  color: var(--text-secondary);
  font-size: 10px;
  font-weight: 700;
}

.execution-detail-grid dd {
  margin: 0;
  color: var(--text-primary);
  font-size: 12px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.execution-detail-grid .execution-detail-wide {
  grid-column: 1 / -1;
}

.execution-detail-pre {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.execution-detail-pre.is-error {
  color: var(--danger, #cf3f46);
}

@keyframes backup-progress-slide {
  from { transform: translateX(0); }
  to { transform: translateX(160%); }
}

@media (prefers-reduced-motion: reduce) {
  .execution-progress-track > span {
    transition: none;
  }

  .execution-progress-track.is-indeterminate > span {
    animation: none;
    width: 65% !important;
  }
}

.task-schedule-cell small,
.execution-details-cell small {
  margin-top: 4px;
  color: var(--text-secondary);
  font-size: 10px;
  line-height: 1.5;
  white-space: pre-line;
}

.execution-time-cell {
  min-width: 145px;
  white-space: nowrap;
}

.execution-task-cell {
  min-width: 135px;
}

.execution-details-cell {
  min-width: 245px;
  max-width: 350px;
}

.backup-execution-table th,
.backup-execution-table td {
  padding-top: 9px;
  padding-bottom: 9px;
}

.execution-details-cell code,
.execution-path-cell code {
  display: block;
  margin-top: 5px;
  color: var(--text-secondary);
  font-family: var(--font-mono, monospace);
  font-size: 9px;
  overflow-wrap: anywhere;
  white-space: normal;
}

.execution-path-cell {
  min-width: 180px;
}

.backup-task-state {
  border-radius: 999px;
  padding: 4px 8px;
  font-size: 10px;
  font-weight: 700;
}

.backup-task-state.is-on {
  color: var(--success);
  background: color-mix(in srgb, var(--success) 12%, transparent);
}

.backup-task-state.is-off {
  color: var(--text-secondary);
  background: color-mix(in srgb, var(--text-secondary) 10%, transparent);
}

.backup-task-actions {
  display: flex;
  gap: 7px;
  flex-wrap: wrap;
}

.backup-task-actions .btn {
  padding: 7px 10px;
  font-size: 11px;
}

.backup-retention-heading {
  margin-top: 3px;
}

.backup-retention {
  display: grid;
  gap: 16px;
  padding: 18px;
  border: 1px solid var(--border-color);
}

.backup-retention-fields {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: start;
  gap: 12px 22px;
}

.backup-retention-field {
  display: grid;
  grid-template-rows: minmax(30px, auto) auto;
  align-content: start;
  gap: 7px;
  color: var(--text-secondary);
  font-size: 11px;
}

.backup-retention-field > span {
  align-self: end;
}

.backup-retention-weekly-note {
  grid-column: 1 / -1;
  margin: 0;
  color: var(--text-secondary);
  font-size: 11px;
  line-height: 1.5;
}

.backup-retention-field > div {
  display: flex;
  align-items: center;
  gap: 8px;
}

.backup-retention-field input {
  width: 100px;
  padding: 8px 10px;
  border: 1px solid var(--border-color);
  border-radius: 9px;
  background: var(--surface-card);
  color: var(--text-primary);
  font: inherit;
}

.backup-retention-field input:focus-visible {
  outline: 2px solid color-mix(in srgb, var(--primary-color) 55%, transparent);
  outline-offset: 1px;
}

.backup-retention-note {
  margin: 0;
  color: var(--text-secondary);
  font-size: 11px;
  line-height: 1.6;
}

.backup-history-note {
  color: var(--text-secondary);
  font-size: 11px;
}

.history-status {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  font-weight: 700;
}

.history-status span {
  display: grid;
  width: 22px;
  height: 22px;
  place-items: center;
  border-radius: 50%;
  font-size: 12px;
}

.status-running {
  color: var(--primary-color);
}

.status-queued {
  color: var(--text-secondary);
}

.status-deleted {
  color: var(--text-secondary);
}

.status-deleted span {
  background: color-mix(in srgb, var(--text-secondary) 12%, transparent);
}

.execution-deletion-reason {
  display: block;
  min-width: 180px;
  max-width: 280px;
  margin-top: 6px;
  color: var(--text-secondary);
  font-size: 10px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.status-queued span {
  background: color-mix(in srgb, var(--text-secondary) 12%, transparent);
}

.status-running span {
  animation: spin 1.5s linear infinite;
}

.status-running span,
.status-success span {
  background: color-mix(in srgb, var(--success) 13%, transparent);
}

.status-success {
  color: var(--success);
}

.status-failed {
  color: var(--danger);
}

.status-failed span {
  background: color-mix(in srgb, var(--danger) 13%, transparent);
}

.backup-empty {
  display: grid;
  min-height: 118px;
  place-content: center;
  justify-items: center;
  gap: 7px;
  padding: 24px;
  color: var(--text-secondary);
  text-align: center;
}

.backup-empty strong {
  color: var(--text-primary);
  font-size: 13px;
}

.backup-empty p {
  margin: 0 0 5px;
  font-size: 11px;
}

.backup-empty-mark {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  border: 1px dashed var(--border-color);
  border-radius: 9px;
  color: var(--primary-color);
  font-size: 18px;
}

.backup-form {
  display: grid;
  gap: 19px;
}

.backup-field {
  display: grid;
  gap: 7px;
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 700;
}

.backup-field small {
  color: var(--text-secondary);
  font-size: 10px;
  font-weight: 400;
  line-height: 1.6;
}

.backup-content-options {
  display: grid;
  gap: 8px;
  margin: 0;
  padding: 12px;
  border: 1px solid var(--border-color);
  border-radius: 12px;
}

.backup-content-options legend {
  padding: 0 5px;
  font-size: 12px;
  font-weight: 700;
}

.backup-check-option {
  display: flex;
  align-items: start;
  gap: 10px;
  padding: 9px;
  border-radius: 9px;
  background: color-mix(in srgb, var(--bg-secondary) 42%, transparent);
  cursor: pointer;
}

.backup-check-option input,
.backup-inline-check input {
  margin-top: 2px;
  accent-color: var(--primary-color);
}

.backup-check-option strong,
.backup-check-option small {
  display: block;
}

.backup-check-option strong {
  font-size: 11px;
}

.backup-check-option small {
  margin-top: 3px;
  color: var(--text-secondary);
  font-size: 10px;
}

.backup-schedule-options {
  display: grid;
  gap: 12px;
}

.backup-inline-check {
  display: flex;
  gap: 8px;
  align-items: center;
  font-size: 11px;
}

.backup-form-path {
  margin: 0;
  color: var(--text-secondary);
  font-size: 10px;
  overflow-wrap: anywhere;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

@media (max-width: 768px), (max-width: 1024px) and (max-height: 500px) and (pointer: coarse) {
  .backup-hero {
    grid-template-columns: 1fr;
  }

  .backup-tab-panel {
    min-height: 0;
  }

  .backup-list-frame {
    border: 0;
    background: transparent;
    box-shadow: none;
  }

  .backup-data-table,
  .backup-data-table tbody {
    display: block;
    width: 100%;
    min-width: 0;
  }

  .backup-data-table thead {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    overflow: hidden;
    clip-path: inset(50%);
  }

  .backup-data-table tr {
    display: block;
    margin-bottom: 12px;
    padding: 12px;
    border: 1px solid var(--border-color);
    border-radius: 16px;
    background: var(--surface-card);
  }

  .backup-data-table th,
  .backup-data-table td {
    display: block;
    width: 100%;
    min-width: 0;
    max-width: none;
    padding: 8px 2px;
    border: 0;
    white-space: normal;
    overflow-wrap: anywhere;
  }

  .backup-data-table [data-label]::before {
    display: block;
    margin-bottom: 5px;
    color: var(--text-secondary);
    content: attr(data-label);
    font-size: 11px;
    font-weight: 500;
  }

  .backup-task-actions {
    flex-wrap: wrap;
    gap: 8px;
  }

  .execution-deletion-reason {
    min-width: 0;
    max-width: none;
  }

  .execution-detail-grid {
    grid-template-columns: 1fr;
  }

  .execution-detail-grid .execution-detail-wide {
    grid-column: auto;
  }

  .backup-hero-actions {
    justify-content: flex-start;
  }

  .backup-path strong {
    margin-left: 0;
  }
}

@media (max-width: 640px) {
  .backup-retention-fields {
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
  }

  .backup-retention-field {
    grid-template-rows: auto auto;
  }
}

@media (prefers-reduced-motion: reduce) {
  .backup-tab-indicator {
    transition: none;
  }

  .status-running span {
    animation: none;
  }
}

.execution-duration-cell {
  min-width: 110px;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
</style>
