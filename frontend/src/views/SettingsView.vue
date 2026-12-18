<template>
  <div class="settings-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div>
        <h1 class="page-title">系统设置</h1>
        <p class="page-subtitle">{{ activeGroup.label }} / {{ activeMenuLabel }}</p>
      </div>
    </div>

    <div class="settings-layout">
      <nav class="settings-mobile-nav" aria-label="设置导航">
        <div class="settings-segment-scroll">
          <div class="settings-segment" aria-label="设置分组">
            <span
              class="settings-segment-slider"
              :style="{ transform: `translateX(${activeGroupIndex * 100}%)` }"
              aria-hidden="true"
            ></span>
            <button
              v-for="group in tabGroups"
              :key="group.label"
              type="button"
              :aria-pressed="group.label === activeGroup.label"
              @click="selectTab(group.items[0].key)"
              @keydown="handleSegmentKeydown"
            >
              {{ group.label }}
            </button>
          </div>
        </div>
        <div class="settings-segment-scroll">
          <div :key="activeGroup.label" class="settings-segment" aria-label="组内设置菜单">
            <span
              class="settings-segment-slider"
              :style="{ transform: `translateX(${activeMenuIndex * 100}%)` }"
              aria-hidden="true"
            ></span>
            <button
              v-for="tab in activeGroup.items"
              :key="tab.key"
              type="button"
              :aria-pressed="tab.key === activeTab"
              @click="selectTab(tab.key)"
              @keydown="handleSegmentKeydown"
            >
              {{ tab.label }}
            </button>
          </div>
        </div>
      </nav>
      <nav class="settings-nav" aria-label="设置导航">
        <div v-for="group in tabGroups" :key="group.label" class="settings-nav-group">
          <div class="settings-nav-title">{{ group.label }}</div>
          <button
            v-for="tab in group.items"
            :key="tab.key"
            type="button"
            class="settings-nav-item"
            :class="{ active: activeTab === tab.key }"
            :aria-current="activeTab === tab.key ? 'page' : undefined"
            @click="selectTab(tab.key)"
          >
            <span class="settings-nav-icon">{{ tab.icon }}</span>
            <span>{{ tab.label }}</span>
          </button>
        </div>
      </nav>

      <main class="settings-content">

    <!-- 当前用户设置 -->
    <div v-if="activeTab === 'profile'" class="tab-content">
      <CurrentUserSettingsPanel />
    </div>

    <!-- 主题设置 -->
    <div v-show="activeTab === 'theme'" class="tab-content">
      <div class="theme-settings-tabs card glass">
        <el-tabs v-model="themeSettingsTab" stretch>
          <el-tab-pane name="style">
            <template #label>
              <span class="theme-tab-label"><el-icon class="theme-tab-icon"><Monitor /></el-icon>主题样式</span>
            </template>
            <div class="theme-tab-panel style-tab-panel">
              <div class="theme-panel-heading">
                <div><strong>选择网站主题</strong><p>主题决定整体布局、圆角和视觉气质。</p></div>
                <span class="current-theme-pill">当前 · {{ themeStore.currentThemeDef.name }}</span>
              </div>
              <div class="theme-grid">
                <div
                  v-for="theme in themes"
                  :key="theme.id"
                  class="theme-card"
                  :class="{ active: themeStore.currentTheme === theme.id }"
                  @click="handleThemeChange(theme.id)"
                >
                  <div class="theme-preview" :class="`theme-preview-${theme.id}`">
                    <div class="preview-sidebar" :class="`sidebar-${theme.id}`"></div>
                    <div class="preview-content">
                      <div class="preview-header" :class="`header-${theme.id}`"></div>
                      <div class="preview-cards">
                        <div class="preview-card" :class="`card-${theme.id}`"></div>
                        <div class="preview-card" :class="`card-${theme.id}`"></div>
                      </div>
                    </div>
                  </div>
                  <div class="theme-info">
                    <div class="theme-name">
                      <span class="theme-icon">{{ theme.icon }}</span>
                      <span>{{ theme.name }}</span>
                    </div>
                    <div class="theme-desc">{{ theme.description }}</div>
                    <div class="theme-layout">
                      <span class="layout-badge">{{ getLayoutName(theme.layout) }}</span>
                    </div>
                  </div>
                  <div v-if="themeStore.currentTheme === theme.id" class="theme-check">✓</div>
                </div>
              </div>
            </div>
          </el-tab-pane>
          <el-tab-pane name="accent">
            <template #label>
              <span class="theme-tab-label"><el-icon class="theme-tab-icon"><Brush /></el-icon>主题色</span>
            </template>
            <div class="theme-tab-panel"><ThemeColorSettingsPanel /></div>
          </el-tab-pane>
          <el-tab-pane name="background">
            <template #label>
              <span class="theme-tab-label"><el-icon class="theme-tab-icon"><Picture /></el-icon>背景与表面</span>
            </template>
            <div class="theme-tab-panel"><ThemeBackgroundSettingsPanel /></div>
          </el-tab-pane>
          <el-tab-pane v-if="themeStore.currentTheme === 'natural' || themeStore.currentTheme === 'macos26'" name="dock">
            <template #label>
              <span class="theme-tab-label"><el-icon class="theme-tab-icon"><Operation /></el-icon>Dock 设置</span>
            </template>
            <div class="theme-tab-panel"><DockSettingsPanel /></div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>

    <!-- 字体管理 -->
    <div v-show="activeTab === 'fonts'" class="tab-content">
      <FontManagementPanel />
    </div>

    <div v-show="activeTab === 'navigation'" class="tab-content">
      <NavigationMenuSettingsPanel />
    </div>

    <!-- 书籍显示 -->
    <div v-show="activeTab === 'cover-display'" class="tab-content">
      <AudioSegmented
        class="book-display-tabs"
        :model-value="preferencesStore.bookDisplaySettingsTab"
        label="书籍显示设置栏目"
        :options="bookDisplayTabs"
        @update:model-value="preferencesStore.setBookDisplaySettingsTab"
      />
      <section v-show="preferencesStore.bookDisplaySettingsTab === 'name'" aria-label="书名显示设置">
        <BookNameDisplaySettingsPanel />
      </section>
      <section v-show="preferencesStore.bookDisplaySettingsTab === 'cover'" aria-label="封面显示设置">
        <BookCoverDisplaySettingsPanel />
      </section>
      <section v-show="preferencesStore.bookDisplaySettingsTab === 'badges'" aria-label="卡片标签设置">
        <BookCardBadgeSettingsPanel />
      </section>
      <section v-show="preferencesStore.bookDisplaySettingsTab === 'placeholder'" aria-label="无图文字设置">
        <BookCoverPlaceholderSettingsPanel />
      </section>
    </div>

    <!-- 扫描目录 -->
    <div v-show="activeTab === 'directories'" class="tab-content">
      <div class="card glass">
        <div class="card-header">
          <span>📁 书籍扫描目录配置</span>
          <div class="directory-header-actions">
            <button class="btn" @click="showScanHistory = true">
              <span>📋</span>
              <span>扫描记录</span>
            </button>
            <button class="btn btn-primary" @click="showAddDialog = true">
              <span>➕</span>
              <span>添加目录</span>
            </button>
          </div>
        </div>

        <div class="scan-performance-settings">
          <div>
            <div class="form-label">扫描并发线程数</div>
            <div class="form-hint">
              同时处理的书籍文件数量，范围 1–16；NAS 建议设置为 2–4。
            </div>
          </div>
          <div class="scan-thread-control">
            <input
              v-model.number="scanThreadCountDraft"
              type="number"
              min="1"
              max="16"
              step="1"
              class="input scan-thread-input"
            />
            <button
              class="btn btn-primary"
              :disabled="savingScanSettings"
              @click="handleSaveScanSettings"
            >
              {{ savingScanSettings ? '保存中...' : '保存' }}
            </button>
          </div>
        </div>

        <div v-if="loading" class="loading">
          <div class="loading-spinner"></div>
          <p>加载中...</p>
        </div>

        <div v-else-if="directories.length === 0" class="empty">
          <div class="empty-icon">📂</div>
          <p>暂无扫描目录</p>
        </div>

        <div v-else class="directories-list">
          <div v-for="row in directories" :key="row.id" class="directory-item">
            <div class="directory-info">
              <div class="directory-heading">
                <strong>{{ row.alias || row.path }}</strong>
                <button class="btn btn-text" type="button" @click="editDirectoryAlias(row)">
                  {{ row.alias ? '修改别名' : '设置别名' }}
                </button>
              </div>
              <div v-if="row.alias" class="directory-path">{{ row.path }}</div>
              <div class="directory-meta">
                <span class="tag" :class="row.enabled ? 'tag-success' : 'tag-info'">
                  {{ row.enabled ? '启用' : '禁用' }}
                </span>
                <span class="tag" :class="row.libraryVisible !== false ? 'tag-success' : 'tag-info'">
                  {{ row.libraryVisible !== false ? '书库显示' : '书库隐藏' }}
                </span>
                <span class="meta-text">{{ row.bookCount }} 本书</span>
                <span class="meta-text">
                  默认分类：{{ row.defaultCategoryName || '未分类' }}
                </span>
                <span class="meta-text">{{ row.lastScanTime ? formatTime(row.lastScanTime) : '未扫描' }}</span>
              </div>
            </div>
            <div class="directory-actions">
              <el-select
                class="directory-category-select"
                :model-value="row.defaultCategoryId || ''"
                placeholder="新书不分类"
                @change="value => handleDefaultCategoryChange(row, value)"
              >
                <el-option label="新书不分类" value="" />
                <el-option
                  v-for="category in categoryStore.flatTree"
                  :key="category.id"
                  :label="category.path"
                  :value="category.id"
                />
              </el-select>
              <button
                class="btn btn-text"
                :disabled="row._scanning || !row.enabled || row.contentType === 'AUDIO'"
                :title="row.contentType === 'AUDIO' ? '请在有声书导入中探测音频' : '立即扫描电子书'"
                @click="handleScan(row)"
              >
                {{ row._scanning ? `${row._scanProgress?.progress || 0}%` : '扫描电子书' }}
              </button>
              <button
                class="btn btn-text"
                :disabled="row._toggling"
                @click="handleToggle(row)"
              >
                {{ row._toggling ? '处理中...' : row.enabled ? '禁用' : '启用' }}
              </button>
              <button
                class="btn btn-text"
                :disabled="row._visibilityUpdating"
                @click="handleLibraryVisibility(row)"
              >
                {{ row._visibilityUpdating
                  ? '处理中...'
                  : row.libraryVisible !== false ? '书库隐藏' : '书库显示' }}
              </button>
              <button class="btn btn-text btn-danger" @click="handleRemove(row)">删除</button>
            </div>
            <div class="directory-strategy">
              <span class="form-label">定时扫描策略</span>
              <AudioSegmented
                :model-value="row.contentType || 'EBOOK'"
                :label="`目录 ${row.alias || row.path} 的定时扫描策略`"
                :options="scanContentOptions"
                :aria-busy="row._contentTypeUpdating || undefined"
                @update:model-value="value => handleContentTypeChange(row, value)"
              />
              <span v-if="row._contentTypeUpdating" role="status">保存中…</span>
            </div>
            <div
              v-if="row._scanProgress && row._scanProgress.status !== 'IDLE'"
              class="scan-progress-panel"
            >
              <div class="scan-progress-header">
                <span>{{ getScanStatusText(row._scanProgress.status) }}</span>
                <strong>{{ row._scanProgress.progress }}%</strong>
              </div>
              <el-progress
                :percentage="row._scanProgress.progress"
                :stroke-width="8"
                :show-text="false"
                :status="getScanProgressStatus(row._scanProgress.status)"
              />
              <div class="scan-progress-stats">
                <span>总数 {{ row._scanProgress.totalCount }}</span>
                <span>
                  已扫描
                  {{ row._scanProgress.scannedCount }}/{{ row._scanProgress.totalCount }}
                </span>
                <span>新增 {{ row._scanProgress.newBooks || 0 }}</span>
                <span>跳过 {{ row._scanProgress.skippedBooks || 0 }}</span>
                <span>失败 {{ row._scanProgress.failedBooks || 0 }}</span>
              </div>
              <div
                v-if="row._scanning && row._scanProgress.currentFile"
                class="scan-current-file"
              >
                当前：{{ formatScanFile(row._scanProgress.currentFile) }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 随机书籍封面库 -->
    <div v-if="activeTab === 'covers'" class="tab-content">
      <RandomCoverLibraryPanel />
    </div>

    <!-- 阅读背景图片 -->
    <div v-if="activeTab === 'reader-backgrounds'" class="tab-content">
      <ReaderBackgroundManagementPanel />
    </div>

    <!-- 分类管理 -->
    <div v-if="activeTab === 'categories'" class="tab-content">
      <CategoryManagementView />
    </div>

    <!-- 标签管理 -->
    <div v-if="activeTab === 'tags'" class="tab-content">
      <TagManagementView />
    </div>

    <!-- 作者管理 -->
    <div v-if="activeTab === 'authors'" class="tab-content">
      <AuthorManagementView />
    </div>

    <div v-if="isAdmin && activeTab === 'metadata-scraping'" class="tab-content">
      <section class="card glass scraper-settings-card">
        <div class="card-header">
          <div>
            <strong>书籍信息刮削</strong>
            <p class="scraper-settings-description">拖动条目前的手柄调整查询顺序，越靠前优先级越高；点击“保存配置”后对所有账户生效。</p>
          </div>
          <button
            type="button"
            class="btn btn-primary"
            :disabled="loadingScraperSettings || savingScraperSettings || draggedScraperKey !== null || scraperSources.length === 0"
            @click="handleSaveScraperSettings"
          >
            {{ savingScraperSettings ? '保存中…' : '保存配置' }}
          </button>
        </div>

        <p class="scraper-order-announcement" role="status" aria-live="polite">{{ scraperOrderAnnouncement }}</p>
        <div v-if="loadingScraperSettings" class="scraper-settings-message">正在加载刮削配置…</div>
        <div v-else-if="scraperSources.length === 0" class="scraper-settings-message">
          暂无可用的元信息来源。
        </div>
        <div
          v-else
          ref="scraperSourceList"
          class="scraper-source-list"
          @pointermove="moveScraperDrag"
          @pointerup="endScraperDrag"
          @pointercancel="endScraperDrag"
          @lostpointercapture="endScraperDrag"
        >
          <article
            v-for="source in scraperSources"
            :key="source.configKey"
            class="scraper-source-row"
            :class="{ 'is-dragging': draggedScraperKey === source.configKey }"
            :data-scraper-key="source.configKey"
          >
            <div class="scraper-source-identity">
              <button
                type="button"
                class="scraper-drag-handle"
                :disabled="loadingScraperSettings || savingScraperSettings"
                :aria-label="`调整${source.name}顺序，按上下方向键移动`"
                title="拖动调整优先级，也可使用上下方向键"
                @pointerdown="startScraperDrag($event, source.configKey)"
                @keydown.up.prevent="moveScraperByKeyboard(source.configKey, -1)"
                @keydown.down.prevent="moveScraperByKeyboard(source.configKey, 1)"
              >
                <svg width="20" height="24" viewBox="0 0 20 24" fill="currentColor" aria-hidden="true">
                  <circle cx="7" cy="6" r="1.5" />
                  <circle cx="13" cy="6" r="1.5" />
                  <circle cx="7" cy="12" r="1.5" />
                  <circle cx="13" cy="12" r="1.5" />
                  <circle cx="7" cy="18" r="1.5" />
                  <circle cx="13" cy="18" r="1.5" />
                </svg>
              </button>
              <div class="scraper-source-main">
                <div class="scraper-source-heading">
                  <strong>{{ source.name }}</strong>
                  <span v-if="source.needsApiKey" class="scraper-api-status" :class="{ configured: source.hasApiKey }">
                    {{ source.hasApiKey ? 'API Key 已配置' : '需要 API Key' }}
                  </span>
                </div>
                <p>{{ scraperSourceDescription(source.configKey) }}</p>
              </div>
            </div>
            <div class="scraper-source-controls">
              <button type="button" class="btn btn-secondary" @click="openScraperProxy(source)">代理配置</button>
              <button
                class="btn btn-secondary"
                :disabled="trialRunningSource !== null && trialRunningSource !== source.configKey"
                @click="openScraperTrial(source)"
              >
                试刮削
              </button>
              <label class="scraper-enable-control">
                <input v-model="source.enabled" type="checkbox" :aria-label="`启用${source.name}`" />
                <span>启用</span>
              </label>
            </div>
          </article>

          <div v-if="googleScraperSource" class="scraper-api-key-panel">
            <div>
              <strong>Google Books API Key</strong>
              <p>留空会保留已保存的密钥；需要更换时输入新密钥。密钥只会发送到服务端保存。</p>
            </div>
            <div class="scraper-api-key-controls">
              <el-input
                v-model="googleApiKeyDraft"
                type="password"
                show-password
                autocomplete="new-password"
                placeholder="输入新的 API Key"
                :disabled="clearGoogleApiKey"
                aria-label="Google Books API Key"
              />
              <button
                v-if="googleScraperSource.hasApiKey"
                type="button"
                class="btn"
                :class="clearGoogleApiKey ? 'btn-text' : 'btn-danger'"
                @click="toggleClearGoogleApiKey"
              >
                {{ clearGoogleApiKey ? '保留现有密钥' : '清除密钥' }}
              </button>
            </div>
          </div>
        </div>
      </section>
    </div>

    <!-- 系统回收站 -->
    <div v-if="activeTab === 'trash'" class="tab-content">
      <div class="card glass recycle-settings-card">
        <div class="card-header">
          <span>🗑️ 系统回收站</span>
        </div>
        <RecycleBinPanel show-cleanup-settings />
      </div>
    </div>

    <!-- OPDS 与第三方客户端连接 -->
    <div v-show="activeTab === 'connections'" class="tab-content">
      <ConnectionsView embedded />
    </div>

    <!-- 定时任务 -->
    <div v-show="activeTab === 'scheduler'" class="tab-content">
      <div class="card glass scheduler-card">
        <div class="card-header">
          <div class="scheduler-heading">
            <span class="scheduler-heading-icon" aria-hidden="true">⏰</span>
            <div><strong>定时扫描配置</strong><p>按每天固定时间自动检查已启用的书籍目录</p></div>
          </div>
          <span class="scheduler-status" :class="{ active: schedulerConfig.enabled }">
            {{ schedulerConfig.enabled ? '运行中' : '已停用' }}
          </span>
        </div>

        <div class="scheduler-content">
          <div class="scheduler-enable-row">
            <div class="scheduler-setting-copy">
              <strong>每日自动扫描</strong>
              <span>关闭后不会影响手动扫描和现有目录配置</span>
            </div>
            <label class="switch" :class="{ disabled: loadingSchedulerConfig }">
              <input
                v-model="schedulerConfig.enabled"
                type="checkbox"
                :disabled="loadingSchedulerConfig"
                aria-label="启用定时扫描"
              />
              <span class="switch-slider"></span>
            </label>
          </div>

          <div class="scheduler-config-grid" :class="{ disabled: !schedulerConfig.enabled }">
            <div class="scheduler-config-item scheduler-time-item">
              <span class="scheduler-config-icon" aria-hidden="true">◷</span>
              <span class="scheduler-config-copy"><strong>执行时间</strong><small>每天按本地时间运行</small></span>
              <el-time-picker
                v-model="schedulerTime"
                class="scheduler-time-picker"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="选择时间"
                :clearable="false"
                :disabled="!schedulerConfig.enabled || loadingSchedulerConfig"
                aria-label="定时扫描执行时间"
              />
            </div>
            <div class="scheduler-config-item">
              <span class="scheduler-config-icon" aria-hidden="true">⌂</span>
              <span class="scheduler-config-copy"><strong>扫描范围</strong><small>当前账号下所有已启用目录</small></span>
              <span class="scheduler-scope-value">全部目录</span>
            </div>
          </div>

          <div class="scheduler-actions">
            <p class="field-hint">配置保存后立即生效；执行时会跳过已停用的扫描目录。</p>
            <button
              type="button"
              class="btn btn-primary scheduler-save-button"
              :disabled="savingSchedulerConfig || loadingSchedulerConfig"
              @click="handleSaveScheduler"
            >
              <span aria-hidden="true">💾</span>
              <span>{{ savingSchedulerConfig ? '保存中…' : '保存配置' }}</span>
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- 操作日志 -->
    <div v-show="activeTab === 'logs'" class="tab-content">
      <OperationLogPanel />
    </div>

    <div v-if="isAdmin && activeTab === 'ai-models'" class="tab-content">
      <AiModelManagementPanel />
    </div>

    <div v-if="isAdmin && activeTab === 'proxies'" class="tab-content">
      <ProxySettingsPanel scope="system" />
    </div>

    <div v-if="isAdmin && activeTab === 'crawler-settings'" class="tab-content">
      <ProxySettingsPanel scope="crawler" />
      <CrawlerTaskLogManagementPanel />
    </div>

    <div v-if="isAdmin && activeTab === 'crawler-refresh-options'" class="tab-content">
      <CrawlerPollingIntervalSettingsPanel />
    </div>

    <!-- 用户管理（仅管理员） -->
    <div v-if="isAdmin && activeTab === 'users'" class="tab-content">
      <UserManagementPanel />
    </div>

    <!-- 网站设置（仅管理员） -->
    <div v-if="isAdmin && activeTab === 'website'" class="tab-content">
      <WebsiteSettingsPanel />
    </div>

    <div v-if="isAdmin && activeTab === 'backups'" class="tab-content">
      <BackupSettingsPanel />
    </div>

    <div v-if="activeTab === 'guide'" class="tab-content">
      <UserGuidePanel />
    </div>

    <!-- 系统信息 -->
    <div v-show="activeTab === 'info'" class="tab-content">
      <div class="card glass">
        <div class="card-header">
          <span>ℹ️ 系统信息</span>
          <button
            v-if="isAdmin"
            class="btn system-resource-refresh"
            :disabled="resourceLoading"
            @click="loadSystemResources(true)"
          >
            <span :class="{ 'refresh-spinning': resourceLoading }">↻</span>
            <span>{{ resourceLoading ? '采集中...' : '刷新' }}</span>
          </button>
        </div>

        <div class="info-list grouped-list">
          <div class="info-item list-item">
            <span class="info-label">系统版本</span>
            <span class="info-value">{{ systemVersion }}</span>
          </div>
          <div class="info-item list-item">
            <span class="info-label">运行状态</span>
            <span class="info-value">
              <span class="tag tag-success">正常运行</span>
            </span>
          </div>
          <div class="info-item list-item">
            <span class="info-label">数据库状态</span>
            <span class="info-value">
              <span class="tag tag-success">已连接</span>
            </span>
          </div>
          <div class="info-item list-item">
            <span class="info-label">当前运行总时长</span>
            <span class="info-value">{{ formattedUptime }}</span>
          </div>
          <div class="info-item list-item">
            <span class="info-label">最近启动时间</span>
            <span class="info-value">
              {{ systemRuntime?.startedAt ? formatChinaDateTime(systemRuntime.startedAt) : '加载中...' }}
            </span>
          </div>
        </div>

        <section v-if="isAdmin" class="system-resources" aria-label="系统资源占用">
          <div class="system-resources-heading">
            <div>
              <div class="system-resources-title">
                <h2>系统资源</h2>
                <span v-if="systemResources" class="tag" :class="resourceStatusClass">
                  {{ resourceStatusText }}
                </span>
              </div>
              <p>{{ resourceScopeDescription }}</p>
            </div>
            <span class="resource-collected-at">
              最近采集：{{ systemResources?.collectedAt ? formatChinaDateTime(systemResources.collectedAt) : '--' }}
            </span>
          </div>

          <div class="resource-grid">
            <article class="resource-card">
              <div class="resource-card-title"><span>CPU</span><span>{{ formatPercent(systemResources?.cpu.usagePercent) }}</span></div>
              <el-progress
                :percentage="progressPercent(systemResources?.cpu.usagePercent)"
                :show-text="false"
                :color="progressColor(systemResources?.cpu.usagePercent)"
              />
              <p>{{ resourceMetricDescription(systemResources?.cpu, 'CPU 首次采样将在下一次刷新后显示') }}</p>
            </article>
            <article class="resource-card">
              <div class="resource-card-title"><span>内存</span><span>{{ formatPercent(systemResources?.memory.usagePercent) }}</span></div>
              <el-progress
                :percentage="progressPercent(systemResources?.memory.usagePercent)"
                :show-text="false"
                :color="progressColor(systemResources?.memory.usagePercent)"
              />
              <p>{{ formatUsage(systemResources?.memory) }}</p>
            </article>
            <article class="resource-card">
              <div class="resource-card-title"><span>磁盘</span><span>{{ formatPercent(systemResources?.disk.usagePercent) }}</span></div>
              <el-progress
                :percentage="progressPercent(systemResources?.disk.usagePercent)"
                :show-text="false"
                :color="progressColor(systemResources?.disk.usagePercent)"
              />
              <p>{{ formatUsage(systemResources?.disk) }}</p>
            </article>
          </div>

          <div v-if="systemResources?.disks?.length" class="disk-volumes">
            <span v-for="volume in systemResources.disks" :key="volume.label">
              {{ volume.label }}：{{ formatBytes(volume.usedBytes) }} / {{ formatBytes(volume.totalBytes) }}
            </span>
          </div>
        </section>
      </div>
    </div>
      </main>
    </div>

    <!-- 添加目录对话框 -->
    <Teleport to="body">
      <Transition name="fade">
        <div v-if="showAddDialog" class="dialog-overlay" @click.self="closeAddDialog">
          <div class="dialog scan-directory-dialog">
            <div class="dialog-header">
              <span>📂 添加扫描目录</span>
              <button class="dialog-close" aria-label="关闭" @click="closeAddDialog">✕</button>
            </div>

            <div class="dialog-body">
              <DirectoryBrowser @select="handleDirectorySelect">
                <div class="scan-strategy-field">
                  <label class="form-label" for="new-directory-alias">目录别名（可选）</label>
                  <input
                    id="new-directory-alias"
                    v-model="newDir.alias"
                    class="input"
                    maxlength="60"
                    placeholder="例如：家庭书房，留空显示路径"
                  />
                </div>
                <div class="scan-strategy-field">
                  <label class="form-label">定时扫描策略</label>
                  <AudioSegmented
                    v-model="selectedContentType"
                    label="新目录的定时扫描策略"
                    :options="scanContentOptions"
                    compact
                  />
                  <p class="field-hint">有声书定时探测后生成预览，确认后入库。</p>
                </div>
                <div class="form-group default-category-field">
                  <label class="form-label">新书默认分类</label>
                  <el-select
                    v-model="selectedDefaultCategoryId"
                    class="default-category-select"
                    placeholder="暂不分类"
                  >
                    <el-option label="暂不分类" value="" />
                    <el-option
                      v-for="category in categoryStore.flatTree"
                      :key="category.id"
                      :label="category.path"
                      :value="String(category.id)"
                    />
                  </el-select>
                  <p class="field-hint">只影响之后新扫描入库的书，不覆盖已有书籍分类。</p>
                </div>
              </DirectoryBrowser>
            </div>

            <div class="dialog-footer">
              <button class="btn" @click="closeAddDialog">取消</button>
              <button
                class="btn btn-primary"
                @click="handleAddDirectory"
                :disabled="adding || !selectedPath"
              >
                <span v-if="adding" class="loading-spinner-small"></span>
                <span>{{ adding ? '添加中...' : '添加目录' }}</span>
              </button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>

    <el-dialog
      v-model="aliasDialogVisible"
      title="扫描目录别名"
      width="min(440px, 94vw)"
      append-to-body
      :show-close="!savingAlias"
      :close-on-click-modal="false"
      :close-on-press-escape="!savingAlias"
    >
      <div class="directory-path">{{ aliasTarget?.path }}</div>
      <el-input
        v-model="aliasDraft"
        aria-label="目录别名"
        placeholder="留空恢复显示原路径"
        maxlength="60"
        show-word-limit
        clearable
        :disabled="savingAlias"
        @keyup.enter="saveDirectoryAlias"
      />
      <p class="field-hint">别名只用于显示，清空后保存可恢复显示原路径。</p>
      <template #footer>
        <el-button :disabled="savingAlias" @click="aliasDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingAlias" @click="saveDirectoryAlias">
          保存
        </el-button>
      </template>
    </el-dialog>

    <ScanHistoryDialog
      :visible="showScanHistory"
      :directories="directories"
      @close="showScanHistory = false"
    />
    <ScraperProxyDialog v-model="proxyVisible" :source="proxySource" />
    <ScraperTrialDialog
      v-model="trialVisible"
      :source="trialSource"
      @running="trialRunningSource = $event ? trialSource?.configKey || null : null"
    />
  </div>
</template>

<script setup lang="ts">
import NavigationMenuSettingsPanel from '@/components/NavigationMenuSettingsPanel.vue'
import AudioSegmented from '@/components/audio/AudioSegmented.vue'
import BookCoverPlaceholderSettingsPanel from '@/components/BookCoverPlaceholderSettingsPanel.vue'
import BookCardBadgeSettingsPanel from '@/components/BookCardBadgeSettingsPanel.vue'
import { ref, reactive, onMounted, onUnmounted, computed, watch, defineAsyncComponent, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Brush, Monitor, Operation, Picture } from '@element-plus/icons-vue'
import { message, confirm } from '@/utils/message'
import { formatChinaDateTime } from '@/utils/dateTime'
import api from '@/utils/api'
import ScraperTrialDialog from '@/components/ScraperTrialDialog.vue'
import ScraperProxyDialog from '@/components/ScraperProxyDialog.vue'
import DirectoryBrowser from '@/components/DirectoryBrowser.vue'
import ScanHistoryDialog from '@/components/ScanHistoryDialog.vue'
import ConnectionsView from '@/views/ConnectionsView.vue'
import FontManagementPanel from '@/components/FontManagementPanel.vue'
import OperationLogPanel from '@/components/OperationLogPanel.vue'
import UserManagementPanel from '@/components/UserManagementPanel.vue'
import CurrentUserSettingsPanel from '@/components/CurrentUserSettingsPanel.vue'
import WebsiteSettingsPanel from '@/components/WebsiteSettingsPanel.vue'
import BackupSettingsPanel from '@/components/BackupSettingsPanel.vue'
import DockSettingsPanel from '@/components/DockSettingsPanel.vue'
import ThemeColorSettingsPanel from '@/components/ThemeColorSettingsPanel.vue'
import ThemeBackgroundSettingsPanel from '@/components/ThemeBackgroundSettingsPanel.vue'
import BookNameDisplaySettingsPanel from '@/components/BookNameDisplaySettingsPanel.vue'
import BookCoverDisplaySettingsPanel from '@/components/BookCoverDisplaySettingsPanel.vue'
import RecycleBinPanel from '@/components/RecycleBinPanel.vue'
import RandomCoverLibraryPanel from '@/components/RandomCoverLibraryPanel.vue'
import ReaderBackgroundManagementPanel from '@/components/ReaderBackgroundManagementPanel.vue'
import AiModelManagementPanel from '@/components/AiModelManagementPanel.vue'
import ProxySettingsPanel from '@/components/ProxySettingsPanel.vue'
import CrawlerTaskLogManagementPanel from '@/components/CrawlerTaskLogManagementPanel.vue'
import CrawlerPollingIntervalSettingsPanel from '@/components/CrawlerPollingIntervalSettingsPanel.vue'
import { useThemeStore } from '@/stores/theme'
import { usePreferencesStore } from '@/stores/preferences'
import { useCategoryStore } from '@/stores/category'
import { useUserStore } from '@/stores/user'
import { getScraperStatus, updateScraperConfig, type ScraperStatus } from '@/utils/config'
import { THEMES, type ThemeId } from '@/types/theme'
import packageMetadata from '../../package.json'

const CategoryManagementView = defineAsyncComponent(
  () => import('@/views/CategoryManagementView.vue'),
)
const TagManagementView = defineAsyncComponent(
  () => import('@/views/TagManagementView.vue'),
)
const AuthorManagementView = defineAsyncComponent(
  () => import('@/views/AuthorManagementView.vue'),
)

const themeStore = useThemeStore()
const route = useRoute()
const router = useRouter()
const preferencesStore = usePreferencesStore()
const categoryStore = useCategoryStore()
const userStore = useUserStore()
const themes = THEMES
const UserGuidePanel = defineAsyncComponent(() => import('@/components/UserGuidePanel.vue'))
const systemVersion = packageMetadata.version

interface SystemRuntime {
  startedAt: string
  uptimeMillis: number
}

type ResourceStatus = 'AVAILABLE' | 'PARTIAL' | 'UNAVAILABLE'
type ResourceScope = 'CONTAINER' | 'HOST' | 'UNKNOWN'

interface ResourceMetric {
  usagePercent: number | null
  usedBytes: number | null
  totalBytes: number | null
  status: ResourceStatus
}

interface SystemResources {
  scope: ResourceScope
  status: ResourceStatus
  collectedAt: string
  cpu: ResourceMetric
  memory: ResourceMetric
  disk: ResourceMetric
  disks: Array<{
    label: string
    usedBytes: number | null
    totalBytes: number | null
    status: ResourceStatus
  }>
}

const systemRuntime = ref<SystemRuntime | null>(null)
const runtimeLoadedAt = ref(0)
const runtimeClock = ref(Date.now())
let runtimeClockTimer: ReturnType<typeof setInterval> | null = null
const systemResources = ref<SystemResources | null>(null)
const resourceLoading = ref(false)
let resourceRefreshTimer: ReturnType<typeof setInterval> | null = null
let resourceRequest: Promise<void> | null = null
let resourceErrorShown = false

const formatDuration = (milliseconds: number) => {
  const totalSeconds = Math.max(0, Math.floor(milliseconds / 1000))
  const totalDays = Math.floor(totalSeconds / 86400)
  const years = Math.floor(totalDays / 365)
  const remainingAfterYears = totalDays % 365
  const months = Math.floor(remainingAfterYears / 30)
  const days = remainingAfterYears % 30
  const hours = Math.floor((totalSeconds % 86400) / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  return `${years}年 ${months}月 ${days}日 ${hours}时 ${minutes}分 ${seconds}秒`
}

const formattedUptime = computed(() => {
  if (!systemRuntime.value) return '加载中...'
  const elapsedAfterLoad = runtimeClock.value - runtimeLoadedAt.value
  return formatDuration(systemRuntime.value.uptimeMillis + elapsedAfterLoad)
})

const loadSystemRuntime = async () => {
  try {
    const { data } = await api.get<SystemRuntime>('/api/system/runtime')
    systemRuntime.value = data
    runtimeLoadedAt.value = Date.now()
    runtimeClock.value = runtimeLoadedAt.value
  } catch (error: any) {
    message.error(error.response?.data?.message || '系统运行信息加载失败')
  }
}

const loadSystemResources = async (manual = false) => {
  if (!isAdmin.value || resourceRequest) return resourceRequest
  resourceLoading.value = true
  resourceRequest = api.get<SystemResources>('/api/system/resources')
    .then(({ data }) => {
      systemResources.value = data
      resourceErrorShown = false
    })
    .catch((error: any) => {
      if (manual || !resourceErrorShown) {
        message.error(error.response?.data?.message || '系统资源信息加载失败')
        resourceErrorShown = true
      }
    })
    .finally(() => {
      resourceLoading.value = false
      resourceRequest = null
    })
  return resourceRequest
}

const formatBytes = (value: number | null | undefined) => {
  if (value === null || value === undefined || !Number.isFinite(value)) return '--'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  let amount = Math.max(0, value)
  let unit = 0
  while (amount >= 1024 && unit < units.length - 1) {
    amount /= 1024
    unit += 1
  }
  return `${amount >= 10 || unit === 0 ? amount.toFixed(0) : amount.toFixed(1)} ${units[unit]}`
}

const formatPercent = (value: number | null | undefined) =>
  value === null || value === undefined || !Number.isFinite(value) ? '--' : `${value.toFixed(1)}%`

const progressPercent = (value: number | null | undefined) =>
  value === null || value === undefined || !Number.isFinite(value) ? 0 : Math.min(100, Math.max(0, value))

const progressColor = (value: number | null | undefined) => {
  if (value === null || value === undefined) return 'var(--border-color)'
  if (value >= 90) return 'var(--danger)'
  if (value >= 75) return 'var(--warning)'
  return 'var(--success)'
}

const formatUsage = (metric: ResourceMetric | undefined) =>
  metric?.usedBytes === null || metric?.usedBytes === undefined || metric?.totalBytes === null || metric?.totalBytes === undefined
    ? '--'
    : `${formatBytes(metric.usedBytes)} / ${formatBytes(metric.totalBytes)}`

const resourceMetricDescription = (metric: ResourceMetric | undefined, emptyText: string) =>
  metric?.usagePercent === null || metric?.usagePercent === undefined ? emptyText : '当前 CPU 使用率'

const resourceScopeDescription = computed(() => {
  switch (systemResources.value?.scope) {
    case 'CONTAINER': return '容器范围：CPU 与内存优先按本容器 cgroup 限额统计，已用内存不含可回收文件缓存。'
    case 'HOST': return '宿主机范围：显示应用可见的系统资源，已用内存按系统可用量计算。'
    default: return '可见范围未知：显示应用当前可读取的资源信息。'
  }
})

const resourceStatusText = computed(() => {
  switch (systemResources.value?.status) {
    case 'AVAILABLE': return '指标正常'
    case 'PARTIAL': return '部分指标不可用'
    case 'UNAVAILABLE': return '指标不可用'
    default: return '等待采集'
  }
})

const resourceStatusClass = computed(() =>
  systemResources.value?.status === 'AVAILABLE' ? 'tag-success' : 'tag-info'
)

const refreshResourcesWhenVisible = () => {
  if (activeTab.value === 'info' && document.visibilityState === 'visible') {
    void loadSystemResources()
  }
}

const updateResourceRefreshTimer = () => {
  if (resourceRefreshTimer) {
    clearInterval(resourceRefreshTimer)
    resourceRefreshTimer = null
  }
  if (isAdmin.value && activeTab.value === 'info') {
    resourceRefreshTimer = setInterval(refreshResourcesWhenVisible, 10_000)
  }
}

const isAdmin = computed(() => userStore.userInfo?.role === 'ADMIN')
const tabGroups = computed(() => [
  {
    label: '个人与外观',
    items: [
      { key: 'profile', label: '个人设置', icon: '👤' },
      { key: 'theme', label: '主题与界面', icon: '🎨' },
      { key: 'navigation', label: '导航菜单', icon: '↕️' },
      { key: 'cover-display', label: '书籍显示', icon: '🖼️' },
    ],
  },
  {
    label: '阅读资源',
    items: [
      { key: 'fonts', label: '字体管理', icon: '🔤' },
      { key: 'reader-backgrounds', label: '阅读背景', icon: '🌄' },
      { key: 'covers', label: '书籍封面库', icon: '🖼️' },
    ],
  },
  {
    label: '书库管理',
    items: [
      { key: 'directories', label: '扫描目录', icon: '📂' },
      { key: 'scheduler', label: '定时扫描', icon: '⏰' },
      { key: 'categories', label: '分类管理', icon: '🗂️' },
      { key: 'tags', label: '标签管理', icon: '🏷️' },
      { key: 'authors', label: '作者管理', icon: '✍️' },
      { key: 'trash', label: '回收站', icon: '🗑️' },
    ],
  },
  {
    label: '采集与连接',
    items: [
      ...(isAdmin.value ? [
        { key: 'metadata-scraping', label: '书籍信息刮削', icon: '📚' },
        { key: 'crawler-settings', label: '爬虫设置', icon: '🕷️' },
        { key: 'crawler-refresh-options', label: '采集页刷新选项', icon: '⟳' },
      ] : []),
      { key: 'connections', label: 'OPDS 连接', icon: '🔗' },
      ...(isAdmin.value ? [{ key: 'proxies', label: '系统代理', icon: '⇄' }] : []),
      ...(isAdmin.value ? [{ key: 'ai-models', label: 'AI 模型', icon: '◎' }] : []),
    ],
  },
  {
    label: '系统管理',
    items: [
      ...(isAdmin.value ? [
        { key: 'website', label: '网站设置', icon: '🌐' },
        { key: 'users', label: '用户管理', icon: '👥' },
        { key: 'backups', label: '数据备份', icon: '💾' },
      ] : []),
      { key: 'logs', label: '操作日志', icon: '📋' },
      { key: 'guide', label: '使用说明', icon: '📖' },
      { key: 'info', label: '系统信息', icon: 'ℹ️' },
    ],
  },
].filter(group => group.items.length > 0))
const tabs = computed(() => tabGroups.value.flatMap(group => group.items))

const getLayoutName = (layout: string) => {
  const names: Record<string, string> = {
    sidebar: '侧边栏',
    topbar: '顶部栏',
    dock: '底部 Dock'
  }
  return names[layout] || layout
}

type ThemeSettingsTab = 'style' | 'accent' | 'background' | 'dock'
const bookDisplayTabs = [
  { value: 'name', label: '书名显示' },
  { value: 'cover', label: '封面显示' },
  { value: 'badges', label: '卡片标签' },
  { value: 'placeholder', label: '无图文字' },
]
const themeSettingsTab = ref<ThemeSettingsTab>('style')

watch(() => themeStore.currentTheme, theme => {
  if (theme !== 'natural' && theme !== 'macos26' && themeSettingsTab.value === 'dock') {
    themeSettingsTab.value = 'style'
  }
})

const handleThemeChange = (id: ThemeId) => {
  preferencesStore.setTheme(id)
  message.success(`已切换到「${themes.find(t => t.id === id)?.name}」主题`)
}

const tabKeys = computed(() => new Set(tabs.value.map(tab => tab.key)))
const activeTab = ref('profile')
const activeGroupIndex = computed(() => Math.max(0,
  tabGroups.value.findIndex(group => group.items.some(tab => tab.key === activeTab.value))
))
const activeGroup = computed(() => tabGroups.value[activeGroupIndex.value])
const activeMenuIndex = computed(() => Math.max(0,
  activeGroup.value.items.findIndex(tab => tab.key === activeTab.value)
))
const activeMenuLabel = computed(() => activeGroup.value.items[activeMenuIndex.value].label)

const handleSegmentKeydown = (event: KeyboardEvent) => {
  if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return
  const current = event.currentTarget as HTMLButtonElement
  const buttons = Array.from(current.parentElement!.querySelectorAll('button'))
  const index = buttons.indexOf(current)
  const nextIndex = event.key === 'Home' ? 0
    : event.key === 'End' ? buttons.length - 1
    : (index + (event.key === 'ArrowRight' ? 1 : -1) + buttons.length) % buttons.length
  event.preventDefault()
  buttons[nextIndex].click()
  buttons[nextIndex].focus()
  buttons[nextIndex].scrollIntoView({ block: 'nearest', inline: 'nearest' })
}

const syncActiveTab = (tab: unknown) => {
  activeTab.value =
    typeof tab === 'string' && tabKeys.value.has(tab) ? tab : 'profile'
}

const selectTab = (tab: string) => {
  if (!tabKeys.value.has(tab)) return
  activeTab.value = tab
  void router.replace({
    query: {
      ...route.query,
      tab: tab === 'profile' ? undefined : tab,
    },
  })
}

watch(
  [() => route.query.tab, isAdmin],
  ([tab]) => syncActiveTab(tab)
)
watch([activeTab, isAdmin], ([tab, admin]) => {
  updateResourceRefreshTimer()
  if (tab === 'info' && admin) void loadSystemResources()
})
const loading = ref(false)
const adding = ref(false)
const showAddDialog = ref(false)
const showScanHistory = ref(false)
const directories = ref<any[]>([])
const scanThreadCountDraft = ref(preferencesStore.scanThreadCount)
const savingScanSettings = ref(false)
const scanPollTimers = new Map<number, ReturnType<typeof setTimeout>>()

const newDir = reactive({ path: '', alias: '' })
type AliasTarget = { id: number, path: string, alias?: string | null }
const aliasTarget = ref<AliasTarget>()
const aliasDraft = ref('')
const aliasDialogVisible = ref(false)
const savingAlias = ref(false)
const selectedPath = ref('')
const selectedDefaultCategoryId = ref('')
const selectedContentType = ref('EBOOK')
const scanContentOptions = [
  { value: 'EBOOK', label: '电子书' },
  { value: 'AUDIO', label: '有声书' },
  { value: 'MIXED', label: '混合' },
]

const schedulerConfig = reactive({
  enabled: true,
  time: '02:00',
})
const loadingSchedulerConfig = ref(false)
const savingSchedulerConfig = ref(false)
const proxyVisible = ref(false)
const proxySource = ref<ScraperStatus | null>(null)
function openScraperProxy(source: ScraperStatus) {
  proxySource.value = source
  proxyVisible.value = true
}
const trialVisible = ref(false)
const trialSource = ref<ScraperStatus | null>(null)
const trialRunningSource = ref<string | null>(null)
function openScraperTrial(source: ScraperStatus) {
  trialSource.value = source
  trialVisible.value = true
}
const scraperSources = ref<ScraperStatus[]>([])
const loadingScraperSettings = ref(false)
const savingScraperSettings = ref(false)
const scraperSourceList = ref<HTMLElement | null>(null)
const draggedScraperKey = ref<string | null>(null)
const scraperOrderAnnouncement = ref('')
let scraperPointerId: number | null = null
let scraperDragStartY = 0
let scraperDragMoved = false

function reorderScraper(key: string, targetIndex: number) {
  if (savingScraperSettings.value || loadingScraperSettings.value) return
  const fromIndex = scraperSources.value.findIndex(source => source.configKey === key)
  if (fromIndex < 0 || targetIndex < 0 || targetIndex >= scraperSources.value.length
      || fromIndex === targetIndex) return
  const [source] = scraperSources.value.splice(fromIndex, 1)
  scraperSources.value.splice(targetIndex, 0, source)
  scraperSources.value.forEach((item, index) => {
    item.priority = index + 1
  })
  scraperOrderAnnouncement.value = `${source.name}已移至第 ${targetIndex + 1} 位，请保存配置`
}

function startScraperDrag(event: PointerEvent, key: string) {
  if (!event.isPrimary || event.button !== 0 || scraperPointerId !== null
      || loadingScraperSettings.value || savingScraperSettings.value) return
  const list = scraperSourceList.value
  if (!list) return
  event.preventDefault()
  const handle = event.currentTarget as HTMLButtonElement
  handle.focus()
  scraperPointerId = event.pointerId
  scraperDragStartY = event.clientY
  scraperDragMoved = false
  draggedScraperKey.value = key
  // Capture on the stable list: reordering its child rows must not lose the pointer.
  list.setPointerCapture(event.pointerId)
}

function moveScraperDrag(event: PointerEvent) {
  if (event.pointerId !== scraperPointerId || !draggedScraperKey.value) return
  if (!scraperDragMoved && Math.abs(event.clientY - scraperDragStartY) < 5) return
  scraperDragMoved = true
  event.preventDefault()
  const row = document.elementFromPoint(event.clientX, event.clientY)
    ?.closest<HTMLElement>('[data-scraper-key]')
  if (!row || !scraperSourceList.value?.contains(row)) return
  const fromIndex = scraperSources.value.findIndex(source => source.configKey === draggedScraperKey.value)
  const targetIndex = scraperSources.value.findIndex(source => source.configKey === row.dataset.scraperKey)
  const bounds = row.getBoundingClientRect()
  const midpoint = bounds.top + bounds.height / 2
  if ((targetIndex > fromIndex && event.clientY < midpoint)
      || (targetIndex < fromIndex && event.clientY > midpoint)) return
  reorderScraper(draggedScraperKey.value, targetIndex)
}

function endScraperDrag(event: PointerEvent) {
  if (event.pointerId !== scraperPointerId) return
  const list = scraperSourceList.value
  scraperPointerId = null
  draggedScraperKey.value = null
  if (list?.hasPointerCapture(event.pointerId)) list.releasePointerCapture(event.pointerId)
}

async function moveScraperByKeyboard(key: string, offset: number) {
  if (scraperPointerId !== null) return
  const index = scraperSources.value.findIndex(source => source.configKey === key)
  reorderScraper(key, index + offset)
  await nextTick()
  const row = Array.from(scraperSourceList.value?.querySelectorAll<HTMLElement>('[data-scraper-key]') || [])
    .find(item => item.dataset.scraperKey === key)
  row?.querySelector<HTMLButtonElement>('.scraper-drag-handle')?.focus()
}

const googleApiKeyDraft = ref('')
const clearGoogleApiKey = ref(false)
const googleScraperSource = computed(() =>
  scraperSources.value.find(source => source.configKey === 'google'),
)

const scraperSourceDescription = (configKey: string) => {
  const descriptions: Record<string, string> = {
    douban: '通过豆瓣查询书籍基本信息。',
    openlibrary: '通过 Open Library 查询书籍元信息。',
    google: '通过 Google Books 查询书籍信息；启用前需要配置 API Key。',
    jd: '通过京东图书查询书籍信息。',
  }
  return descriptions[configKey] || '参与书籍信息自动补全。'
}

const loadScraperSettings = async () => {
  if (!isAdmin.value) return
  loadingScraperSettings.value = true
  try {
    const statuses = await getScraperStatus()
    scraperSources.value = statuses
      .map(source => ({ ...source }))
      .sort((left, right) => left.priority - right.priority || left.name.localeCompare(right.name, 'zh-CN'))
    googleApiKeyDraft.value = ''
    clearGoogleApiKey.value = false
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍信息刮削配置加载失败')
  } finally {
    loadingScraperSettings.value = false
  }
}

const toggleClearGoogleApiKey = () => {
  clearGoogleApiKey.value = !clearGoogleApiKey.value
  if (clearGoogleApiKey.value) googleApiKeyDraft.value = ''
}

const handleSaveScraperSettings = async () => {
  savingScraperSettings.value = true
  try {
    const configs: Record<string, string> = {}
    scraperSources.value.forEach((source, index) => {
      configs[`scraper.${source.configKey}.enabled`] = String(source.enabled)
      configs[`scraper.${source.configKey}.priority`] = String(index + 1)
    })
    if (clearGoogleApiKey.value) {
      configs['scraper.google.api-key'] = ''
    } else if (googleApiKeyDraft.value.trim()) {
      configs['scraper.google.api-key'] = googleApiKeyDraft.value.trim()
    }
    await updateScraperConfig(configs)
    await loadScraperSettings()
    message.success('书籍信息刮削配置已保存')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍信息刮削配置保存失败')
  } finally {
    savingScraperSettings.value = false
  }
}

const schedulerTime = computed({
  get: () => schedulerConfig.time,
  set: (value: string) => {
    schedulerConfig.time = value
  },
})

const loadDirectories = async (showLoading = true) => {
  if (showLoading) loading.value = true
  try {
    const res = await api.get('/api/scan-directories')
    const existingRows = new Map(directories.value.map(row => [row.id, row]))
    directories.value = res.data.map((directory: any) => {
      const existing = existingRows.get(directory.id)
      if (existing) {
        return Object.assign(existing, directory)
      }
      return {
        ...directory,
        _scanning: false,
        _scanProgress: null,
        _scanPollFailures: 0,
      }
    })
  } catch (error) {
    console.error('Failed to load directories:', error)
  } finally {
    if (showLoading) loading.value = false
  }
}

const isScanActive = (status: string) =>
  status === 'PENDING' || status === 'RUNNING'

const stopScanPolling = (directoryId: number) => {
  const timer = scanPollTimers.get(directoryId)
  if (timer) clearTimeout(timer)
  scanPollTimers.delete(directoryId)
}

const scheduleScanPoll = (row: any) => {
  stopScanPolling(row.id)
  scanPollTimers.set(
    row.id,
    setTimeout(() => void pollScanProgress(row), 800)
  )
}

const pollScanProgress = async (row: any) => {
  stopScanPolling(row.id)
  const wasActive = row._scanning
  try {
    const { data } = await api.get(`/api/scan-directories/${row.id}/scan-progress`)
    row._scanProgress = data
    row._scanning = isScanActive(data.status)
    row._scanPollFailures = 0

    if (row._scanning) {
      scheduleScanPoll(row)
      return
    }

    if (wasActive) {
      if (data.status === 'COMPLETED') {
        message.success(
          `扫描完成：共 ${data.totalCount} 本，新增 ${data.newBooks || 0} 本，失败 ${data.failedBooks || 0} 本`
        )
      } else if (data.status === 'FAILED') {
        message.error(data.message || '扫描失败')
      }
      await loadDirectories(false)
    }
  } catch (error) {
    row._scanPollFailures = (row._scanPollFailures || 0) + 1
    if (row._scanning && row._scanPollFailures <= 3) {
      scheduleScanPoll(row)
      return
    }
    row._scanning = false
    message.error('获取扫描进度失败')
  }
}

const restoreScanProgress = async () => {
  await Promise.all(
    directories.value.map(async row => {
      try {
        const { data } = await api.get(
          `/api/scan-directories/${row.id}/scan-progress`
        )
        if (data.status === 'IDLE') return
        row._scanProgress = data
        row._scanning = isScanActive(data.status)
        if (row._scanning) scheduleScanPoll(row)
      } catch (error) {
        console.error(`Failed to restore scan progress for ${row.id}:`, error)
      }
    })
  )
}

const handleSaveScanSettings = async () => {
  const value = Number(scanThreadCountDraft.value)
  if (!Number.isInteger(value) || value < 1 || value > 16) {
    message.warning('扫描线程数必须是 1 到 16 之间的整数')
    return
  }

  savingScanSettings.value = true
  try {
    await api.put('/api/user/preferences', { scanThreadCount: value })
    preferencesStore.setScanThreadCount(value, false)
    message.success('扫描线程数已保存')
  } catch (error: any) {
    message.error(error.response?.data?.message || '扫描线程数保存失败')
  } finally {
    savingScanSettings.value = false
  }
}

const closeAddDialog = () => {
  showAddDialog.value = false
  selectedPath.value = ''
  newDir.path = ''
  newDir.alias = ''
  selectedDefaultCategoryId.value = ''
  selectedContentType.value = 'EBOOK'
}

const handleDirectorySelect = (path: string) => {
  selectedPath.value = path
  newDir.path = path
}

const handleAddDirectory = async () => {
  const pathToAdd = selectedPath.value || newDir.path.trim()
  if (!pathToAdd) {
    message.warning('请选择或输入目录路径')
    return
  }
  adding.value = true
  try {
    await api.post('/api/scan-directories', {
      path: pathToAdd,
      alias: newDir.alias.trim(),
      contentType: selectedContentType.value,
      defaultCategoryId: selectedDefaultCategoryId.value
        ? Number(selectedDefaultCategoryId.value)
        : null,
    })
    message.success('添加成功')
    closeAddDialog()
    await loadDirectories()
  } catch (error: any) {
    message.error(error.response?.data?.message || '添加失败')
  } finally {
    adding.value = false
  }
}

function editDirectoryAlias(row: AliasTarget) {
  aliasTarget.value = row
  aliasDraft.value = row.alias || ''
  aliasDialogVisible.value = true
}

async function saveDirectoryAlias() {
  const row = aliasTarget.value
  if (!row || savingAlias.value) return
  savingAlias.value = true
  try {
    const { data } = await api.put<AliasTarget>(`/api/scan-directories/${row.id}/alias`, {
      alias: aliasDraft.value.trim(),
    })
    row.alias = data.alias ?? null
    aliasDialogVisible.value = false
    message.success(row.alias ? '目录别名已保存' : '已恢复显示原路径')
  } catch (error: any) {
    message.error(error.response?.data?.message || '保存目录别名失败')
  } finally {
    savingAlias.value = false
  }
}

const handleContentTypeChange = async (row: any, value: string) => {
  if (row._contentTypeUpdating || value === (row.contentType || 'EBOOK')) return
  row._contentTypeUpdating = true
  try {
    const { data } = await api.put(`/api/scan-directories/${row.id}/content-type`, {
      contentType: value,
    })
    row.contentType = data.contentType
    message.success('定时扫描策略已更新')
  } catch (error: any) {
    message.error(error.response?.data?.message || '定时扫描策略更新失败')
  } finally {
    row._contentTypeUpdating = false
  }
}

const handleDefaultCategoryChange = async (row: any, value: number | string) => {
  try {
    await api.put(`/api/scan-directories/${row.id}/default-category`, {
      categoryId: value ? Number(value) : null,
    })
    message.success('默认分类已更新')
    await loadDirectories()
  } catch {
    message.error('默认分类更新失败')
  }
}

const handleScan = async (row: any) => {
  stopScanPolling(row.id)
  row._scanning = true
  try {
    const res = await api.post(`/api/scan-directories/${row.id}/scan`)
    row._scanProgress = res.data
    row._scanning = isScanActive(res.data.status)
    if (row._scanning) {
      scheduleScanPoll(row)
    } else if (res.data.status === 'COMPLETED') {
      message.success(
        `扫描完成：共 ${res.data.totalCount} 本，新增 ${res.data.newBooks || 0} 本`
      )
      await loadDirectories(false)
    }
  } catch (error: any) {
    row._scanning = false
    message.error(error.response?.data?.message || '扫描失败')
  }
}

const handleToggle = async (row: any) => {
  row._toggling = true
  try {
    const { data } = await api.put(`/api/scan-directories/${row.id}/toggle`)
    Object.assign(row, data)
    message.success(data.enabled ? '已启用' : '已禁用')
  } catch (error: any) {
    message.error(error.response?.data?.message || '操作失败')
  } finally {
    row._toggling = false
  }
}

const handleLibraryVisibility = async (row: any) => {
  row._visibilityUpdating = true
  const visible = row.libraryVisible === false
  try {
    const { data } = await api.put(`/api/scan-directories/${row.id}/library-visibility`, {
      visible,
    })
    Object.assign(row, data)
    message.success(visible ? '该目录书籍已在书库显示' : '该目录书籍已从书库隐藏')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书库显示状态更新失败')
  } finally {
    row._visibilityUpdating = false
  }
}

const handleRemove = async (row: any) => {
  const name = row.alias ? `${row.alias}（${row.path}）` : row.path
  const result = await confirm(`确定要删除目录 ${name} 吗？`)
  if (result) {
    try {
      stopScanPolling(row.id)
      await api.delete(`/api/scan-directories/${row.id}`)
      message.success('删除成功')
      await loadDirectories()
    } catch (error) {
      message.error('删除失败')
    }
  }
}

const loadSchedulerConfig = async () => {
  loadingSchedulerConfig.value = true
  try {
    const { data } = await api.get('/api/scheduled-scan-settings')
    schedulerConfig.enabled = data.enabled !== false
    schedulerConfig.time = data.time || '02:00'
  } catch (error: any) {
    message.error(error.response?.data?.message || '定时扫描配置加载失败')
  } finally {
    loadingSchedulerConfig.value = false
  }
}

const handleSaveScheduler = async () => {
  if (!/^\d{2}:\d{2}$/.test(schedulerConfig.time)) {
    message.warning('请选择有效的扫描时间')
    return
  }
  savingSchedulerConfig.value = true
  try {
    const { data } = await api.put('/api/scheduled-scan-settings', schedulerConfig)
    schedulerConfig.enabled = data.enabled
    schedulerConfig.time = data.time
    message.success('定时扫描配置已保存')
  } catch (error: any) {
    message.error(error.response?.data?.message || '定时扫描配置保存失败')
  } finally {
    savingSchedulerConfig.value = false
  }
}

const formatTime = (timeStr: string) => {
  return formatChinaDateTime(timeStr)
}

const formatScanFile = (path: string) => path.split(/[\\/]/).pop() || path

const getScanStatusText = (status: string) => {
  const labels: Record<string, string> = {
    PENDING: '等待扫描',
    RUNNING: '正在扫描',
    COMPLETED: '扫描完成',
    FAILED: '扫描失败',
  }
  return labels[status] || status
}

const getScanProgressStatus = (
  status: string
): 'success' | 'exception' | undefined => {
  if (status === 'COMPLETED') return 'success'
  if (status === 'FAILED') return 'exception'
  return undefined
}

onMounted(async () => {
  await userStore.hydrate()
  syncActiveTab(route.query.tab)
  if (isAdmin.value) await loadScraperSettings()
  await preferencesStore.hydrate()
  scanThreadCountDraft.value = preferencesStore.scanThreadCount
  await loadSchedulerConfig()
  await loadDirectories()
  await restoreScanProgress()
  await categoryStore.refresh()
  await loadSystemRuntime()
  runtimeClockTimer = setInterval(() => {
    runtimeClock.value = Date.now()
  }, 1000)
  document.addEventListener('visibilitychange', refreshResourcesWhenVisible)
  updateResourceRefreshTimer()
  if (activeTab.value === 'info' && isAdmin.value) await loadSystemResources()
})

onUnmounted(() => {
  scanPollTimers.forEach(timer => clearTimeout(timer))
  scanPollTimers.clear()
  if (runtimeClockTimer) clearInterval(runtimeClockTimer)
  if (resourceRefreshTimer) clearInterval(resourceRefreshTimer)
  document.removeEventListener('visibilitychange', refreshResourcesWhenVisible)
})
</script>

<style scoped>
.book-display-tabs {
  width: fit-content;
  max-width: 100%;
  margin-bottom: var(--spacing-lg);
}

.recycle-settings-card :deep(.recycle-bin-panel) {
  padding: var(--spacing-lg);
}

.settings-view {
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--spacing-lg) 0;
}

.settings-mobile-nav {
  display: none;
}

.settings-segment-scroll {
  overflow-x: auto;
  scrollbar-width: thin;
}

.settings-segment {
  position: relative;
  display: flex;
  width: max-content;
  padding: 4px;
  border: 1px solid var(--border-color-light);
  border-radius: 16px;
  background: var(--surface-hover);
  isolation: isolate;
}

.settings-segment-slider {
  position: absolute;
  top: 4px;
  left: 4px;
  bottom: 4px;
  width: 132px;
  border-radius: 12px;
  background: var(--surface-card);
  border: 1px solid var(--border-color-light);
  transition: transform 220ms ease;
  z-index: -1;
  box-sizing: border-box;
}

.settings-segment button {
  flex: 0 0 132px;
  width: 132px;
  padding: 12px 8px;
  border: 0;
  border-radius: 12px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  cursor: pointer;
  white-space: nowrap;
}

.settings-segment button[aria-pressed="true"] {
  color: var(--primary);
  font-weight: 600;
}

.settings-segment button:focus-visible,
.settings-nav-item:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: -2px;
}

@media (prefers-reduced-motion: reduce) {
  .settings-segment-slider {
    transition: none;
  }
}

.settings-layout {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  align-items: start;
  gap: var(--spacing-xl);
}

.settings-nav {
  position: sticky;
  top: var(--spacing-lg);
  padding: var(--spacing-sm);
  background: var(--surface-card);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
}

.settings-nav-group + .settings-nav-group {
  margin-top: var(--spacing-sm);
  padding-top: var(--spacing-sm);
  border-top: 1px solid var(--border-color-light);
}

.settings-nav-title {
  padding: var(--spacing-xs) var(--spacing-md);
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.settings-nav-item {
  display: flex;
  width: 100%;
  align-items: center;
  gap: var(--spacing-sm);
  padding: 10px var(--spacing-md);
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  font: inherit;
  font-weight: 500;
  text-align: left;
  white-space: nowrap;
  transition: all var(--transition-fast);
}

.settings-nav-item:hover {
  background: var(--surface-hover);
  color: var(--text-primary);
}

.settings-nav-item.active {
  background: var(--primary-gradient);
  box-shadow: var(--shadow-md);
  color: white;
}

.settings-nav-icon {
  width: 20px;
  flex: 0 0 20px;
  text-align: center;
}

.settings-content {
  min-width: 0;
}

/* 页面头部 */
.page-header {
  margin-bottom: var(--spacing-xl);
}

.page-title {
  font-size: var(--font-size-4xl);
  font-weight: 700;
  color: var(--text-on-page-bg);
  text-shadow: var(--text-on-page-bg-shadow);
  margin-bottom: var(--spacing-sm);
}

.page-subtitle {
  font-size: var(--font-size-base);
  color: var(--text-on-page-bg-secondary);
}

/* 卡片 */
.card {
  background: var(--surface-card);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
  font-weight: 600;
  font-size: var(--font-size-lg);
}

.directory-header-actions {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
}

.scan-performance-settings {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--spacing-xl);
  padding: var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
  background: var(--surface-hover);
}

.form-hint {
  margin-top: var(--spacing-xs);
  color: var(--text-tertiary);
  font-size: var(--font-size-sm);
  line-height: 1.5;
}

.scan-thread-control {
  display: flex;
  align-items: center;
  flex-shrink: 0;
  gap: var(--spacing-sm);
}

.scan-thread-input {
  width: 96px;
}

/* 加载中和空状态 */
.loading,
.empty {
  text-align: center;
  color: var(--text-secondary);
  padding: var(--spacing-xl);
}

.loading-spinner {
  display: inline-block;
  width: 32px;
  height: 32px;
  border: 3px solid var(--border-color);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  margin-bottom: var(--spacing-md);
}

.loading-spinner-small {
  display: inline-block;
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top-color: white;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  margin-right: var(--spacing-sm);
  vertical-align: middle;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.empty-icon {
  font-size: 48px;
  margin-bottom: var(--spacing-md);
  opacity: 0.5;
}

/* 目录列表 */
.directories-list {
  padding: var(--spacing-md);
}

.directory-item {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  justify-content: space-between;
  align-items: center;
  gap: var(--spacing-md) var(--spacing-lg);
  padding: var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
  transition: background var(--transition-fast);
}

.directory-item:last-child {
  border-bottom: none;
}

.directory-item:hover {
  background: var(--surface-hover);
}

.directory-info {
  flex: 1;
  min-width: 0;
}

.directory-heading {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  overflow-wrap: anywhere;
  color: var(--text-primary);
}

.directory-heading .btn {
  padding: 6px;
}

.directory-path {
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  margin-bottom: var(--spacing-sm);
  word-break: break-all;
}

.directory-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--spacing-md);
}

.meta-text {
  font-size: var(--font-size-sm);
  color: var(--text-tertiary);
}

.scan-progress-panel {
  grid-column: 1 / -1;
  width: 100%;
  max-width: none;
  box-sizing: border-box;
  padding: var(--spacing-md);
  background: var(--surface-hover);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-md);
}

.scan-progress-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: var(--spacing-sm);
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.scan-progress-header strong {
  color: var(--primary);
}

.scan-progress-stats {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-sm) var(--spacing-md);
  margin-top: var(--spacing-sm);
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
}

.scan-current-file {
  margin-top: var(--spacing-xs);
  overflow: hidden;
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.directory-actions {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
}

.directory-strategy {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--spacing-sm);
}

.directory-category-select {
  width: 180px;
  max-width: 180px;
}

.default-category-field {
  margin-top: var(--spacing-lg);
}

.default-category-select {
  width: 100%;
}

.field-hint {
  margin-top: var(--spacing-xs);
  color: var(--text-tertiary);
  font-size: var(--font-size-sm);
}

.scraper-settings-card .card-header > div {
  min-width: 0;
}

.scraper-settings-description,
.scraper-source-main p,
.scraper-api-key-panel p {
  margin: var(--spacing-xs) 0 0;
  color: var(--text-tertiary);
  font-size: var(--font-size-sm);
  font-weight: 400;
}

.scraper-settings-message {
  padding: var(--spacing-xl);
  color: var(--text-secondary);
  text-align: center;
}

.scraper-source-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--spacing-lg);
  padding: var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
}

.scraper-source-identity {
  display: flex;
  align-items: center;
  flex: 1;
  min-width: 0;
  gap: var(--spacing-md);
}

.scraper-drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 36px;
  width: 36px;
  height: 44px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--text-tertiary);
  cursor: grab;
  touch-action: none;
  user-select: none;
}

.scraper-drag-handle:hover,
.scraper-drag-handle:active {
  background: var(--surface-hover);
  color: var(--text-primary);
}

.scraper-drag-handle:active {
  cursor: grabbing;
}

.scraper-drag-handle:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: 2px;
}

.scraper-drag-handle:disabled {
  opacity: 0.4;
  cursor: default;
}

.scraper-source-row.is-dragging {
  background: var(--surface-hover);
  outline: 1px solid var(--primary);
  outline-offset: -1px;
}

.scraper-order-announcement {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

.scraper-source-main {
  min-width: 0;
}

.scraper-source-heading,
.scraper-source-controls,
.scraper-enable-control,
.scraper-api-key-controls {
  display: flex;
  align-items: center;
}

.scraper-source-heading {
  flex-wrap: wrap;
  gap: var(--spacing-sm);
}

.scraper-api-status {
  padding: 2px 8px;
  border-radius: var(--radius-full);
  background: var(--surface-hover);
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
}

.scraper-api-status.configured {
  background: color-mix(in srgb, var(--success) 12%, transparent);
  color: var(--success);
}

.scraper-source-controls {
  flex: 0 0 auto;
  gap: var(--spacing-lg);
}

.scraper-enable-control {
  gap: var(--spacing-sm);
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  white-space: nowrap;
}

.scraper-enable-control input {
  width: 16px;
  height: 16px;
  accent-color: var(--primary);
}

.scraper-api-key-panel {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(240px, 1.2fr);
  align-items: center;
  gap: var(--spacing-lg);
  padding: var(--spacing-lg);
  background: var(--surface-hover);
}

.scraper-api-key-controls {
  gap: var(--spacing-sm);
}

.scraper-api-key-controls :deep(.el-input) {
  min-width: 0;
}

.btn-danger {
  color: var(--danger) !important;
}

/* 定时扫描配置 */
.scheduler-card {
  box-shadow: var(--shadow-lg);
}

.scheduler-heading {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--spacing-md);
}

.scheduler-heading-icon {
  display: grid;
  width: 42px;
  height: 42px;
  flex: 0 0 42px;
  place-items: center;
  border-radius: var(--radius-md);
  background: var(--primary-alpha-10);
  font-size: 22px;
}

.scheduler-heading strong {
  color: var(--text-primary);
}

.scheduler-heading p {
  margin: 4px 0 0;
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 400;
}

.scheduler-status {
  display: inline-flex;
  min-width: 62px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  padding: 5px 10px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-full);
  background: var(--surface-hover);
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.scheduler-status.active {
  border-color: color-mix(in srgb, var(--success) 30%, transparent);
  background: var(--success-alpha-15);
  color: var(--success);
}

.scheduler-content {
  display: grid;
  gap: var(--spacing-lg);
  padding: var(--spacing-lg);
}

.scheduler-enable-row,
.scheduler-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--spacing-lg);
}

.scheduler-enable-row {
  padding: var(--spacing-lg);
  border: 1px solid var(--primary-alpha-15);
  border-radius: var(--radius-lg);
  background: color-mix(in srgb, var(--primary) 7%, var(--surface-card));
}

.scheduler-setting-copy,
.scheduler-config-copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4px;
}

.scheduler-setting-copy strong,
.scheduler-config-copy strong {
  color: var(--text-primary);
  font-size: var(--font-size-sm);
}

.scheduler-setting-copy span,
.scheduler-config-copy small {
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 400;
  line-height: 1.5;
}

.switch.disabled {
  cursor: not-allowed;
  opacity: .55;
}

.scheduler-config-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--spacing-md);
  transition: opacity var(--transition-fast);
}

.scheduler-config-grid.disabled {
  opacity: .58;
}

.scheduler-config-item {
  display: grid;
  min-width: 0;
  min-height: 92px;
  grid-template-columns: 38px minmax(0, 1fr) auto;
  align-items: center;
  gap: var(--spacing-md);
  padding: var(--spacing-md);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-md);
  background: var(--surface-hover);
}

.scheduler-config-icon {
  display: grid;
  width: 38px;
  height: 38px;
  place-items: center;
  border-radius: 11px;
  background: var(--surface-elevated);
  color: var(--primary);
  font-size: 21px;
  font-weight: 700;
  box-shadow: var(--shadow-sm);
}

.scheduler-time-picker {
  width: 142px;
  min-width: 0;
  flex: 0 0 auto;
}

.scheduler-time-picker :deep(.el-input__wrapper) {
  background: var(--surface-elevated);
}

.scheduler-scope-value {
  padding: 5px 9px;
  border-radius: var(--radius-full);
  background: var(--primary-alpha-10);
  color: var(--primary);
  font-size: var(--font-size-xs);
  font-weight: 600;
  white-space: nowrap;
}

.scheduler-actions {
  padding-top: var(--spacing-lg);
  border-top: 1px solid var(--border-color-light);
}

.scheduler-actions .field-hint {
  max-width: 540px;
  margin: 0;
}

.scheduler-save-button {
  min-width: 132px;
  flex: 0 0 auto;
}

.form-group {
  margin-bottom: var(--spacing-lg);
}

.form-label {
  font-weight: 500;
  color: var(--text-secondary);
}

/* 信息列表 */
.info-list {
  background: var(--surface-card);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border-radius: var(--radius-md);
  overflow: hidden;
  margin: var(--spacing-md);
}

.info-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--spacing-md) var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
}

.info-item:last-child {
  border-bottom: none;
}

.info-label {
  color: var(--text-tertiary);
  font-size: var(--font-size-sm);
}

.info-value {
  color: var(--text-primary);
  font-weight: 500;
}

.system-resource-refresh {
  margin-left: auto;
}

.refresh-spinning {
  display: inline-block;
  animation: spin 0.8s linear infinite;
}

.system-resources {
  padding: var(--spacing-lg);
  border-top: 1px solid var(--border-color-light);
}

.system-resources-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--spacing-lg);
  margin-bottom: var(--spacing-md);
}

.system-resources-heading h2 {
  margin: 0 0 var(--spacing-xs);
  color: var(--text-primary);
  font-size: var(--font-size-base);
}

.system-resources-title {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  margin-bottom: var(--spacing-xs);
}

.system-resources-title h2 {
  margin-bottom: 0;
}

.system-resources-heading p,
.resource-collected-at,
.resource-card p,
.disk-volumes {
  margin: 0;
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  line-height: 1.5;
}

.resource-collected-at {
  flex: 0 0 auto;
  text-align: right;
}

.resource-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--spacing-md);
}

.resource-card {
  min-width: 0;
  padding: var(--spacing-md);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-md);
  background: var(--surface-hover);
}

.resource-card-title {
  display: flex;
  justify-content: space-between;
  gap: var(--spacing-sm);
  margin-bottom: var(--spacing-sm);
  color: var(--text-primary);
  font-size: var(--font-size-sm);
  font-weight: 600;
}

.resource-card p {
  min-height: 20px;
  margin-top: var(--spacing-sm);
}

.disk-volumes {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-xs) var(--spacing-md);
  margin-top: var(--spacing-md);
}

/* 主题选择 */
.theme-settings-tabs {
  overflow: hidden;
}

.theme-settings-tabs :deep(.el-tabs__header) {
  margin: 0;
  padding: 12px 14px;
  border-bottom: 1px solid var(--border-color-light);
  background: color-mix(in srgb, var(--surface-hover) 55%, transparent);
}

.theme-settings-tabs :deep(.el-tabs__nav-wrap::after),
.theme-settings-tabs :deep(.el-tabs__active-bar) {
  display: none;
}

.theme-settings-tabs :deep(.el-tabs__nav) {
  gap: 7px;
}

.theme-settings-tabs :deep(.el-tabs__item) {
  height: 42px;
  padding: 0 18px !important;
  border: 1px solid transparent;
  border-radius: 12px;
  color: var(--text-secondary);
  transition: color .18s ease, background .18s ease, border-color .18s ease, box-shadow .18s ease;
}

.theme-settings-tabs :deep(.el-tabs__item:hover) {
  color: var(--text-primary);
  background: var(--surface-hover);
}

.theme-settings-tabs :deep(.el-tabs__item.is-active) {
  border-color: var(--primary-alpha-20);
  background: var(--surface-elevated);
  color: var(--primary);
  box-shadow: 0 5px 18px var(--shadow-color);
}

.theme-tab-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 650;
}

.theme-tab-icon {
  display: grid;
  width: 24px;
  height: 24px;
  place-items: center;
  border-radius: 7px;
  background: var(--primary-alpha-10);
  color: var(--text-secondary);
  font-size: 15px;
  transition: color .18s ease, background .18s ease, transform .18s ease;
}

.theme-settings-tabs :deep(.el-tabs__item.is-active) .theme-tab-icon {
  background: var(--primary-alpha-15);
  color: var(--primary);
  transform: scale(1.04);
}

.theme-tab-panel {
  min-height: 500px;
  animation: theme-pane-in .22s ease-out both;
}

.style-tab-panel {
  padding: var(--spacing-xl);
}

.theme-panel-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--spacing-lg);
  margin-bottom: var(--spacing-lg);
}

.theme-panel-heading strong {
  color: var(--text-primary);
  font-size: var(--font-size-lg);
}

.theme-panel-heading p {
  margin: 5px 0 0;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.current-theme-pill {
  flex: none;
  padding: 6px 11px;
  border: 1px solid var(--primary-alpha-20);
  border-radius: 999px;
  background: var(--primary-alpha-10);
  color: var(--primary);
  font-size: 11px;
  font-weight: 700;
}

.theme-settings-tabs :deep(.theme-color-settings),
.theme-settings-tabs :deep(.background-settings),
.theme-settings-tabs :deep(.dock-settings) {
  margin-top: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
  box-shadow: none;
}

@keyframes theme-pane-in {
  from { opacity: 0; transform: translateY(5px); }
  to { opacity: 1; transform: translateY(0); }
}

.theme-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: var(--spacing-lg);
  padding: 0;
}

.theme-card {
  position: relative;
  border: 2px solid var(--border-color);
  border-radius: var(--radius-lg);
  overflow: hidden;
  cursor: pointer;
  transition: all var(--transition-normal);
}

.theme-card:hover {
  border-color: var(--primary);
  transform: translateY(-4px);
  box-shadow: var(--shadow-lg);
}

.theme-card.active {
  border-color: var(--primary);
  box-shadow: 0 0 0 2px var(--primary-alpha-20);
}

.theme-preview {
  height: 120px;
  display: flex;
  overflow: hidden;
}

/* 现代简约预览 */
.theme-preview-modern {
  background: #f5f5f5;
}

.sidebar-modern {
  width: 40px;
  background: #ffffff;
  border-right: 1px solid #e5e5e5;
}

.header-modern {
  height: 20px;
  background: #ffffff;
  border-bottom: 1px solid #e5e5e5;
}

.card-modern {
  background: #ffffff;
  border: 1px solid #e5e5e5;
  border-radius: 4px;
}

/* 暖色文艺预览 */
.theme-preview-warm {
  background: #faf6f1;
}

.sidebar-warm {
  width: 0;
}

.header-warm {
  height: 24px;
  background: #fffbf5;
  border-bottom: 1px solid #e8ddd0;
}

.card-warm {
  background: #fffbf5;
  border: 1px solid #e8ddd0;
  border-radius: 10px;
}

/* 自然清新预览 */
.theme-preview-natural {
  position: relative;
  background: linear-gradient(135deg, #e8f5e9 0%, #e0f2f1 100%);
}

.theme-preview-natural::after {
  content: '⌂  ▣  ◫  ⚙';
  position: absolute;
  bottom: 8px;
  left: 50%;
  z-index: 2;
  padding: 4px 9px 5px;
  border: 1px solid rgba(255, 255, 255, 0.82);
  border-radius: 9px;
  background: rgba(248, 255, 251, 0.7);
  box-shadow: 0 5px 12px rgba(22, 82, 56, 0.18), inset 0 1px 0 white;
  color: #286b4e;
  font-size: 9px;
  letter-spacing: 3px;
  transform: translateX(-50%);
  backdrop-filter: blur(8px) saturate(180%);
}

.sidebar-natural {
  width: 0;
}

.header-natural {
  height: 20px;
  background: rgba(255, 255, 255, 0.75);
  backdrop-filter: blur(10px);
}

.card-natural {
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(10px);
  border: 1px solid rgba(200, 230, 210, 0.3);
  border-radius: 8px;
}

/* MACOS26 Liquid Glass 预览 */
.theme-preview-macos26 {
  position: relative;
  background:
    radial-gradient(circle at 18% 18%, rgba(82, 205, 255, 0.7), transparent 38%),
    radial-gradient(circle at 86% 22%, rgba(196, 125, 255, 0.55), transparent 42%),
    linear-gradient(145deg, #d8ebfb, #eee2fa 52%, #d9f0ef);
}

.theme-preview-macos26::before {
  position: absolute;
  top: 9px;
  right: 12px;
  left: 12px;
  height: 18px;
  border: 1px solid rgba(255, 255, 255, 0.76);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.42);
  box-shadow: inset 0 1px 0 white, 0 5px 14px rgba(45, 61, 94, 0.13);
  content: '';
  backdrop-filter: blur(10px) saturate(190%);
}

.theme-preview-macos26::after {
  position: absolute;
  bottom: 7px;
  left: 50%;
  width: 82px;
  height: 16px;
  border: 1px solid rgba(255, 255, 255, 0.82);
  border-radius: 8px;
  background: rgba(250, 253, 255, 0.48);
  box-shadow: 0 7px 16px rgba(45, 61, 94, 0.2), inset 0 1px 0 white;
  content: '●  ●  ●  ●';
  color: rgba(31, 61, 102, 0.72);
  font-size: 6px;
  line-height: 15px;
  text-align: center;
  transform: translateX(-50%);
  backdrop-filter: blur(10px) saturate(200%);
}

.sidebar-macos26 {
  width: 0;
}

.header-macos26 {
  height: 30px;
  background: transparent;
}

.card-macos26 {
  border: 1px solid rgba(255, 255, 255, 0.76);
  border-radius: 9px;
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.68), rgba(255, 255, 255, 0.3));
  box-shadow: 0 7px 16px rgba(45, 61, 94, 0.13), inset 0 1px 0 white;
  backdrop-filter: blur(10px) saturate(185%);
}

.preview-content {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.preview-cards {
  flex: 1;
  display: flex;
  gap: 8px;
  padding: 8px;
}

.preview-card {
  flex: 1;
}

.theme-info {
  padding: var(--spacing-md);
}

.theme-name {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: var(--spacing-xs);
}

.theme-icon {
  font-size: 18px;
}

.theme-desc {
  font-size: var(--font-size-xs);
  color: var(--text-secondary);
  margin-bottom: var(--spacing-sm);
}

.theme-layout {
  display: flex;
}

.layout-badge {
  display: inline-flex;
  padding: 2px 8px;
  background: var(--primary-alpha-10);
  color: var(--primary);
  border-radius: var(--radius-full);
  font-size: var(--font-size-xs);
  font-weight: 500;
}

.theme-check {
  position: absolute;
  top: var(--spacing-sm);
  right: var(--spacing-sm);
  width: 24px;
  height: 24px;
  border-radius: var(--radius-full);
  background: var(--primary);
  color: white;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 600;
}

.dock-settings-reveal-enter-active,
.dock-settings-reveal-leave-active {
  transition: opacity 0.28s ease, transform 0.34s cubic-bezier(0.22, 1, 0.36, 1);
}

.dock-settings-reveal-enter-from,
.dock-settings-reveal-leave-to {
  opacity: 0;
  transform: translateY(12px);
}

/* 响应式 */
@media (max-width: 900px) {
  .settings-layout {
    display: block;
  }

  .settings-nav {
    display: none;
  }

  .settings-mobile-nav {
    display: grid;
    gap: 10px;
    margin-bottom: var(--spacing-xl);
    min-width: 0;
  }

}

@media (max-width: 768px) {
  .scheduler-config-grid {
    grid-template-columns: 1fr;
  }

  .scraper-source-row,
  .scraper-api-key-panel {
    align-items: stretch;
    grid-template-columns: 1fr;
    flex-direction: column;
  }

  .scraper-source-controls {
    justify-content: space-between;
  }

  .theme-settings-tabs :deep(.el-tabs__header) {
    padding: 10px;
    overflow: hidden;
  }

  .theme-settings-tabs :deep(.el-tabs__nav-scroll) {
    overflow-x: auto;
    scrollbar-width: none;
  }

  .theme-settings-tabs :deep(.el-tabs__nav-scroll::-webkit-scrollbar) {
    display: none;
  }

  .theme-settings-tabs :deep(.el-tabs__nav) {
    min-width: 520px;
  }

  .theme-settings-tabs :deep(.el-tabs__item) {
    padding: 0 12px !important;
  }

  .style-tab-panel {
    padding: var(--spacing-lg);
  }

  .theme-panel-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .current-theme-pill {
    align-self: flex-start;
  }

  .theme-grid {
    grid-template-columns: 1fr;
  }

  .resource-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .scraper-settings-card .card-header,
  .scraper-api-key-controls {
    align-items: stretch;
    flex-direction: column;
  }

  .scraper-api-key-controls .btn {
    align-self: flex-start;
  }

  .scheduler-card .card-header,
  .scheduler-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .scheduler-status {
    align-self: flex-start;
  }

  .scheduler-enable-row {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    gap: var(--spacing-md);
  }

  .scheduler-config-item {
    grid-template-columns: 38px minmax(0, 1fr);
  }

  .scheduler-time-picker,
  .scheduler-scope-value {
    grid-column: 2;
  }

  .scheduler-time-picker {
    width: 100%;
  }

  .scheduler-scope-value {
    justify-self: start;
  }

  .scheduler-save-button {
    width: 100%;
  }

  .scan-performance-settings {
    align-items: stretch;
    flex-direction: column;
    gap: var(--spacing-md);
  }

  .scan-thread-control {
    width: 100%;
  }

  .scan-thread-input {
    flex: 1;
    width: auto;
  }

  .directory-item {
    grid-template-columns: 1fr;
    align-items: flex-start;
    gap: var(--spacing-md);
  }

  .directory-actions {
    grid-column: 1;
    width: 100%;
    justify-content: flex-end;
    flex-wrap: wrap;
  }

  .scan-progress-panel {
    grid-column: 1;
  }

  .directory-header-actions {
    align-items: stretch;
    flex-direction: column-reverse;
  }

  .system-resources-heading {
    flex-direction: column;
    gap: var(--spacing-xs);
  }

  .resource-collected-at {
    text-align: left;
  }
}
</style>

<style scoped>
.scan-directory-dialog {
  display: flex;
  flex-direction: column;
  width: min(1100px, 95vw);
  max-width: 1100px;
  max-height: 90dvh;
}

.scan-directory-dialog .scan-strategy-field {
  display: grid;
  gap: 8px;
  min-width: 0;
  margin-top: 18px;
}

.scan-directory-dialog .scan-strategy-field .form-label,
.scan-directory-dialog .scan-strategy-field .field-hint {
  margin: 0;
}

.scan-directory-dialog .scan-strategy-field .field-hint {
  line-height: 1.5;
}

.scan-directory-dialog .default-category-field {
  margin-top: 18px;
}

.scan-directory-dialog .default-category-select {
  width: 100%;
}

.scan-directory-dialog .dialog-body {
  min-height: 0;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
}

.scan-directory-dialog .dialog-header,
.scan-directory-dialog .dialog-footer {
  flex-shrink: 0;
}
</style>
