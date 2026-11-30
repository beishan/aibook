<template>
  <div class="book-detail-view">
    <!-- 加载中 -->
    <div v-if="loading" class="loading">
      <div class="loading-spinner"></div>
      <p>加载中...</p>
    </div>

    <!-- 书籍内容 -->
    <div v-else-if="book" class="book-content glass">
      <div class="detail-toolbar">
        <div class="detail-breadcrumb">
          <button class="back-btn" @click="handleDetailBack">
            <span aria-hidden="true">←</span>
            <span>返回书库</span>
          </button>
          <span class="breadcrumb-separator" aria-hidden="true">/</span>
          <span class="breadcrumb-current">图书详情</span>
        </div>
        <div class="detail-toolbar-actions">
          <button class="btn" @click="showLibraryDialog = true">添加到图书馆</button>
          <button class="btn" @click="showAddToListDialog = true">
            <span>📚</span>
            <span>加入书单</span>
          </button>
          <button
            class="btn"
            type="button"
            :disabled="downloadingBook || !selectedVersionId || selectedVersionFormat === 'structured'"
            :title="selectedVersionFormat === 'structured' ? '结构化版本导出将在第三阶段提供' : '下载当前版本'"
            @click="handleDownloadBook"
          >
            <span aria-hidden="true">⇩</span>
            <span>{{ downloadingBook ? '下载中...' : '下载到本地' }}</span>
          </button>
          <el-dropdown
            :persistent="false"
            trigger="click"
            @command="handleBookActionCommand"
            @visible-change="moreActionsOpen = $event"
          >
            <button
              class="btn more-actions-button"
              type="button"
              :aria-expanded="moreActionsOpen"
            >
              <span>更多操作</span>
              <ArrowDown
                class="more-actions-arrow"
                :class="{ 'is-open': moreActionsOpen }"
                aria-hidden="true"
              />
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="shelf">
                  📚 {{ book.onShelf ? '移出书架' : '加入书架' }}
                </el-dropdown-item>
                <el-dropdown-item v-if="metadataOrganizationConfigured || canPreviewChapterDirectory" command="organize-metadata">
                  整理元信息
                </el-dropdown-item>
                <el-dropdown-item command="scrape" :disabled="scraping">
                  🔍 {{ scraping ? '刮削中...' : '刮削元数据' }}
                </el-dropdown-item>
                <el-dropdown-item command="cover" :disabled="downloadingCover">
                  🖼️ {{ downloadingCover ? '下载中...' : '下载封面' }}
                </el-dropdown-item>
                <el-dropdown-item
                  v-if="selectedVersion?.primaryVersion"
                  command="reparse-book"
                  :disabled="reparsing"
                >
                  🔄 {{ reparsing ? '解析中...' : '重新解析书籍' }}
                </el-dropdown-item>
                <el-dropdown-item command="repair">
                  🔧 内容修复
                </el-dropdown-item>
                <el-dropdown-item divided command="delete">
                  <span class="danger-menu-item">🗑️ 移入回收站</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <section class="book-hero">
        <aside class="cover-column">
          <div class="book-cover">
            <img
              v-if="book.coverUrl && shouldLoadBookCover(book.id)"
              :src="getCoverThumbnailUrl(book.coverUrl, 'detail')"
              alt="封面"
              class="cover-image"
            />
            <div v-else class="no-cover">
              <span><BookCoverPlaceholderText :title="displayBookName(book.title)" /></span>
            </div>
          </div>
          <div class="cover-action-row">
            <BookCoverPrivacyButton
              v-if="book.coverUrl"
              :book-id="book.id"
              :book-title="book.title"
              inline
            />
            <small v-if="book.coverUrl" class="cover-visibility-note">保存到本书，优先于全局封面设置</small>
            <button
              class="btn cover-action-button"
              type="button"
              :disabled="uploadingCover || randomizingCover"
              @click="coverInput?.click()"
            >
              <span aria-hidden="true">🖼️</span>
              <span>{{ uploadingCover ? '上传中...' : '修改封面' }}</span>
            </button>
            <button
              class="btn cover-action-button"
              type="button"
              :disabled="uploadingCover || randomizingCover"
              @click="handleRandomCover"
            >
              <span aria-hidden="true">🎲</span>
              <span>{{ randomizingCover ? '随机中...' : '随机封面' }}</span>
            </button>
          </div>
          <input
            ref="coverInput"
            class="cover-file-input"
            type="file"
            accept="image/jpeg,image/png,image/webp,image/gif"
            :disabled="uploadingCover"
            @change="handleCoverUpload"
          />
        </aside>

        <div class="book-summary">
          <div class="book-meta-path">
            <span>{{ book.categoryPath || book.categoryName || '未分类' }}</span>
            <span>·</span>
            <span>{{ selectedVersionFormat === 'structured' ? '在线章节' : selectedVersionFormat.toUpperCase() }}</span>
          </div>
          <div class="book-title-wrapper">
            <h1 v-if="!editingTitle" class="book-title">{{ displayBookName(book.title) }}</h1>
            <div v-else class="title-edit-group">
              <input
                ref="titleInput"
                v-model="editTitleValue"
                class="title-edit-input"
                placeholder="请输入书名"
                :disabled="savingTitle"
                @keyup.enter="saveTitle"
                @keyup.escape="cancelEditTitle"
              />
              <div class="title-edit-actions">
                <button class="btn btn-primary btn-sm" :disabled="savingTitle" @click="saveTitle">
                  {{ savingTitle ? '保存中...' : '保存' }}
                </button>
                <button class="btn btn-sm" :disabled="savingTitle" @click="cancelEditTitle">
                  取消
                </button>
              </div>
            </div>
            <button
              v-if="!editingTitle"
              class="btn-edit-title"
              title="编辑书名"
              @click="startEditTitle"
            >
              编辑
            </button>
          </div>

          <div class="book-byline">
            <strong>{{ book.author || '未知作者' }}</strong>
            <span v-if="book.publisher">{{ book.publisher }}</span>
            <span v-if="book.publishDate">{{ book.publishDate }}</span>
          </div>

          <div class="book-badges">
            <span class="detail-badge primary">
              {{ selectedVersionFormat === 'structured' ? '在线章节' : selectedVersionFormat.toUpperCase() }}
            </span>
            <span v-if="versions.length > 1" class="detail-badge">
              {{ versions.length }} 个版本
            </span>
            <span v-if="book.language" class="detail-badge">{{ book.language }}</span>
            <span v-if="book.isbn" class="detail-badge">ISBN {{ book.isbn }}</span>
          </div>

          <div class="book-rating">
            <span class="rating-label">我的评分</span>
            <div class="rating-stars" aria-label="书籍评分">
              <button
                v-for="i in 5"
                :key="i"
                class="star"
                :class="{ active: i <= book.rating }"
                :aria-label="`${i} 星`"
                @click="setRating(i)"
              >
                ★
              </button>
            </div>
            <span class="rating-hint">点击星星评分</span>
          </div>

          <div v-if="hasReadingProgress" class="current-reading-card">
            <div class="current-reading-content">
              <div class="current-reading-heading">
                <span>上次读到</span>
                <strong>{{ readingProgress?.totalProgress || 0 }}%</strong>
              </div>
              <strong class="current-reading-title">{{ currentReadingChapter }}</strong>
              <el-progress
                :percentage="readingProgress?.totalProgress || 0"
                :stroke-width="7"
                :show-text="false"
              />
            </div>
          </div>

          <p v-if="selectedVersionFormat === 'cbr'">该版本暂不支持在线阅读，可下载原文件。</p>
          <div class="primary-actions">
            <button v-if="selectedVersionFormat === 'cbr'" class="btn btn-primary btn-large read-button"
              :disabled="downloadingBook" @click="handleDownloadBook">
              下载 CBR
            </button>
            <button v-else class="btn btn-primary btn-large read-button" @click="handleRead">
              <span>📖</span>
              <span>{{ hasReadingProgress ? '继续阅读' : '开始阅读' }}</span>
            </button>
            <button
              v-if="canQuickRead"
              class="btn"
              type="button"
              @click="openQuickReader"
            >
              小窗阅读
            </button>
            <a
              v-if="independentReaderHref"
              class="btn"
              :href="independentReaderHref"
              target="_blank"
              rel="noopener noreferrer"
            >
              小窗阅读（独立窗口）
            </a>
            <button
              class="btn state-button"
              :class="{ active: book.isFavorite }"
              @click="handleToggleFavorite"
            >
              <span>{{ book.isFavorite ? '★' : '☆' }}</span>
              <span>{{ book.isFavorite ? '已收藏' : '收藏' }}</span>
            </button>
            <button
              class="btn state-button"
              :class="{ active: book.isWanted }"
              @click="handleToggleWanted"
            >
              <span>{{ book.isWanted ? '✓' : '＋' }}</span>
              <span>{{ book.isWanted ? '想读中' : '想读' }}</span>
            </button>
          </div>

        </div>

        <aside class="book-side-card" aria-label="书籍设置与信息">
          <BookSeriesPanel :book="book" @updated="loadBook" />

          <div class="organization-panel">
            <div class="organization-row">
              <span class="organization-icon" aria-hidden="true">▣</span>
              <span class="organization-label">分类</span>
              <el-select
                class="category-select"
                :model-value="book.categoryId || ''"
                placeholder="未分类"
                filterable
                @change="handleCategoryChange"
              >
                <el-option label="未分类" value="" />
                <el-option
                  v-for="category in categoryStore.flatTree"
                  :key="category.id"
                  :value="category.id"
                  :label="`${'　'.repeat(category.depth)}${category.name}`"
                />
              </el-select>
            </div>
            <div class="organization-row">
              <span class="organization-icon" aria-hidden="true">◇</span>
              <span class="organization-label">标签</span>
              <el-select
                v-model="selectedTagIds"
                multiple
                filterable
                collapse-tags
                collapse-tags-tooltip
                placeholder="添加标签"
                class="book-tag-select"
                :disabled="savingTags"
                @change="handleTagsChange"
              >
                <el-option
                  v-for="tag in tagStore.tags"
                  :key="tag.id"
                  :label="tag.name"
                  :value="tag.id"
                >
                  <span class="tag-option-dot" :style="{ backgroundColor: tag.color }"></span>
                  <span>{{ tag.name }}</span>
                </el-option>
              </el-select>
              <button
                class="btn btn-text tag-manage-link"
                type="button"
                @click="openCreateTagDialog"
              >
                新建标签
              </button>
            </div>
          </div>

          <section class="side-book-info" aria-labelledby="side-book-info-title">
            <h2 id="side-book-info-title">图书信息</h2>
            <dl>
              <div>
                <dt><span aria-hidden="true">▤</span> 文件格式</dt>
                <dd>{{ selectedVersionFormat === 'structured' ? '在线章节' : selectedVersionFormat.toUpperCase() }}</dd>
              </div>
              <div>
                <dt><span aria-hidden="true">◎</span> 语言</dt>
                <dd>{{ book.language || '未知' }}</dd>
              </div>
              <div>
                <dt><span aria-hidden="true">▣</span> 来源</dt>
                <dd>{{ formatSourceType(book.sourceType, book.sourceSiteName) }}</dd>
              </div>
              <div>
                <dt><span aria-hidden="true">⇩</span> 大小</dt>
                <dd>{{ formatFileSize(selectedVersion?.fileSize) }}</dd>
              </div>
              <div>
                <dt><span aria-hidden="true">☷</span> 章节/条目</dt>
                <dd>{{ selectedVersion?.chapterCount ?? tocItems.length }} 章</dd>
              </div>
            </dl>
          </section>
        </aside>
      </section>

      <BookAudiobookPanel :book-id="book.id" />
      <section class="version-panel">
        <div class="version-panel-header">
          <div>
            <span class="section-eyebrow">阅读文件</span>
            <h2>选择版本</h2>
            <p>格式或内容不同的版本会分别保存阅读进度。</p>
          </div>
          <div class="version-header-actions">
            <button class="btn" type="button" :disabled="!selectedVersionId" @click="openRewrite">
              <span>✎</span><span>重写此版本</span>
            </button>
            <button
              class="btn"
              type="button"
              :disabled="selectedVersionFormat !== 'txt'"
              :title="selectedVersionFormat !== 'txt' ? '第一期仅支持 TXT 转 EPUB' : '将当前 TXT 转换为 EPUB'"
              @click="openFormatConversion"
            >
              <span>⇄</span><span>转换格式</span>
            </button>
            <button class="btn version-upload-button" type="button" :disabled="uploadingVersion" @click="openAddVersionDialog">
              <span>＋</span>
              <span>{{ uploadingVersion ? '上传中...' : '添加版本' }}</span>
            </button>
          </div>
        </div>
        <div class="version-list">
          <div
            v-for="version in versions"
            :key="version.id"
            class="version-item"
            :class="{ active: version.id === selectedVersionId }"
            role="button"
            tabindex="0"
            :aria-disabled="versionSelectionSaving"
            @click="selectVersion(version.id)"
            @keyup.enter="selectVersion(version.id)"
            @keyup.space.prevent="selectVersion(version.id)"
          >
            <div class="version-format">{{ version.format === 'structured' ? '在线章节' : version.format.toUpperCase() }}</div>
            <div class="version-content">
              <strong>{{ version.displayName }}</strong>
              <small v-if="version.rewriteProjectId">
                {{ rewriteStatusLabel(version.rewriteStatus) }}
                · 源版本 #{{ version.sourceVersionId }}
              </small>
              <span>
                {{ formatFileSize(version.fileSize) }}
                <template v-if="version.chapterCount != null">
                  · {{ version.chapterCount }} 章
                </template>
              </span>
            </div>
            <span v-if="version.primaryVersion" class="version-primary-badge">原始版本</span>
            <button
              v-if="version.rewriteProjectId && version.rewriteStatus !== 'COMPLETED'"
              class="btn"
              type="button"
              @click.stop="router.push(`/rewrite/${version.rewriteProjectId}`)"
            >继续重写</button>
            <span v-if="version.id === selectedVersionId" class="version-selected-badge">
              当前选择
            </span>
            <button
              v-if="!version.primaryVersion"
              class="version-delete-button"
              title="移除该版本"
              @click.stop="deleteVersion(version)"
            >
              🗑️
            </button>
          </div>
        </div>
      </section>

      <!-- 内容区 -->
      <div class="book-body">
        <!-- macOS 26 风格滑块选项卡 -->
        <div class="detail-tabs-scroll">
          <div
            class="detail-segmented-tabs"
            role="tablist"
            aria-label="书籍信息"
            :style="{
              '--detail-tab-count': detailTabs.length,
              '--detail-tab-index': activeTabIndex,
            }"
          >
            <span class="detail-tab-slider" aria-hidden="true"></span>
            <button
              v-for="(tab, index) in detailTabs"
              :id="`detail-tab-${tab.key}`"
              :key="tab.key"
              type="button"
              role="tab"
              class="detail-tab-button"
              :class="{ active: activeTab === tab.key }"
              :aria-selected="activeTab === tab.key"
              :aria-controls="`detail-panel-${tab.key}`"
              :tabindex="activeTab === tab.key ? 0 : -1"
              @click="activeTab = tab.key"
              @keydown="handleDetailTabKeydown($event, index)"
            >
              <span>{{ tab.label }}</span>
              <span v-if="getDetailTabCount(tab.key)" class="tab-count">
                {{ getDetailTabCount(tab.key) }}
              </span>
            </button>
          </div>
        </div>

        <!-- 系列简介 -->
        <div
          id="detail-panel-description"
          v-show="activeTab === 'description'"
          class="tab-content"
          role="tabpanel"
          aria-labelledby="detail-tab-description"
        >
          <div class="book-description">
            <div class="description-panel-header">
              <div>
                <h2>系列简介</h2>
                <p>书籍公共简介，对该书的所有文件版本生效。</p>
              </div>
              <div v-if="editingDescriptionTarget === 'series'" class="description-edit-actions">
                <button
                  class="btn"
                  type="button"
                  :disabled="savingDescription"
                  @click="cancelEditDescription"
                >
                  取消
                </button>
                <button
                  class="btn btn-primary"
                  type="button"
                  :disabled="savingDescription"
                  @click="saveDescription"
                >
                  {{ savingDescription ? '保存中...' : '保存简介' }}
                </button>
              </div>
              <button v-else
                class="btn description-edit-button"
                type="button"
                :disabled="editingDescriptionTarget !== null"
                @click="startEditDescription('series')"
              >
                <span aria-hidden="true">✎</span>
                <span>编辑系列简介</span>
              </button>
            </div>
            <div v-if="editingDescriptionTarget === 'series'" class="description-editor">
              <el-input
                ref="descriptionInput"
                v-model="descriptionEditValue"
                type="textarea"
                :autosize="{ minRows: 8, maxRows: 18 }"
                placeholder="输入系列简介..."
                :disabled="savingDescription"
                aria-label="系列简介"
                @keydown.ctrl.enter.prevent="saveDescription"
                @keydown.meta.enter.prevent="saveDescription"
                @keydown.esc.prevent="cancelEditDescription"
              />
              <span class="description-shortcut">Ctrl / ⌘ + Enter 保存 · Esc 取消</span>
            </div>
            <p v-else-if="book.description" class="book-description-text">{{ book.description }}</p>
            <div v-else class="no-description">
              <span>暂无系列简介</span>
              <button
                v-if="selectedVersion?.primaryVersion"
                class="btn btn-sm"
                :disabled="reparsing"
                @click="handleReparseBook"
              >
                🔄 {{ reparsing ? '解析中...' : '重新解析书籍' }}
              </button>
              <small v-if="selectedVersionFormat === 'epub'">
                可尝试从 EPUB 的简介章节中提取。
              </small>
            </div>
          </div>
        </div>

        <!-- 当前版本简介 -->
        <div
          id="detail-panel-versionDescription"
          v-show="activeTab === 'versionDescription'"
          class="tab-content"
          role="tabpanel"
          aria-labelledby="detail-tab-versionDescription"
        >
          <div class="book-description version-description">
            <div class="description-panel-header">
              <div>
                <h2>版本简介</h2>
                <p>{{ selectedVersion ? `仅属于当前版本：${selectedVersion.displayName}` : '选择一个文件版本后查看简介。' }}</p>
              </div>
              <div v-if="editingDescriptionTarget === 'version'" class="description-edit-actions">
                <button class="btn" type="button" :disabled="savingDescription" @click="cancelEditDescription">取消</button>
                <button class="btn btn-primary" type="button" :disabled="savingDescription" @click="saveDescription">
                  {{ savingDescription ? '保存中...' : '保存简介' }}
                </button>
              </div>
              <button
                v-else
                class="btn description-edit-button"
                type="button"
                :disabled="!selectedVersion || editingDescriptionTarget !== null"
                @click="startEditDescription('version')"
              >
                <span aria-hidden="true">✎</span>
                <span>编辑版本简介</span>
              </button>
            </div>
            <div v-if="editingDescriptionTarget === 'version'" class="description-editor">
              <el-input
                ref="descriptionInput"
                v-model="descriptionEditValue"
                type="textarea"
                :autosize="{ minRows: 8, maxRows: 18 }"
                placeholder="输入当前版本简介..."
                :disabled="savingDescription"
                aria-label="版本简介"
                @keydown.ctrl.enter.prevent="saveDescription"
                @keydown.meta.enter.prevent="saveDescription"
                @keydown.esc.prevent="cancelEditDescription"
              />
              <span class="description-shortcut">Ctrl / ⌘ + Enter 保存 · Esc 取消</span>
            </div>
            <p v-else-if="selectedVersion?.description" class="book-description-text">{{ selectedVersion.description }}</p>
            <div v-else class="no-description">
              <span>{{ selectedVersion ? '当前版本暂无简介' : '尚未选择版本' }}</span>
            </div>
          </div>
        </div>

        <!-- 目录 -->
        <div
          id="detail-panel-toc"
          v-show="activeTab === 'toc'"
          class="tab-content"
          role="tabpanel"
          aria-labelledby="detail-tab-toc"
        >
          <div v-if="tocLoading" class="toc-loading">
            <div class="loading-spinner-small"></div>
            <span>正在读取书籍目录...</span>
          </div>
          <div v-else-if="tocError" class="toc-empty">
            <span class="toc-empty-icon">⚠️</span>
            <p>{{ tocError }}</p>
            <button class="btn btn-text" @click="loadToc">重新加载</button>
          </div>
          <div v-else-if="tocItems.length === 0" class="toc-empty">
            <span class="toc-empty-icon">📑</span>
            <p>这本书暂未解析出章节目录</p>
            <span class="toc-empty-hint">
              EPUB、TXT 和 Markdown 格式可通过“重新解析书籍”更新目录。
            </span>
          </div>
          <div v-else class="book-toc">
            <div class="toc-summary">
              <span>章节目录</span>
              <span>共 {{ tocItems.length }} 章</span>
            </div>
            <button
              v-for="(chapter, index) in paginatedTocItems"
              :key="`${chapter.index}-${chapter.href || chapter.title}`"
              class="toc-row"
              :class="{ 'is-current': isCurrentChapter(chapter) }"
              :style="{ paddingLeft: `${18 + (chapter.depth || 0) * 22}px` }"
              @click="openChapter(chapter)"
            >
              <span class="toc-number">
                {{ String((tocCurrentPage - 1) * tocPageSize + index + 1).padStart(2, '0') }}
              </span>
              <span class="toc-title">{{ chapter.title }}</span>
              <span class="toc-read-action">
                {{ isCurrentChapter(chapter) ? '阅读中' : '阅读 ›' }}
              </span>
            </button>
            <div class="toc-pagination">
              <el-pagination
                v-model:current-page="tocCurrentPage"
                v-model:page-size="tocPageSize"
                :page-sizes="tocPageSizeOptions"
                :total="tocItems.length"
                :pager-count="5"
                layout="total, sizes, prev, pager, next"
                background
                @size-change="handleTocPageSizeChange"
              />
            </div>
          </div>
        </div>

        <!-- 书签 -->
        <div
          id="detail-panel-bookmarks"
          v-show="activeTab === 'bookmarks'"
          class="tab-content"
          role="tabpanel"
          aria-labelledby="detail-tab-bookmarks"
        >
          <div v-if="bookmarksLoading" class="bookmarks-state">
            <div class="loading-spinner-small"></div>
            <span>正在读取书签...</span>
          </div>
          <div v-else-if="bookmarksError" class="bookmarks-state">
            <span class="bookmarks-state-icon">⚠️</span>
            <p>{{ bookmarksError }}</p>
            <button class="btn btn-text" type="button" @click="loadBookmarks">重新加载</button>
          </div>
          <div v-else-if="bookmarks.length === 0" class="bookmarks-state">
            <span class="bookmarks-state-icon">🔖</span>
            <p>这本书还没有书签</p>
            <span class="bookmarks-state-hint">阅读时可将当前位置加入书签。</span>
          </div>
          <div v-else class="detail-bookmark-list">
            <div class="detail-bookmark-summary">
              <span>我的书签</span>
              <span>共 {{ bookmarks.length }} 条</span>
            </div>
            <article
              v-for="bookmark in bookmarks"
              :key="bookmark.id"
              class="detail-bookmark-item"
            >
              <div class="detail-bookmark-icon" aria-hidden="true">🔖</div>
              <div class="detail-bookmark-content">
                <h3 :title="getBookmarkDisplayName(bookmark)">
                  {{ getBookmarkDisplayName(bookmark) }}
                </h3>
                <p v-if="getBookmarkSecondaryText(bookmark)">
                  {{ getBookmarkSecondaryText(bookmark) }}
                </p>
              </div>
              <div class="detail-bookmark-meta">
                <span class="bookmark-chapter-badge">
                  {{ getBookmarkChapterLabel(bookmark) }}
                </span>
                <time :datetime="bookmark.createdAt">
                  {{ formatDate(bookmark.createdAt) }}
                </time>
              </div>
            </article>
          </div>
        </div>

        <!-- 详细信息 -->
        <div
          id="detail-panel-info"
          v-show="activeTab === 'info'"
          class="tab-content"
          role="tabpanel"
          aria-labelledby="detail-tab-info"
        >
          <div class="info-panel-header">
            <div>
              <h2>书籍详细信息</h2>
              <p>{{ editingInfo ? '修改可编辑的书籍元数据，系统信息保持只读。' : '查看书籍元数据及文件信息。' }}</p>
            </div>
            <div class="info-header-actions">
              <template v-if="editingInfo">
                <button class="btn" type="button" :disabled="savingInfo" @click="cancelEditInfo">
                  取消
                </button>
                <button class="btn btn-primary" type="button" :disabled="savingInfo" @click="saveInfo">
                  {{ savingInfo ? '保存中...' : '保存修改' }}
                </button>
              </template>
              <template v-else>
                <button class="btn" type="button" @click="showMetadataSearch = true">
                  <span aria-hidden="true">⌕</span>
                  <span>搜索元信息</span>
                </button>
                <button class="btn info-edit-button" type="button" @click="startEditInfo">
                  <span aria-hidden="true">✎</span>
                  <span>编辑</span>
                </button>
              </template>
            </div>
          </div>
          <div v-if="metadataSourceSummary" class="metadata-source-summary">
            元信息来源：{{ metadataSourceSummary }}
          </div>
          <div class="info-list grouped-list">
            <div class="info-item list-item">
              <span class="info-label">书名</span>
              <el-input
                v-if="editingInfo"
                v-model="infoEditForm.title"
                class="info-edit-control"
                maxlength="255"
                show-word-limit
                :disabled="savingInfo"
              />
              <span v-else class="info-value">{{ displayBookName(book.title) }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">作者</span>
              <el-input
                v-if="editingInfo"
                v-model="infoEditForm.author"
                class="info-edit-control"
                maxlength="255"
                placeholder="未知作者"
                :disabled="savingInfo"
              />
              <span v-else class="info-value">{{ book.author || '未知' }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">ISBN</span>
              <el-input
                v-if="editingInfo"
                v-model="infoEditForm.isbn"
                class="info-edit-control"
                maxlength="32"
                placeholder="无"
                :disabled="savingInfo"
              />
              <span v-else class="info-value">{{ book.isbn || '无' }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">出版社</span>
              <el-input
                v-if="editingInfo"
                v-model="infoEditForm.publisher"
                class="info-edit-control"
                maxlength="255"
                placeholder="未知出版社"
                :disabled="savingInfo"
              />
              <span v-else class="info-value">{{ book.publisher || '未知' }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">出版日期</span>
              <el-date-picker
                v-if="editingInfo"
                v-model="infoEditForm.publishDate"
                class="info-edit-control info-date-control"
                type="date"
                format="YYYY-MM-DD"
                value-format="YYYY-MM-DD"
                placeholder="选择出版日期"
                clearable
                :disabled="savingInfo"
              />
              <span v-else class="info-value">{{ book.publishDate || '未知' }}</span>
            </div>
            <div v-if="selectedVersionSourceType === 'CRAWLER'" class="info-item list-item">
              <span class="info-label">来源状态</span>
              <span class="info-value">{{ book.sourceBookStatus || '未识别' }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">格式</span>
              <span class="info-value">{{ selectedVersionFormat.toUpperCase() }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">来源</span>
              <span class="info-value">
                {{ formatSourceType(selectedVersionSourceType, selectedVersion?.sourceSiteName) }}
              </span>
            </div>
            <div
              v-if="selectedVersionPath"
              class="info-item list-item"
            >
              <span class="info-label">路径</span>
              <span class="info-value source-path">{{ selectedVersionPath }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">语言</span>
              <el-input
                v-if="editingInfo"
                v-model="infoEditForm.language"
                class="info-edit-control"
                maxlength="50"
                placeholder="例如：zh-CN"
                :disabled="savingInfo"
              />
              <span v-else class="info-value">{{ book.language || '未知' }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">文件大小</span>
              <span class="info-value">{{ formatFileSize(selectedVersion?.fileSize) }}</span>
            </div>
            <div
              v-if="selectedVersion?.chapterCount !== undefined
                && selectedVersion?.chapterCount !== null"
              class="info-item list-item"
            >
              <span class="info-label">章节数</span>
              <span class="info-value">{{ selectedVersion.chapterCount }} 章</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">添加时间</span>
              <span class="info-value">{{ formatDate(book.createdAt) }}</span>
            </div>
            <div class="info-item list-item">
              <span class="info-label">更新时间</span>
              <span class="info-value">{{ formatDate(book.updatedAt) }}</span>
            </div>
          </div>
        </div>

        <!-- 笔记 -->
        <div
          id="detail-panel-notes"
          v-show="activeTab === 'notes'"
          class="tab-content"
          role="tabpanel"
          aria-labelledby="detail-tab-notes"
        >
          <div class="book-notes">
            <div class="notes-header">
              <h3>📝 读书笔记</h3>
              <p class="notes-hint">记录你的阅读心得和感悟</p>
            </div>
            <textarea
              v-model="notes"
              class="textarea"
              rows="8"
              placeholder="在这里写下你的读书笔记..."
            ></textarea>
            <div class="notes-actions">
              <button class="btn btn-primary" @click="handleSaveNotes">
                <span>💾</span>
                <span>保存笔记</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 空状态 -->
    <div v-else class="empty glass">
      <div class="empty-icon">📚</div>
      <p>书籍不存在</p>
      <button class="btn btn-primary" @click="handleDetailBack">返回书库</button>
    </div>

    <BookMetadataOrganizationDialog
      v-if="book && showMetadataOrganization"
      :key="`${book.id}:${selectedVersionId}`"
      :book-id="book.id"
      :ai-configured="metadataOrganizationConfigured"
      :directory-version-id="canPreviewChapterDirectory ? selectedVersionId : null"
      :directory-version-name="selectedVersion?.displayName"
      @close="showMetadataOrganization = false"
      @applied="handleMetadataOrganizationApplied"
      @directory-applied="loadBook"
    />

    <!-- 刮削对话框 -->
    <ScraperDialog
      :book="scraperTargetBook"
      :visible="showScraperDialog"
      @running="scraping = $event"
      @close="showScraperDialog = false"
      @refresh="loadBook"
    />

    <AddToLibraryDialog v-if="book" v-model="showLibraryDialog" :book-ids="[book.id]" />
    <AddToBookListDialog
      :visible="showAddToListDialog"
      :book="book"
      @close="showAddToListDialog = false"
    />

    <el-dialog
      v-model="addVersionDialog"
      title="添加书籍版本"
      width="min(760px, calc(100vw - 32px))"
      append-to-body
      destroy-on-close
      class="add-version-dialog"
      :close-on-click-modal="!uploadingVersion && !importingVersions"
      :close-on-press-escape="!uploadingVersion && !importingVersions"
    >
      <div class="add-version-mode" role="tablist" aria-label="添加版本方式" @keydown="handleAddVersionModeKey">
        <span class="add-version-mode-indicator" :style="{ transform: `translateX(${addVersionMode === 'library' ? 100 : 0}%)` }" />
        <button type="button" role="tab" :aria-selected="addVersionMode === 'upload'" :tabindex="addVersionMode === 'upload' ? 0 : -1" :class="{ active: addVersionMode === 'upload' }" @click="setAddVersionMode('upload')">本地上传</button>
        <button type="button" role="tab" :aria-selected="addVersionMode === 'library'" :tabindex="addVersionMode === 'library' ? 0 : -1" :class="{ active: addVersionMode === 'library' }" @click="setAddVersionMode('library')">从已有书籍选择</button>
      </div>

      <div v-if="addVersionMode === 'upload'" class="version-upload-pane">
        <span class="version-upload-mark" aria-hidden="true">⇧</span>
        <div><strong>选择本地书籍文件</strong><p>支持 TXT、EPUB、PDF、MOBI、AZW3、DOCX、HTML、Markdown 和漫画压缩包。</p></div>
        <button class="btn btn-primary" type="button" :disabled="uploadingVersion" @click="versionFileInput?.click()">{{ uploadingVersion ? '上传中…' : '选择文件' }}</button>
        <input ref="versionFileInput" type="file" hidden accept=".txt,.epub,.pdf,.mobi,.azw3,.docx,.doc,.html,.htm,.md,.cbz,.cbr" :disabled="uploadingVersion" @change="handleVersionUpload" />
      </div>

      <div v-else-if="candidateStep === 'books'" class="version-library-pane">
        <div class="version-candidate-toolbar">
          <el-input v-model="candidateKeyword" clearable placeholder="搜索书名、作者或 ISBN" @keyup.enter="searchVersionCandidates" @clear="searchVersionCandidates" />
          <el-button type="primary" @click="searchVersionCandidates">搜索</el-button>
          <el-button v-if="candidateKeyword" @click="browseAllVersionCandidates">浏览全部</el-button>
        </div>
        <div class="version-candidate-hint"><span>{{ candidateKeyword === book?.title ? '默认展示同名书籍' : '正在浏览书库' }}</span><strong>已选择 {{ selectedCandidateBooks.length }} 本</strong></div>
        <div v-loading="candidateLoading" class="version-candidate-list">
          <button v-for="candidate in versionCandidates" :key="candidate.id" type="button" class="version-candidate" :class="{ selected: isVersionCandidateSelected(candidate.id) }" @click="toggleVersionCandidate(candidate)">
            <el-checkbox :model-value="isVersionCandidateSelected(candidate.id)" tabindex="-1" @click.stop @change="toggleVersionCandidate(candidate)" />
            <span class="version-candidate-cover"><BookCoverPlaceholderText :title="displayBookName(candidate.title)" /></span>
            <span class="version-candidate-info"><strong>{{ displayBookName(candidate.title) }}</strong><small>{{ candidate.author || '未知作者' }} · {{ candidate.format.toUpperCase() }} · {{ candidate.versionCount }} 个版本</small></span>
            <el-tag v-if="candidate.sameTitle" size="small" type="success" effect="plain">同名推荐</el-tag>
          </button>
          <el-empty v-if="!candidateLoading && !versionCandidates.length" :image-size="54" description="没有找到可选书籍" />
        </div>
        <div v-if="candidateTotal" class="version-candidate-pagination"><span>共 {{ candidateTotal }} 本</span><el-pagination v-model:current-page="candidatePage" :page-size="candidatePageSize" :total="candidateTotal" layout="prev, pager, next" small background @current-change="loadVersionCandidates" /></div>
      </div>

      <div v-else class="version-selection-pane">
        <button class="version-selection-back" type="button" @click="candidateStep = 'books'">← 返回选择书籍</button>
        <div class="version-selection-summary"><div><strong>选择要导入的版本</strong><p>已选 {{ selectedImportVersionCount }} 个版本，来自 {{ importSources.length }} 本书。</p></div></div>
        <div class="version-source-list">
          <section v-for="source in importSources" :key="source.book.id" class="version-source-group">
            <header><div><strong>{{ displayBookName(source.book.title) }}</strong><small>{{ source.book.author || '未知作者' }}</small></div><el-checkbox :model-value="source.selectedVersionIds.length === source.versions.length" :indeterminate="source.selectedVersionIds.length > 0 && source.selectedVersionIds.length < source.versions.length" :disabled="sourceHandling === 'MERGE'" @change="toggleAllSourceVersions(source, Boolean($event))">全选</el-checkbox></header>
            <div v-for="version in source.versions" :key="version.id" class="import-version-row" @click="toggleImportVersion(source, version.id, !source.selectedVersionIds.includes(version.id))">
              <el-checkbox :model-value="source.selectedVersionIds.includes(version.id)" :disabled="sourceHandling === 'MERGE'" @click.stop @change="toggleImportVersion(source, version.id, Boolean($event))" />
              <span class="import-version-format">{{ version.format === 'structured' ? '在线' : version.format.toUpperCase() }}</span>
              <span><strong>{{ version.displayName }}</strong><small>{{ formatFileSize(version.fileSize) }}<template v-if="version.chapterCount != null"> · {{ version.chapterCount }} 章</template></small></span>
              <em v-if="version.primaryVersion">原始版本</em>
            </div>
          </section>
        </div>
        <div class="source-handling-panel">
          <div><strong>导入后如何处理原书籍</strong><p>{{ sourceHandling === 'KEEP' ? '复制所选版本，原书籍及其阅读数据保持不变。' : '迁移全部版本及关联数据，原书籍将从书库中消失。' }}</p></div>
          <div class="source-handling-switch" role="radiogroup" aria-label="原书籍处理方式" @keydown="handleSourceHandlingKey">
            <span :style="{ transform: `translateX(${sourceHandling === 'MERGE' ? 100 : 0}%)` }" />
            <button type="button" role="radio" :aria-checked="sourceHandling === 'KEEP'" :tabindex="sourceHandling === 'KEEP' ? 0 : -1" :class="{ active: sourceHandling === 'KEEP' }" @click="sourceHandling = 'KEEP'">保留原书籍</button>
            <button type="button" role="radio" :aria-checked="sourceHandling === 'MERGE'" :tabindex="sourceHandling === 'MERGE' ? 0 : -1" :class="{ active: sourceHandling === 'MERGE' }" @click="selectMergeHandling">合并并移除</button>
          </div>
        </div>
      </div>

      <template #footer>
        <template v-if="addVersionMode === 'library'">
          <el-button :disabled="importingVersions" @click="addVersionDialog = false">取消</el-button>
          <el-button v-if="candidateStep === 'books'" type="primary" :loading="candidateVersionsLoading" :disabled="!selectedCandidateBooks.length" @click="prepareVersionImport">下一步：选择版本</el-button>
          <el-button v-else type="primary" :loading="importingVersions" :disabled="!selectedImportVersionCount" @click="submitVersionImport">{{ sourceHandling === 'MERGE' ? '确认合并' : '导入所选版本' }}</el-button>
        </template>
      </template>
    </el-dialog>

    <el-dialog
      v-model="showCreateTagDialog"
      title="新建标签"
      width="min(440px, calc(100vw - 32px))"
      append-to-body
      destroy-on-close
      :close-on-click-modal="!creatingTag"
      :close-on-press-escape="!creatingTag"
      @closed="resetCreateTagForm"
    >
      <div class="create-tag-form">
        <label class="create-tag-field">
          <span>标签名称</span>
          <el-input
            v-model="newTagForm.name"
            maxlength="30"
            show-word-limit
            placeholder="例如：精品、待读、系列"
            :disabled="creatingTag"
            @keyup.enter="handleCreateTag"
          />
        </label>
        <fieldset class="create-tag-field create-tag-colors">
          <legend>标签颜色</legend>
          <div class="tag-color-palette" role="listbox" aria-label="选择标签颜色">
            <button
              v-for="color in tagPresetColors"
              :key="color"
              class="tag-color-swatch"
              :class="{ selected: newTagForm.color === color }"
              type="button"
              role="option"
              :style="{ backgroundColor: color }"
              :aria-label="color"
              :aria-selected="newTagForm.color === color"
              :disabled="creatingTag"
              @click="newTagForm.color = color"
            >
              <span v-if="newTagForm.color === color" aria-hidden="true">✓</span>
            </button>
          </div>
          <div class="tag-custom-color">
            <input
              v-model="newTagForm.color"
              class="tag-color-picker"
              type="color"
              aria-label="自定义标签颜色"
              :disabled="creatingTag"
            />
            <el-input
              v-model="newTagForm.color"
              maxlength="7"
              aria-label="标签颜色值"
              placeholder="#64748B"
              :disabled="creatingTag"
            />
            <span class="new-tag-preview" :style="newTagPreviewStyle">
              {{ newTagForm.name.trim() || '标签预览' }}
            </span>
          </div>
        </fieldset>
      </div>
      <template #footer>
        <button class="btn" type="button" :disabled="creatingTag" @click="showCreateTagDialog = false">
          取消
        </button>
        <button
          class="btn btn-primary"
          type="button"
          :disabled="creatingTag || !newTagForm.name.trim()"
          @click="handleCreateTag"
        >
          {{ creatingTag ? '创建中...' : '创建并添加' }}
        </button>
      </template>
    </el-dialog>
    <MetadataSearch
      v-model="showMetadataSearch"
      :initial-title="book?.title || ''"
      :initial-author="book?.author || ''"
      :initial-isbn="book?.isbn || ''"
      @apply="applyMetadataCandidate"
    />
    <BookQuickReader ref="quickReader" @closed="refreshQuickReadingProgress" />
  </div>
</template>

<script setup lang="ts">
import BookQuickReader from '@/components/BookQuickReader.vue'
import BookCoverPlaceholderText from '@/components/BookCoverPlaceholderText.vue'
import BookAudiobookPanel from '@/components/audio/BookAudiobookPanel.vue'
import { useBookNameDisplay } from '@/composables/useBookNameDisplay'
import { computed, reactive, ref, onMounted, nextTick, watch } from 'vue'
import BookSeriesPanel from '@/components/BookSeriesPanel.vue'
import MetadataSearch from '@/components/MetadataSearch.vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowDown } from '@element-plus/icons-vue'
import { message, confirm } from '@/utils/message'
import { useBookStore } from '@/stores/book'
import { useCategoryStore } from '@/stores/category'
import { useTagStore } from '@/stores/tag'
import api from '@/utils/api'
import BookMetadataOrganizationDialog from '@/components/BookMetadataOrganizationDialog.vue'
import type { Book } from '@/stores/book'
import { downloadCover } from '@/utils/scraper'
import { getCoverThumbnailUrl } from '@/utils/cover'
import { formatChinaDateTime } from '@/utils/dateTime'
import ScraperDialog from '@/components/ScraperDialog.vue'
import AddToLibraryDialog from '@/components/library/AddToLibraryDialog.vue'
import AddToBookListDialog from '@/components/AddToBookListDialog.vue'
import BookCoverPrivacyButton from '@/components/BookCoverPrivacyButton.vue'
import { shouldLoadBookCover } from '@/utils/imagePrivacy'
import { downloadBookToLocal } from '@/utils/bookDownload'

const { displayBookName } = useBookNameDisplay()

const route = useRoute()
const router = useRouter()
const bookStore = useBookStore()
const categoryStore = useCategoryStore()
const tagStore = useTagStore()

const book = ref<any>(null)
const loading = ref(true)
const notes = ref('')
type DetailTabKey = 'description' | 'versionDescription' | 'toc' | 'bookmarks' | 'info' | 'notes'

const detailTabs: Array<{ key: DetailTabKey; label: string }> = [
  { key: 'description', label: '系列简介' },
  { key: 'versionDescription', label: '版本简介' },
  { key: 'toc', label: '目录' },
  { key: 'bookmarks', label: '书签' },
  { key: 'info', label: '详细信息' },
  { key: 'notes', label: '笔记' },
]
const activeTab = ref<DetailTabKey>('description')
const activeTabIndex = computed(() => Math.max(
  0,
  detailTabs.findIndex(tab => tab.key === activeTab.value),
))
const scraping = ref(false)
const showMetadataOrganization = ref(false)
const metadataOrganizationConfigured = ref(false)

const loadMetadataOrganizationStatus = async () => {
  try {
    const { data } = await api.get<{ configured: boolean }>('/api/books/metadata-organization/status', {
      headers: { 'X-Suppress-Error-Toast': 'true' },
    })
    metadataOrganizationConfigured.value = data.configured
  } catch {
    metadataOrganizationConfigured.value = false
  }
}

const handleMetadataOrganizationApplied = (updatedBook: Book) => {
  showMetadataOrganization.value = false
  if (book.value?.id === updatedBook.id) {
    book.value = updatedBook
    void loadBook()
  }
}
const reparsing = ref(false)
const downloadingCover = ref(false)
const downloadingBook = ref(false)
const uploadingCover = ref(false)
const randomizingCover = ref(false)
const coverInput = ref<HTMLInputElement | null>(null)
const showScraperDialog = ref(false)
const moreActionsOpen = ref(false)
const tocLoading = ref(false)
const tocError = ref('')

interface TocItem {
  index: number
  title: string
  href?: string
  startIndex?: number
  endIndex?: number
  depth?: number
}

interface ReadingProgress {
  currentChapter?: string
  currentChapterTitle?: string
  totalProgress?: number
  lastReadAt?: string
}

interface Bookmark {
  id: number
  title?: string
  excerpt?: string
  chapter?: string
  chapterIndex?: number
  createdAt: string
}

interface BookVersion {
  id: number
  displayName: string
  format: string
  filePath?: string
  sourceType?: string
  sourceSiteName?: string
  fileSize?: number
  fileHash?: string
  primaryVersion: boolean
  selected?: boolean
  lastRead?: boolean
  chapterCount?: number
  description?: string | null
  rewriteProjectId?: number
  rewriteStatus?: string
  sourceVersionId?: number
  createdAt?: string
}

interface VersionCandidate {
  id: number
  title: string
  author?: string
  coverUrl?: string
  format: string
  versionCount: number
  sameTitle: boolean
}

interface VersionImportSource {
  book: VersionCandidate
  versions: BookVersion[]
  selectedVersionIds: number[]
}

const getDetailTabCount = (tab: DetailTabKey) => {
  if (tab === 'toc') return tocItems.value.length
  if (tab === 'bookmarks') return bookmarks.value.length
  return 0
}

const handleDetailTabKeydown = (event: KeyboardEvent, index: number) => {
  let nextIndex: number | null = null
  if (event.key === 'ArrowRight' || event.key === 'ArrowDown') {
    nextIndex = (index + 1) % detailTabs.length
  }
  if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') {
    nextIndex = (index - 1 + detailTabs.length) % detailTabs.length
  }
  if (event.key === 'Home') nextIndex = 0
  if (event.key === 'End') nextIndex = detailTabs.length - 1
  if (nextIndex === null) return

  event.preventDefault()
  activeTab.value = detailTabs[nextIndex].key
  const tabButtons = (event.currentTarget as HTMLButtonElement)
    .parentElement?.querySelectorAll<HTMLButtonElement>('.detail-tab-button')
  tabButtons?.[nextIndex]?.focus()
}

const tocItems = ref<TocItem[]>([])
const readingProgress = ref<ReadingProgress | null>(null)
const bookmarks = ref<Bookmark[]>([])
const bookmarksLoading = ref(false)
const bookmarksError = ref('')
const versions = ref<BookVersion[]>([])
const quickReader = ref<InstanceType<typeof BookQuickReader> | null>(null)
const selectedVersionId = ref<number | null>(null)
const versionSelectionSaving = ref(false)
const uploadingVersion = ref(false)
const addVersionDialog = ref(false)
const addVersionMode = ref<'upload' | 'library'>('upload')
const versionFileInput = ref<HTMLInputElement | null>(null)
const candidateStep = ref<'books' | 'versions'>('books')
const candidateKeyword = ref('')
const candidatePage = ref(1)
const candidatePageSize = 10
const candidateTotal = ref(0)
const candidateLoading = ref(false)
const candidateVersionsLoading = ref(false)
const versionCandidates = ref<VersionCandidate[]>([])
const selectedCandidateBooks = ref<VersionCandidate[]>([])
const importSources = ref<VersionImportSource[]>([])
const sourceHandling = ref<'KEEP' | 'MERGE'>('KEEP')
const importingVersions = ref(false)
const selectedImportVersionCount = computed(() => importSources.value.reduce(
  (total, source) => total + source.selectedVersionIds.length,
  0,
))
const allImportVersionsSelected = computed(() => importSources.value.length > 0
  && importSources.value.every(source => source.versions.length > 0
    && source.selectedVersionIds.length === source.versions.length))
const selectedVersion = computed(() =>
  versions.value.find(version => version.id === selectedVersionId.value) || null,
)
const canQuickRead = computed(() => Boolean(
  selectedVersion.value && !['cbz', 'cbr'].includes(selectedVersion.value.format.toLowerCase()),
))

const independentReaderHref = computed(() => {
  if (!book.value || !canQuickRead.value || selectedVersionId.value === null) return ''
  return router.resolve({
    name: 'Reader',
    params: { id: book.value.id },
    query: {
      versionId: String(selectedVersionId.value),
      quickWindow: '1',
      independentWindow: '1',
    },
  }).href
})

function openQuickReader() {
  if (!book.value || !canQuickRead.value || selectedVersionId.value === null) return
  quickReader.value?.open(book.value, selectedVersionId.value)
}

function refreshQuickReadingProgress(bookId: number) {
  if (book.value?.id === bookId) void loadReadingProgress()
}

const selectedVersionSourceType = computed(() => selectedVersion.value?.sourceType
  || (selectedVersion.value?.primaryVersion ? book.value?.sourceType : 'UPLOAD'))
const selectedVersionPath = computed(() => selectedVersion.value?.filePath
  || (selectedVersion.value?.primaryVersion ? book.value?.sourcePath || book.value?.filePath : ''))
const scraperTargetBook = computed(() => book.value ? {
  id: book.value.id,
  title: book.value.title,
  author: book.value.author,
  versionId: selectedVersionId.value || undefined,
  displayName: selectedVersion.value?.displayName,
} : null)
const selectedVersionFormat = computed(() =>
  selectedVersion.value?.format || book.value?.format || '',
)
const canPreviewChapterDirectory = computed(() => selectedVersionId.value !== null
  && ['txt', 'md', 'epub', 'structured'].includes(selectedVersionFormat.value))
const rewriteStatusLabel = (status?: string) => ({
  ACTIVE: '重写中',
  PAUSED: '重写已暂停',
  ARCHIVED: '重写已归档',
  COMPLETED: '重写已完成',
}[status || ''] || '重写版本')
const metadataSourceSummary = computed(() => {
  const sources = book.value?.metadataSources as Record<string, string> | undefined
  if (!sources) return ''
  return Object.entries(sources)
    .map(([field, source]) => `${metadataFieldName(field)}：${metadataSourceName(source)}`)
    .join(' · ')
})
const tocCurrentPage = ref(1)
const tocPageSize = ref(20)
const tocPageSizeOptions = [20, 50, 100]
const paginatedTocItems = computed(() => {
  const start = (tocCurrentPage.value - 1) * tocPageSize.value
  return tocItems.value.slice(start, start + tocPageSize.value)
})
const currentReadingChapter = computed(() => {
  const title = readingProgress.value?.currentChapterTitle?.trim()
  if (title) return title

  const legacyChapter = readingProgress.value?.currentChapter?.trim()
  if (legacyChapter && !legacyChapter.startsWith('epubcfi(')) return legacyChapter

  return '章节信息将在继续阅读后更新'
})
const hasReadingProgress = computed(() => Boolean(
  readingProgress.value?.lastReadAt
  || readingProgress.value?.currentChapterTitle
  || readingProgress.value?.currentChapter
  || (readingProgress.value?.totalProgress || 0) > 0,
))
// 书单相关
const showLibraryDialog = ref(false)
const showAddToListDialog = ref(false)

// 编辑书名相关
const editingTitle = ref(false)
const editTitleValue = ref('')
const savingTitle = ref(false)
const editingDescriptionTarget = ref<'series' | 'version' | null>(null)
const descriptionEditValue = ref('')
const savingDescription = ref(false)
const descriptionInput = ref<any>(null)
const editingInfo = ref(false)
const savingInfo = ref(false)
const showMetadataSearch = ref(false)
const infoEditForm = reactive({
  title: '',
  author: '',
  isbn: '',
  publisher: '',
  publishDate: '',
  language: '',
})
const selectedTagIds = ref<number[]>([])
const savingTags = ref(false)
const showCreateTagDialog = ref(false)
const creatingTag = ref(false)
const defaultTagColor = '#64748B'
const newTagForm = reactive({ name: '', color: defaultTagColor })
const tagPresetColors = [
  '#64748B', '#EF4444', '#F97316', '#F59E0B', '#22C55E', '#14B8A6',
  '#0EA5E9', '#3B82F6', '#6366F1', '#8B5CF6', '#D946EF', '#EC4899',
]
const newTagPreviewStyle = computed(() => {
  const color = /^#[0-9a-fA-F]{6}$/.test(newTagForm.color)
    ? newTagForm.color
    : defaultTagColor
  return {
    color,
    borderColor: `${color}88`,
    backgroundColor: `${color}16`,
  }
})

const loadBook = async () => {
  const id = Number(route.params.id)
  if (isNaN(id)) {
    loading.value = false
    return
  }

  try {
    book.value = await bookStore.fetchBookById(id)
    if (!book.value.format) {
      const { data } = await api.get(`/api/audiobooks/by-book/${id}`)
      if (data.length) await router.replace(`/audiobooks/${data[0].id}`)
      return
    }
    notes.value = book.value.notes || ''
    selectedTagIds.value = (book.value.tags || []).map((tag: any) => tag.id)
    await loadVersions()
    await Promise.all([loadToc(), loadReadingProgress(), loadBookmarks()])
    syncTocPageToCurrentChapter()
  } catch (error) {
    console.error('Failed to load book:', error)
  } finally {
    loading.value = false
  }
}

const loadVersions = async () => {
  if (!book.value) return
  const response = await api.get(`/api/books/${book.value.id}/versions`)
  versions.value = response.data || []
  const requestedVersionId = Number(route.query.versionId)
  const requestedVersion = versions.value.find(version => version.id === requestedVersionId)
  const currentVersion = versions.value.find(version => version.id === selectedVersionId.value)
  selectedVersionId.value = requestedVersion?.id
    || currentVersion?.id
    || versions.value.find(version => version.lastRead && version.format !== 'cbr')?.id
    || versions.value.find(version => version.selected)?.id
    || versions.value.find(version => version.primaryVersion)?.id
    || versions.value[0]?.id
    || null
  if (requestedVersionId > 0 && !requestedVersion) {
    message.warning('原阅读版本已不可用，请选择其他版本')
  }
  if (requestedVersion && !requestedVersion.selected) {
    await api.put(`/api/books/${book.value.id}/versions/${requestedVersion.id}/selection`)
  }
}

const loadReadingProgress = async () => {
  if (!book.value || !selectedVersionId.value) return
  try {
    const response = await api.get(`/api/reading-progress/book/${book.value.id}`, {
      params: { versionId: selectedVersionId.value },
    })
    readingProgress.value = response.data || null
  } catch (error) {
    readingProgress.value = null
    console.error('Failed to load reading progress:', error)
  }
}

const loadBookmarks = async () => {
  if (!book.value) return
  bookmarksLoading.value = true
  bookmarksError.value = ''
  try {
    const response = await api.get(`/api/books/${book.value.id}/bookmarks`)
    bookmarks.value = response.data || []
  } catch (error: any) {
    bookmarks.value = []
    bookmarksError.value = error.response?.data?.message || '书签读取失败'
  } finally {
    bookmarksLoading.value = false
  }
}

const normalizeBookmarkText = (value?: string) =>
  (value || '').replace(/\s+/g, ' ').trim()

const getBookmarkDisplayName = (bookmark: Bookmark) => {
  const title = normalizeBookmarkText(bookmark.title)
  if (title && title !== '书签') return title

  const excerpt = normalizeBookmarkText(bookmark.excerpt)
  if (excerpt) return excerpt.length > 72 ? `${excerpt.slice(0, 72)}…` : excerpt

  const chapter = normalizeBookmarkText(bookmark.chapter)
  return chapter || '未命名书签'
}

const getBookmarkSecondaryText = (bookmark: Bookmark) => {
  const title = normalizeBookmarkText(bookmark.title)
  const excerpt = normalizeBookmarkText(bookmark.excerpt)
  if (!excerpt || !title || title === '书签') return ''
  return excerpt.length > 110 ? `${excerpt.slice(0, 110)}…` : excerpt
}

const getBookmarkChapterIndex = (bookmark: Bookmark) => {
  if (bookmark.chapterIndex && bookmark.chapterIndex > 0) return bookmark.chapterIndex
  const chapter = normalizeBookmarkText(bookmark.chapter)
  if (!chapter) return undefined
  const index = tocItems.value.findIndex(item => normalizeBookmarkText(item.title) === chapter)
  return index >= 0 ? index + 1 : undefined
}

const getBookmarkChapterLabel = (bookmark: Bookmark) => {
  const chapterIndex = getBookmarkChapterIndex(bookmark)
  if (chapterIndex) return `第 ${chapterIndex} 章`
  return normalizeBookmarkText(bookmark.chapter) || '章节未知'
}

const isCurrentChapter = (chapter: TocItem) => {
  const title = readingProgress.value?.currentChapterTitle
    || (
      readingProgress.value?.currentChapter?.startsWith('epubcfi(')
        ? ''
        : readingProgress.value?.currentChapter
    )
  return Boolean(title && chapter.title.trim() === title.trim())
}

const syncTocPageToCurrentChapter = () => {
  const currentIndex = tocItems.value.findIndex(isCurrentChapter)
  if (currentIndex >= 0) {
    tocCurrentPage.value = Math.floor(currentIndex / tocPageSize.value) + 1
  }
}

const libraryReturnPath = () => {
  const value = typeof route.query.libraryReturn === 'string' ? route.query.libraryReturn : ''
  const libraryId = Number(route.query.libraryId)
  if (!Number.isSafeInteger(libraryId) || libraryId <= 0) return ''
  const path = value.split('?')[0]
  return path === `/libraries/${libraryId}`
    || [`/libraries/${libraryId}/shelf`, `/libraries/${libraryId}/favorites`, `/libraries/${libraryId}/booklists`].includes(path)
    || new RegExp(`^/libraries/${libraryId}/booklists/[1-9][0-9]*$`).test(path)
    ? value : ''
}
const handleDetailBack = () => {
  const target = libraryReturnPath()
  if (target) void router.push(target)
  else router.back()
}

const handleRead = () => {
  if (selectedVersionFormat.value === 'cbz' && selectedVersionId.value) {
    void router.push({
      name: 'ComicReader',
      params: { id: book.value.id, versionId: selectedVersionId.value },
      query: { libraryId: route.query.libraryId, libraryReturn: route.query.libraryReturn },
    })
    return
  }
  router.push({
    path: `/reader/${book.value.id}`,
    query: selectedVersionId.value
      ? { versionId: String(selectedVersionId.value) }
      : undefined,
  })
}

const handleDownloadBook = async () => {
  if (!book.value || !selectedVersionId.value || downloadingBook.value) return
  downloadingBook.value = true
  try {
    await downloadBookToLocal({
      bookId: book.value.id,
      title: book.value.title,
      format: selectedVersionFormat.value,
      versionId: selectedVersionId.value,
    })
    message.success('已开始下载到本地')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍下载失败，请稍后重试')
  } finally {
    downloadingBook.value = false
  }
}

const openFormatConversion = () => {
  if (!book.value || !selectedVersionId.value || selectedVersionFormat.value !== 'txt') return
  router.push({
    path: '/format-conversion',
    query: { bookId: String(book.value.id), versionId: String(selectedVersionId.value) },
  })
}

const openRewrite = () => {
  if (!book.value || !selectedVersionId.value) return
  router.push({
    path: '/rewrite',
    query: {
      bookId: String(book.value.id),
      versionId: String(selectedVersionId.value),
    },
  })
}

const handleBookActionCommand = (command: string) => {
  switch (command) {
    case 'shelf':
      void handleToggleShelf()
      break
    case 'organize-metadata':
      showMetadataOrganization.value = true
      break
    case 'scrape':
      void handleScrape()
      break
    case 'cover':
      void handleDownloadCover()
      break
    case 'reparse-book':
      void handleReparseBook()
      break
    case 'repair':
      router.push(`/books/${book.value?.id}/repair`)
      break
    case 'delete':
      void handleDelete()
      break
  }
}

const loadToc = async () => {
  if (!book.value || !selectedVersionId.value) return
  tocLoading.value = true
  tocError.value = ''
  tocCurrentPage.value = 1
  if (['cbz', 'cbr'].includes(selectedVersionFormat.value)) {
    tocItems.value = []
    tocLoading.value = false
    return
  }
  try {
    const response = await api.get(`/api/books/${book.value.id}/toc`, {
      params: { versionId: selectedVersionId.value },
    })
    tocItems.value = response.data || []
  } catch (error: any) {
    tocItems.value = []
    tocError.value = error.response?.data?.message || '目录读取失败'
  } finally {
    tocLoading.value = false
  }
}

const handleTocPageSizeChange = () => {
  syncTocPageToCurrentChapter()
}

const openChapter = (chapter: TocItem) => {
  const query: Record<string, string> = selectedVersionFormat.value === 'epub' && chapter.href
    ? { chapterHref: chapter.href }
    : { chapterTitle: chapter.title }
  if (selectedVersionId.value) {
    query.versionId = String(selectedVersionId.value)
  }
  router.push({
    path: `/reader/${book.value.id}`,
    query,
  })
}

const selectVersion = async (versionId: number) => {
  if (!book.value || versionSelectionSaving.value || versionId === selectedVersionId.value) return
  versionSelectionSaving.value = true
  try {
    await api.put(`/api/books/${book.value.id}/versions/${versionId}/selection`)
    selectedVersionId.value = versionId
    readingProgress.value = null
    await router.replace({
      query: { ...route.query, versionId: String(versionId) },
    })
    await Promise.all([loadToc(), loadReadingProgress()])
    syncTocPageToCurrentChapter()
  } catch {
    message.error('版本选择保存失败，请重试')
  } finally {
    versionSelectionSaving.value = false
  }
}

const openAddVersionDialog = () => {
  addVersionMode.value = 'upload'
  candidateStep.value = 'books'
  candidateKeyword.value = book.value?.title || ''
  candidatePage.value = 1
  candidateTotal.value = 0
  versionCandidates.value = []
  selectedCandidateBooks.value = []
  importSources.value = []
  sourceHandling.value = 'KEEP'
  addVersionDialog.value = true
}

const setAddVersionMode = (mode: 'upload' | 'library') => {
  addVersionMode.value = mode
  if (mode === 'library' && !versionCandidates.value.length && !candidateLoading.value) {
    void loadVersionCandidates()
  }
}

const handleAddVersionModeKey = (event: KeyboardEvent) => {
  if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return
  event.preventDefault()
  setAddVersionMode(event.key === 'ArrowLeft' || event.key === 'Home' ? 'upload' : 'library')
  requestAnimationFrame(() => document.querySelector<HTMLButtonElement>(
    `.add-version-mode button:nth-of-type(${addVersionMode.value === 'upload' ? 1 : 2})`,
  )?.focus())
}

const loadVersionCandidates = async () => {
  if (!book.value) return
  candidateLoading.value = true
  try {
    const { data } = await api.get(`/api/books/${book.value.id}/versions/candidates`, {
      params: {
        page: candidatePage.value - 1,
        size: candidatePageSize,
        keyword: candidateKeyword.value.trim() || undefined,
      },
    })
    versionCandidates.value = data.content || []
    candidateTotal.value = data.totalElements || 0
  } catch (error: any) {
    message.error(error.response?.data?.message || '备选书籍加载失败')
  } finally {
    candidateLoading.value = false
  }
}

const searchVersionCandidates = async () => {
  candidatePage.value = 1
  await loadVersionCandidates()
}

const browseAllVersionCandidates = async () => {
  candidateKeyword.value = ''
  candidatePage.value = 1
  await loadVersionCandidates()
}

const isVersionCandidateSelected = (bookId: number) =>
  selectedCandidateBooks.value.some(candidate => candidate.id === bookId)

const toggleVersionCandidate = (candidate: VersionCandidate) => {
  selectedCandidateBooks.value = isVersionCandidateSelected(candidate.id)
    ? selectedCandidateBooks.value.filter(item => item.id !== candidate.id)
    : [...selectedCandidateBooks.value, candidate]
}

const prepareVersionImport = async () => {
  if (!selectedCandidateBooks.value.length) return
  candidateVersionsLoading.value = true
  try {
    importSources.value = await Promise.all(selectedCandidateBooks.value.map(async candidate => {
      const { data } = await api.get<BookVersion[]>(`/api/books/${candidate.id}/versions`)
      const sourceVersions = data || []
      return {
        book: candidate,
        versions: sourceVersions,
        selectedVersionIds: sourceVersions.map(version => version.id),
      }
    }))
    sourceHandling.value = 'KEEP'
    candidateStep.value = 'versions'
  } catch (error: any) {
    message.error(error.response?.data?.message || '备选版本加载失败')
  } finally {
    candidateVersionsLoading.value = false
  }
}

const toggleAllSourceVersions = (source: VersionImportSource, selected: boolean) => {
  source.selectedVersionIds = selected ? source.versions.map(version => version.id) : []
}

const toggleImportVersion = (
  source: VersionImportSource,
  versionId: number,
  selected: boolean,
) => {
  if (sourceHandling.value === 'MERGE') return
  source.selectedVersionIds = selected
    ? [...source.selectedVersionIds.filter(id => id !== versionId), versionId]
    : source.selectedVersionIds.filter(id => id !== versionId)
}

const selectMergeHandling = () => {
  if (!allImportVersionsSelected.value) {
    message.warning('合并并移除原书籍时，需要勾选每本备选书籍的全部版本')
    return
  }
  sourceHandling.value = 'MERGE'
}

const handleSourceHandlingKey = (event: KeyboardEvent) => {
  if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return
  event.preventDefault()
  if (event.key === 'ArrowLeft' || event.key === 'Home') sourceHandling.value = 'KEEP'
  else selectMergeHandling()
  requestAnimationFrame(() => document.querySelector<HTMLButtonElement>(
    `.source-handling-switch button:nth-of-type(${sourceHandling.value === 'KEEP' ? 1 : 2})`,
  )?.focus())
}

const submitVersionImport = async () => {
  if (!book.value || !selectedImportVersionCount.value) return
  if (sourceHandling.value === 'MERGE') {
    const approved = await confirm(
      `确定将 ${importSources.value.length} 本书完整合并到《${displayBookName(book.value.title)}》吗？\n\n合并后原书籍会从书库中消失，版本、阅读进度、书签、批注和书单关联会迁移到当前书籍。`,
    )
    if (!approved) return
  }
  importingVersions.value = true
  try {
    await api.post(`/api/books/${book.value.id}/versions/import`, {
      sourceHandling: sourceHandling.value,
      sources: importSources.value
        .filter(source => source.selectedVersionIds.length)
        .map(source => ({
          bookId: source.book.id,
          versionIds: source.selectedVersionIds,
        })),
    })
    const count = selectedImportVersionCount.value
    addVersionDialog.value = false
    await loadBook()
    message.success(sourceHandling.value === 'MERGE'
      ? `已合并 ${importSources.value.length} 本书，共导入 ${count} 个版本`
      : `已导入 ${count} 个版本，原书籍已保留`)
  } catch (error: any) {
    message.error(error.response?.data?.message || '版本导入失败')
  } finally {
    importingVersions.value = false
  }
}

const handleVersionUpload = async (event: Event) => {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file || !book.value) return

  uploadingVersion.value = true
  try {
    const formData = new FormData()
    formData.append('file', file)
    const response = await api.post(
      `/api/books/${book.value.id}/versions`,
      formData,
    )
    await loadVersions()
    await selectVersion(response.data.id)
    addVersionDialog.value = false
    message.success('新版本已添加')
  } catch (error: any) {
    message.error(error.response?.data?.message || '版本上传失败')
  } finally {
    uploadingVersion.value = false
    input.value = ''
  }
}

const deleteVersion = async (version: BookVersion) => {
  const approved = await confirm(
    `确定移除版本“${version.displayName}”吗？\n\n只移除版本记录，不会删除原始文件。`,
  )
  if (!approved || !book.value) return

  try {
    await api.delete(`/api/books/${book.value.id}/versions/${version.id}`)
    const wasSelected = version.id === selectedVersionId.value
    await loadVersions()
    if (wasSelected && selectedVersionId.value) {
      await router.replace({
        query: { ...route.query, versionId: String(selectedVersionId.value) },
      })
      readingProgress.value = null
      await Promise.all([loadToc(), loadReadingProgress()])
      syncTocPageToCurrentChapter()
    }
    message.success('版本已移除')
  } catch (error: any) {
    message.error(error.response?.data?.message || '移除版本失败')
  }
}

const handleToggleFavorite = async () => {
  try {
    book.value = await bookStore.toggleFavorite(book.value.id)
    message.success('操作成功')
  } catch (error) {
    message.error('操作失败')
  }
}

const handleToggleWanted = async () => {
  try {
    book.value = await bookStore.toggleWanted(book.value.id)
    message.success('操作成功')
  } catch (error) {
    message.error('操作失败')
  }
}

const handleToggleShelf = async () => {
  try {
    book.value = book.value.onShelf
      ? await bookStore.removeFromShelf(book.value.id)
      : await bookStore.addToShelf(book.value.id)
    message.success(book.value.onShelf ? '已加入书架' : '已移出书架')
  } catch (error) {
    message.error('书架操作失败')
  }
}

const handleCategoryChange = async (value: number | string) => {
  try {
    book.value = await bookStore.updateBookCategory(
      book.value.id,
      value ? Number(value) : undefined,
    )
    message.success('分类已更新')
  } catch {
    message.error('分类更新失败')
  }
}

const handleTagsChange = async () => {
  const previousIds = (book.value.tags || []).map((tag: any) => tag.id)
  savingTags.value = true
  try {
    book.value = await bookStore.updateBookTags(book.value.id, selectedTagIds.value)
    selectedTagIds.value = (book.value.tags || []).map((tag: any) => tag.id)
    message.success('标签已更新')
    await tagStore.fetchTags()
  } catch (error: any) {
    selectedTagIds.value = previousIds
    message.error(error.response?.data?.message || '标签更新失败')
  } finally {
    savingTags.value = false
  }
}

const resetCreateTagForm = () => {
  newTagForm.name = ''
  newTagForm.color = defaultTagColor
}

const openCreateTagDialog = () => {
  resetCreateTagForm()
  showCreateTagDialog.value = true
}

const handleCreateTag = async () => {
  const name = newTagForm.name.trim()
  if (!name || creatingTag.value || !book.value) return
  if (!/^#[0-9a-fA-F]{6}$/.test(newTagForm.color)) {
    message.warning('请输入正确的颜色值，例如 #64748B')
    return
  }

  creatingTag.value = true
  try {
    const createdTag = await tagStore.createTag(name, newTagForm.color.toUpperCase())
    const nextTagIds = Array.from(new Set([...selectedTagIds.value, createdTag.id]))
    try {
      book.value = await bookStore.updateBookTags(book.value.id, nextTagIds)
      selectedTagIds.value = (book.value.tags || []).map((tag: any) => tag.id)
      await tagStore.fetchTags()
      message.success(`已新建并添加标签“${createdTag.name}”`)
    } catch (error: any) {
      await tagStore.fetchTags()
      message.warning(error.response?.data?.message || '标签已新建，但添加到当前书籍失败')
    }
    showCreateTagDialog.value = false
  } catch (error: any) {
    message.error(error.response?.data?.message || '标签创建失败，名称可能已存在')
  } finally {
    creatingTag.value = false
  }
}

const handleDelete = async () => {
  const result = await confirm(
    '确定将这本书移入回收站吗？\n\nNAS 上的原始文件不会被删除或移动，可随时恢复。',
    '移入回收站',
  )
  if (result) {
    try {
      await bookStore.deleteBook(book.value.id)
      message.success('已移入回收站')
      router.push('/books')
    } catch (error) {
      message.error('移入回收站失败')
    }
  }
}

const setRating = async (rating: number) => {
  try {
    book.value.rating = rating
    await bookStore.updateBookMetadata(book.value.id, { rating })
    message.success('评分已更新')
  } catch (error) {
    message.error('评分更新失败')
  }
}

const handleSaveNotes = async () => {
  try {
    const token = localStorage.getItem('token')
    const response = await fetch(`/api/books/${book.value.id}/notes`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`
      },
      body: JSON.stringify({ notes: notes.value })
    })
    const result = await response.json()
    if (result.success) {
      message.success('笔记保存成功')
    } else {
      message.error(result.message || '保存失败')
    }
  } catch (error) {
    message.error('保存失败')
  }
}

const handleScrape = () => {
  if (!book.value || scraping.value) return
  showScraperDialog.value = true
}

// 编辑书名
const startEditTitle = () => {
  editTitleValue.value = book.value.title
  editingTitle.value = true
}

const cancelEditTitle = () => {
  editingTitle.value = false
  editTitleValue.value = ''
}

const saveTitle = async () => {
  if (!editTitleValue.value.trim()) {
    message.error('书名不能为空')
    return
  }

  if (editTitleValue.value === book.value.title) {
    editingTitle.value = false
    return
  }

  savingTitle.value = true
  try {
    const updatedBook = await bookStore.updateBookMetadata(book.value.id, {
      title: editTitleValue.value.trim()
    })
    book.value = updatedBook
    editingTitle.value = false
    message.success('书名修改成功')
  } catch (error) {
    message.error('书名修改失败')
  } finally {
    savingTitle.value = false
  }
}

const currentDescription = (target: 'series' | 'version') =>
  target === 'series' ? book.value?.description || '' : selectedVersion.value?.description || ''

const startEditDescription = async (target: 'series' | 'version') => {
  if (target === 'version' && !selectedVersion.value) return
  descriptionEditValue.value = currentDescription(target)
  editingDescriptionTarget.value = target
  await nextTick()
  descriptionInput.value?.focus()
}

const cancelEditDescription = () => {
  if (editingDescriptionTarget.value) {
    descriptionEditValue.value = currentDescription(editingDescriptionTarget.value)
  }
  editingDescriptionTarget.value = null
}

const saveDescription = async () => {
  const target = editingDescriptionTarget.value
  if (!book.value || !target || savingDescription.value) return

  const description = descriptionEditValue.value.trim()
  if (description === currentDescription(target).trim()) {
    editingDescriptionTarget.value = null
    return
  }

  savingDescription.value = true
  try {
    if (target === 'series') {
      book.value = await bookStore.updateBookMetadata(book.value.id, { description })
    } else if (selectedVersion.value) {
      const { data } = await api.put<BookVersion>(
        `/api/books/${book.value.id}/versions/${selectedVersion.value.id}/description`,
        { description },
      )
      versions.value = versions.value.map(version => version.id === data.id ? data : version)
    }
    descriptionEditValue.value = description
    editingDescriptionTarget.value = null
    message.success(description ? `${target === 'series' ? '系列' : '版本'}简介已保存` : '简介已清除')
  } catch (error: any) {
    message.error(error.response?.data?.message || '简介保存失败')
  } finally {
    savingDescription.value = false
  }
}

watch(selectedVersionId, (nextVersionId, previousVersionId) => {
  if (nextVersionId !== previousVersionId && editingDescriptionTarget.value === 'version') {
    cancelEditDescription()
  }
})

const hydrateInfoEditForm = () => {
  if (!book.value) return
  Object.assign(infoEditForm, {
    title: book.value.title || '',
    author: book.value.author || '',
    isbn: book.value.isbn || '',
    publisher: book.value.publisher || '',
    publishDate: book.value.publishDate || '',
    language: book.value.language || '',
  })
}

const startEditInfo = () => {
  hydrateInfoEditForm()
  editingInfo.value = true
}

const cancelEditInfo = () => {
  hydrateInfoEditForm()
  editingInfo.value = false
}

const saveInfo = async () => {
  const title = infoEditForm.title.trim()
  if (!title) {
    message.warning('书名不能为空')
    return
  }

  savingInfo.value = true
  try {
    book.value = await bookStore.updateBookMetadata(book.value.id, {
      title,
      author: infoEditForm.author.trim(),
      isbn: infoEditForm.isbn.trim(),
      publisher: infoEditForm.publisher.trim(),
      publishDate: String(infoEditForm.publishDate || '').trim(),
      language: infoEditForm.language.trim(),
    })
    editingInfo.value = false
    hydrateInfoEditForm()
    message.success('书籍详细信息已保存')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍详细信息保存失败')
  } finally {
    savingInfo.value = false
  }
}

const applyMetadataCandidate = async (metadata: Record<string, any>) => {
  if (!book.value) return
  try {
    book.value = await bookStore.updateBookMetadata(book.value.id, {
      title: metadata.title || undefined,
      author: metadata.author || undefined,
      isbn: metadata.isbn || undefined,
      publisher: metadata.publisher || undefined,
      publishDate: metadata.publishDate || undefined,
      description: metadata.description || undefined,
      coverUrl: metadata.coverUrl || undefined,
      language: metadata.language || undefined,
      rating: metadata.rating == null ? undefined : Number(metadata.rating),
      metadataSource: metadata.source || 'unknown',
    })
    if (metadata.coverUrl?.startsWith('http')) {
      await downloadCover(book.value.id)
      await loadBook()
    }
    message.success(`已应用 ${metadataSourceName(metadata.source)} 元信息`)
  } catch (error: any) {
    message.error(error.response?.data?.message || '应用元信息失败')
  }
}

const metadataFieldName = (field: string) => ({
  title: '书名', author: '作者', isbn: 'ISBN', publisher: '出版社',
  publishDate: '出版日期', description: '简介', coverUrl: '封面',
  language: '语言', rating: '评分', tags: '标签', category: '分类',
  seriesName: '系列', seriesIndex: '卷序',
} as Record<string, string>)[field] || field

const metadataSourceName = (source?: string) => ({
  douban: '豆瓣', openlibrary: 'Open Library',
  '豆瓣读书': '豆瓣', '京东读书': '京东读书',
  'Google Books': 'Google Books', embedded: '文件内嵌信息',
  filename: '文件名', manual: '手动编辑',
} as Record<string, string>)[source || ''] || source || '未知来源'

const handleDownloadCover = async () => {
  if (!book.value) return

  downloadingCover.value = true
  try {
    const result = await downloadCover(book.value.id)
    if (result.success) {
      message.success('封面下载成功')
      // 刷新书籍数据
      await loadBook()
    } else {
      message.error(result.message || '封面下载失败')
    }
  } catch (error: any) {
    message.error(error.response?.data?.message || '封面下载失败')
  } finally {
    downloadingCover.value = false
  }
}

const handleCoverUpload = async (event: Event) => {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file || !book.value) return

  if (!['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)) {
    message.warning('仅支持 JPG、PNG、WebP 或 GIF 图片')
    input.value = ''
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    message.warning('封面图片不能超过10MB')
    input.value = ''
    return
  }

  uploadingCover.value = true
  try {
    book.value = await bookStore.uploadBookCover(book.value.id, file)
    message.success('书籍封面修改成功')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍封面修改失败')
  } finally {
    uploadingCover.value = false
    input.value = ''
  }
}

const handleRandomCover = async () => {
  if (!book.value) return
  randomizingCover.value = true
  try {
    book.value = await bookStore.randomizeBookCover(book.value.id)
    message.success('已随机更换书籍封面')
  } catch (error: any) {
    message.warning(error.response?.data?.message || '随机封面失败')
  } finally {
    randomizingCover.value = false
  }
}

const handleReparseBook = async () => {
  if (!book.value || !selectedVersion.value?.primaryVersion) return
  reparsing.value = true
  try {
    const result = await bookStore.reparseBook(book.value.id)
    await loadBook()
    message.success(result.message || '书籍重新解析完成')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍重新解析失败')
  } finally {
    reparsing.value = false
  }
}

const formatFileSize = (bytes?: number) => {
  if (!bytes) return '未知'
  const units = ['B', 'KB', 'MB', 'GB']
  let size = bytes
  let unitIndex = 0
  while (size >= 1024 && unitIndex < units.length - 1) {
    size /= 1024
    unitIndex++
  }
  return `${size.toFixed(2)} ${units[unitIndex]}`
}

const formatSourceType = (
  sourceType?: string,
  sourceSiteName?: string,
) => {
  if (sourceType === 'UPLOAD') return '上传'
  if (sourceType === 'DIRECTORY_SCAN') return '目录扫描'
  if (sourceType === 'CRAWLER') return sourceSiteName ? `网站采集 · ${sourceSiteName}` : '网站采集'
  if (sourceType === 'LIBRARY_VERSION_IMPORT') return '导入版本'
  return '未知'
}

const formatDate = (dateStr?: string) => {
  if (!dateStr) return '未知'
  return formatChinaDateTime(dateStr)
}

onMounted(() => {
  loadBook()
  void loadMetadataOrganizationStatus()
  categoryStore.refresh()
  tagStore.fetchTags()
})
</script>

<style scoped>
.book-detail-view {
  max-width: 1580px;
  margin: 0 auto;
  padding: 18px 20px 40px;
}

.category-select {
  min-width: 180px;
}

.detail-tabs-scroll {
  margin-bottom: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.detail-tabs-scroll::-webkit-scrollbar {
  display: none;
}

.detail-segmented-tabs {
  --detail-tab-count: 5;
  --detail-tab-index: 0;
  position: relative;
  isolation: isolate;
  display: grid;
  grid-template-columns: repeat(var(--detail-tab-count), minmax(0, 1fr));
  min-width: 540px;
  padding: 7px 10px 0;
  border: 0;
  border-bottom: 1px solid var(--border-color-light);
  border-radius: 0;
  background: transparent;
  box-shadow: none;
  backdrop-filter: blur(24px) saturate(180%);
  -webkit-backdrop-filter: blur(24px) saturate(180%);
}

.detail-tab-slider {
  position: absolute;
  z-index: -1;
  top: 7px;
  bottom: 0;
  left: 10px;
  width: calc((100% - 20px) / var(--detail-tab-count));
  border: 0;
  border-bottom: 3px solid var(--primary);
  border-radius: 14px 14px 0 0;
  background: linear-gradient(180deg, var(--primary-alpha-10), rgba(255, 255, 255, 0));
  box-shadow: none;
  transform: translateX(calc(var(--detail-tab-index) * 100%));
  transition: transform 360ms cubic-bezier(0.22, 1, 0.36, 1);
}

.detail-tab-slider::after {
  display: none;
}

.detail-tab-button {
  position: relative;
  display: flex;
  min-width: 0;
  min-height: 52px;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 8px 12px;
  border: 0;
  border-radius: 13px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: color 180ms ease, background-color 180ms ease;
}

.detail-tab-button:hover:not(.active) {
  background: rgba(255, 255, 255, 0.2);
  color: var(--text-primary);
}

.detail-tab-button.active {
  color: var(--primary);
  font-weight: 700;
}

.detail-tab-button:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: -2px;
}

:global(html[data-theme="macos26"]) .detail-segmented-tabs {
  border-bottom-color: var(--border-color-light);
  background: transparent;
  box-shadow: none;
}

:global(html[data-theme="macos26"]) .detail-tab-slider {
  background: linear-gradient(180deg, var(--primary-alpha-10), rgba(255, 255, 255, 0));
  box-shadow: none;
}

.tab-count {
  min-width: 20px;
  padding: 1px 6px;
  border-radius: 999px;
  color: var(--primary);
  font-size: 11px;
  background: var(--primary-alpha-10);
}

.toc-loading,
.toc-empty {
  display: flex;
  min-height: 180px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 10px;
  color: var(--text-secondary);
}

.toc-empty p {
  margin: 0;
}

.toc-empty-icon {
  font-size: 34px;
}

.toc-empty-hint {
  font-size: 12px;
}

.book-toc {
  overflow: hidden;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  background: var(--surface-card);
}

.toc-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border-bottom: 1px solid var(--border-color);
  color: var(--text-secondary);
  font-size: 13px;
}

.toc-summary span:first-child {
  color: var(--text-primary);
  font-size: 15px;
  font-weight: 600;
}

.toc-row {
  display: grid;
  width: 100%;
  grid-template-columns: 42px minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  padding-top: 13px;
  padding-right: 18px;
  padding-bottom: 13px;
  border: none;
  border-bottom: 1px solid var(--border-color-light);
  color: var(--text-primary);
  text-align: left;
  background: transparent;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.toc-row:last-child {
  border-bottom: none;
}

.toc-row:hover {
  color: var(--primary);
  background: var(--primary-alpha-10);
}

.toc-row.is-current {
  color: var(--primary);
  background: var(--primary-alpha-10);
}

.toc-row.is-current .toc-title {
  font-weight: 600;
}

.toc-row.is-current .toc-read-action {
  opacity: 1;
  transform: translateX(0);
}

.toc-number {
  color: var(--text-tertiary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.toc-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.toc-read-action {
  color: var(--text-secondary);
  font-size: 12px;
  opacity: 0;
  transform: translateX(-4px);
  transition: opacity 0.15s ease, transform 0.15s ease;
}

.toc-row:hover .toc-read-action {
  opacity: 1;
  transform: translateX(0);
}

.toc-pagination {
  display: flex;
  justify-content: flex-end;
  padding: 16px 18px;
  border-top: 1px solid var(--border-color);
  overflow-x: auto;
}

.toc-pagination :deep(.el-pagination) {
  flex-shrink: 0;
}

.book-tag-select {
  width: 240px;
}

.tag-option-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  margin-right: 8px;
  border-radius: 50%;
}

.tag-manage-link {
  padding: 4px 8px;
  white-space: nowrap;
}

.create-tag-form {
  display: grid;
  gap: 20px;
}

.create-tag-field {
  display: grid;
  min-width: 0;
  gap: 9px;
  margin: 0;
  padding: 0;
  border: 0;
  color: var(--text-primary);
  font-size: 14px;
  font-weight: 600;
}

.create-tag-colors legend {
  margin-bottom: 9px;
  padding: 0;
}

.tag-color-palette {
  display: grid;
  grid-template-columns: repeat(6, 32px);
  gap: 10px;
}

.tag-color-swatch {
  display: grid;
  width: 32px;
  height: 32px;
  padding: 0;
  place-items: center;
  border: 2px solid transparent;
  border-radius: 8px;
  color: white;
  cursor: pointer;
  font-weight: 700;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.35);
}

.tag-color-swatch:hover:not(:disabled),
.tag-color-swatch.selected {
  border-color: var(--text-primary);
}

.tag-color-swatch:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: 2px;
}

.tag-custom-color {
  display: grid;
  grid-template-columns: 42px minmax(110px, 1fr) auto;
  align-items: center;
  gap: 10px;
  margin-top: 4px;
}

.tag-color-picker {
  width: 42px;
  height: 32px;
  padding: 2px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-sm);
  background: var(--surface-card);
  cursor: pointer;
}

.new-tag-preview {
  display: inline-flex;
  max-width: 140px;
  overflow: hidden;
  align-items: center;
  padding: 4px 10px;
  border: 1px solid;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 加载中和空状态 */
.loading,
.empty {
  text-align: center;
  padding: var(--spacing-xl) var(--spacing-lg);
  background: var(--surface-card);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  color: var(--text-secondary);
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

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.empty-icon {
  font-size: 64px;
  margin-bottom: var(--spacing-md);
  opacity: 0.5;
}

/* 书籍内容 */
.book-content {
  padding: 24px;
  border: 1px solid var(--border-color-light);
  border-radius: 24px;
  background: color-mix(in srgb, var(--surface-card) 92%, var(--bg-secondary));
  box-shadow: 0 18px 48px rgba(45, 65, 98, 0.06);
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
}

.detail-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--spacing-md);
  margin-bottom: 18px;
}

.detail-breadcrumb {
  display: inline-flex;
  min-width: 0;
  align-items: center;
  gap: 12px;
  color: var(--text-tertiary);
  font-size: 13px;
}

.breadcrumb-separator {
  color: var(--border-color);
}

.breadcrumb-current {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-toolbar-actions {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
}

.back-btn {
  display: inline-flex;
  align-items: center;
  gap: var(--spacing-xs);
  padding: 8px 0;
  border: none;
  border-radius: 0;
  background: transparent;
  color: var(--text-primary);
  font-size: var(--font-size-base);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.back-btn:hover {
  background: transparent;
  color: var(--primary);
}

.more-actions-button {
  min-width: 116px;
  gap: 7px;
  white-space: nowrap;
}

.more-actions-arrow {
  width: 13px;
  height: 13px;
  flex: 0 0 13px;
  color: var(--text-secondary);
  transition: transform var(--transition-fast), color var(--transition-fast);
}

.more-actions-button:hover .more-actions-arrow,
.more-actions-arrow.is-open {
  color: currentColor;
}

.more-actions-arrow.is-open {
  transform: rotate(180deg);
}

.danger-menu-item {
  color: var(--danger);
}

.book-hero {
  display: grid;
  grid-template-columns: 230px minmax(390px, 1fr) minmax(300px, 360px);
  align-items: start;
  gap: clamp(26px, 3vw, 48px);
  padding: 0 4px 30px;
}

.cover-column {
  display: grid;
  gap: 16px;
}

.book-cover {
  position: relative;
  width: 230px;
  height: 326px;
  border: 1px solid color-mix(in srgb, var(--border-color) 72%, transparent);
  border-radius: 14px;
  overflow: hidden;
  box-shadow: var(--shadow-lg);
}

.cover-action-row {
  display: grid;
  width: 230px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 7px;
}

.cover-visibility-note {
  grid-column: 1 / -1;
  color: var(--text-secondary);
  font-size: 10px;
  line-height: 1.6;
  text-align: center;
}

.cover-action-button {
  display: flex;
  min-width: 0;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding-right: 8px;
  padding-left: 8px;
  border-color: var(--primary-alpha-20);
  background: var(--surface-card);
  color: var(--primary);
  font-size: 12px;
  font-weight: 600;
}

.cover-action-button:hover:not(:disabled) {
  border-color: var(--primary);
  background: var(--primary-alpha-10);
}

.cover-file-input {
  display: none;
}

.cover-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: filter 0.2s ease, transform 0.2s ease;
}

.cover-image.is-hidden {
  filter: blur(18px);
  transform: scale(1.12);
}

.no-cover {
  width: 100%;
  height: 100%;
  background: var(--primary-gradient);
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-size: 72px;
  font-weight: 600;
}

.book-summary {
  min-width: 0;
  padding-top: 8px;
}

.book-meta-path {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-bottom: 12px;
  color: var(--text-tertiary);
  font-size: 12px;
}

.book-title-wrapper {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 10px;
}

.book-title {
  overflow-wrap: anywhere;
  font-size: clamp(34px, 3.5vw, 52px);
  font-weight: 760;
  color: var(--text-primary);
  margin: 0;
  line-height: 1.15;
  letter-spacing: -0.025em;
}

.btn-edit-title {
  flex-shrink: 0;
  margin-top: 8px;
  padding: 4px 8px;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--text-tertiary);
  cursor: pointer;
  font-size: 12px;
  transition: all var(--transition-fast);
}

.btn-edit-title:hover {
  border-color: var(--border-color);
  background: var(--bg-secondary);
  color: var(--text-primary);
}

.title-edit-group {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: var(--spacing-sm);
}

.title-edit-input {
  width: 100%;
  padding: 8px 12px;
  font-size: var(--font-size-2xl);
  font-weight: 600;
  border: 2px solid var(--primary);
  border-radius: var(--radius-md);
  background: var(--bg-primary);
  color: var(--text-primary);
  outline: none;
}

.title-edit-input:focus {
  border-color: var(--primary);
  box-shadow: 0 0 0 3px var(--primary-alpha-20);
}

.title-edit-actions {
  display: flex;
  gap: var(--spacing-sm);
}

.btn-sm {
  padding: 6px 16px;
  font-size: var(--font-size-sm);
}

.book-byline {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
  min-height: 24px;
  margin-bottom: 14px;
  color: var(--text-secondary);
}

.book-byline strong {
  color: var(--text-primary);
  font-size: 16px;
}

.book-byline span {
  position: relative;
  font-size: 13px;
}

.book-byline span::before {
  position: absolute;
  left: -10px;
  color: var(--text-tertiary);
  content: "·";
}

.book-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-bottom: 20px;
}

.detail-badge {
  padding: 4px 9px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-full);
  background: var(--surface-card);
  color: var(--text-secondary);
  font-size: 11px;
}

.detail-badge.primary {
  border-color: var(--primary-alpha-30);
  background: var(--primary-alpha-10);
  color: var(--primary);
  font-weight: 700;
}

.current-reading-card {
  max-width: 620px;
  margin-bottom: 20px;
  padding: 14px 16px;
  border: 1px solid var(--primary-alpha-20);
  border-radius: var(--radius-lg);
  background: var(--primary-alpha-10);
}

.current-reading-content {
  display: grid;
  min-width: 0;
  gap: 7px;
}

.current-reading-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--text-secondary);
  font-size: 12px;
}

.current-reading-heading strong {
  color: var(--primary);
  font-variant-numeric: tabular-nums;
}

.current-reading-title {
  overflow: hidden;
  color: var(--text-primary);
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.primary-actions {
  display: flex;
  align-items: stretch;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 22px;
}

.btn-large {
  padding: 12px 24px;
  font-size: 16px;
}

.read-button {
  min-width: 152px;
  justify-content: center;
}

.state-button {
  min-width: 92px;
  justify-content: center;
}

.state-button.active {
  border-color: var(--primary-alpha-30);
  background: var(--primary-alpha-10);
  color: var(--primary);
}

.organization-panel {
  display: grid;
  grid-template-columns: 1fr;
  gap: 10px;
  padding: 14px 0 18px;
  border-bottom: 1px solid var(--border-color-light);
}

.organization-row {
  display: grid;
  min-width: 0;
  grid-template-columns: 22px 52px minmax(0, 1fr);
  align-items: center;
  gap: 7px;
}

.organization-icon {
  color: var(--text-secondary);
  text-align: center;
}

.organization-label {
  flex-shrink: 0;
  color: var(--text-secondary);
  font-size: 13px;
  font-weight: 600;
}

.organization-row .category-select,
.organization-row .book-tag-select {
  min-width: 0;
  flex: 1;
  width: auto;
}

.organization-row .tag-manage-link {
  grid-column: 3;
  justify-self: start;
  padding: 2px 0;
  font-size: 11px;
}

.book-side-card {
  min-width: 0;
  padding: 20px 22px;
  border: 1px solid var(--border-color-light);
  border-radius: 18px;
  background: color-mix(in srgb, var(--surface-card) 94%, transparent);
  box-shadow: 0 12px 32px rgba(45, 65, 98, 0.07);
}

.book-side-card :deep(.series-panel) {
  margin: 0;
  padding: 0 0 16px;
  border: 0;
  border-bottom: 1px solid var(--border-color-light);
  border-radius: 0;
}

.book-side-card :deep(.series-heading) {
  align-items: flex-start;
}

.book-side-card :deep(.eyebrow) {
  color: var(--text-primary);
  font-size: 15px;
  font-weight: 700;
}

.book-side-card :deep(.series-heading p) {
  margin-top: 11px;
  padding: 12px;
  border-radius: 12px;
  background: var(--primary-alpha-10);
  line-height: 1.6;
}

.side-book-info {
  padding-top: 18px;
}

.side-book-info h2 {
  margin: 0 0 12px;
  color: var(--text-primary);
  font-size: 15px;
}

.side-book-info dl {
  display: grid;
  gap: 10px;
  margin: 0;
}

.side-book-info dl > div {
  display: grid;
  grid-template-columns: minmax(112px, 1fr) minmax(0, 1fr);
  gap: 10px;
}

.side-book-info dt,
.side-book-info dd {
  margin: 0;
  font-size: 12px;
}

.side-book-info dt {
  color: var(--text-secondary);
}

.side-book-info dt span {
  display: inline-block;
  width: 20px;
  color: var(--text-tertiary);
}

.side-book-info dd {
  overflow: hidden;
  color: var(--text-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.version-panel {
  margin-bottom: 16px;
  padding: 22px 28px;
  border: 1px solid var(--border-color-light);
  border-radius: 18px;
  background: var(--surface-card);
  box-shadow: 0 10px 28px rgba(45, 65, 98, 0.05);
}

.version-panel-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--spacing-md);
  margin-bottom: 14px;
}

.version-panel-header h2 {
  display: inline;
  margin: 2px 0 4px;
  color: var(--text-primary);
  font-size: 18px;
}

.version-panel-header p {
  display: inline;
  margin: 0 0 0 12px;
  color: var(--text-secondary);
  font-size: 12px;
}

.section-eyebrow {
  display: block;
  margin-bottom: 4px;
  color: var(--primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.version-upload-button {
  flex-shrink: 0;
}

.version-header-actions {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

.version-upload-button.disabled {
  opacity: 0.55;
  pointer-events: none;
}

.version-upload-button input {
  display: none;
}

:global(.add-version-dialog .el-dialog__body) {
  max-height: min(70vh, 720px);
  overflow-y: auto;
}

.add-version-mode,
.source-handling-switch {
  position: relative;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  padding: 4px;
  border: 1px solid var(--border-color);
  border-radius: 14px;
  background: var(--bg-page);
  isolation: isolate;
}

.add-version-mode { margin-bottom: 18px; }

.add-version-mode-indicator,
.source-handling-switch > span {
  position: absolute;
  inset: 4px auto 4px 4px;
  z-index: -1;
  width: calc((100% - 8px) / 2);
  border: 1px solid var(--border-color-light);
  border-radius: 10px;
  background: var(--surface-elevated);
  box-shadow: var(--shadow-sm);
  transition: transform 0.24s cubic-bezier(.2, .8, .2, 1);
}

.add-version-mode button,
.source-handling-switch button {
  padding: 9px 12px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  cursor: pointer;
}

.add-version-mode button.active,
.source-handling-switch button.active { color: var(--primary); font-weight: 700; }
.add-version-mode button:focus-visible,
.source-handling-switch button:focus-visible { outline: 2px solid var(--primary); outline-offset: -2px; }

.version-upload-pane {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 16px;
  min-height: 150px;
  padding: 24px;
  border: 1px dashed var(--primary-alpha-30);
  border-radius: 16px;
  background: var(--primary-alpha-10);
}

.version-upload-mark {
  display: grid;
  width: 48px;
  height: 48px;
  place-items: center;
  border-radius: 14px;
  background: var(--surface-card);
  color: var(--primary);
  font-size: 25px;
}

.version-upload-pane p,
.version-selection-summary p,
.source-handling-panel p { margin: 5px 0 0; color: var(--text-secondary); font-size: 12px; line-height: 1.55; }
.version-library-pane,
.version-selection-pane { display: grid; gap: 12px; }
.version-candidate-toolbar { display: grid; grid-template-columns: minmax(0, 1fr) auto auto; gap: 8px; }
.version-candidate-hint,
.version-candidate-pagination { display: flex; align-items: center; justify-content: space-between; gap: 12px; color: var(--text-tertiary); font-size: 12px; }
.version-candidate-hint strong { color: var(--primary); }
.version-candidate-list { display: grid; min-height: 180px; gap: 7px; }

.version-candidate {
  display: grid;
  grid-template-columns: auto 42px minmax(0, 1fr) auto;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--border-color-light);
  border-radius: 13px;
  background: var(--surface-elevated);
  color: var(--text-primary);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color .18s ease, background .18s ease;
}

.version-candidate:hover,
.version-candidate:focus-visible,
.version-candidate.selected { border-color: var(--primary); outline: none; background: var(--primary-alpha-10); }
.version-candidate-cover { display: grid; width: 38px; height: 44px; place-items: center; border-radius: 8px; background: var(--primary-gradient); color: #fff; font-family: 'Songti SC', serif; }
.version-candidate-info,
.import-version-row > span:nth-of-type(2) { display: grid; min-width: 0; gap: 4px; }
.version-candidate-info strong,
.version-candidate-info small,
.import-version-row strong,
.import-version-row small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.version-candidate-info small,
.import-version-row small,
.version-source-group header small { color: var(--text-secondary); font-size: 11px; }
.version-selection-back { justify-self: start; padding: 0; border: 0; background: transparent; color: var(--primary); cursor: pointer; }
.version-source-list { display: grid; gap: 12px; }
.version-source-group { overflow: hidden; border: 1px solid var(--border-color-light); border-radius: 14px; }
.version-source-group header { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px 14px; background: var(--surface-elevated); }
.version-source-group header > div { display: grid; min-width: 0; gap: 3px; }

.import-version-row {
  display: grid;
  grid-template-columns: auto 48px minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border-top: 1px solid var(--border-color-light);
  cursor: pointer;
}

.import-version-format { display: grid; height: 28px; place-items: center; border-radius: 7px; background: var(--primary-alpha-10); color: var(--primary); font-size: 10px; font-weight: 800; }
.import-version-row em { color: var(--text-tertiary); font-size: 10px; font-style: normal; }

.source-handling-panel {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(260px, 320px);
  align-items: center;
  gap: 18px;
  padding: 14px;
  border: 1px solid var(--primary-alpha-20);
  border-radius: 14px;
  background: var(--primary-alpha-10);
}

@media (max-width: 640px) {
  .version-upload-pane,
  .source-handling-panel { grid-template-columns: minmax(0, 1fr); }
  .version-upload-mark { display: none; }
  .version-candidate-toolbar { grid-template-columns: minmax(0, 1fr) auto; }
  .version-candidate-toolbar > :last-child { grid-column: 1 / -1; }
  .version-candidate { grid-template-columns: auto 38px minmax(0, 1fr); }
  .version-candidate :deep(.el-tag) { display: none; }
}

@media (prefers-reduced-motion: reduce) {
  .add-version-mode-indicator,
  .source-handling-switch > span { transition: none; }
}

.version-list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
  gap: 10px;
}

.version-item {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  padding: 14px 16px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: var(--surface-card);
  cursor: pointer;
  transition: border-color var(--transition-fast),
    background var(--transition-fast);
}

.version-item:hover,
.version-item.active {
  border-color: var(--primary);
  background: var(--primary-alpha-10);
}

.version-item:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: 2px;
}

.version-format {
  display: flex;
  width: 64px;
  height: 44px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-sm);
  background: var(--primary-alpha-10);
  color: var(--primary);
  font-size: 11px;
  font-weight: 700;
}

.version-content {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 3px;
  text-align: left;
}

.version-content strong {
  overflow: hidden;
  color: var(--text-primary);
  font-size: 14px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.version-content span {
  color: var(--text-secondary);
  font-size: 11px;
}

.version-primary-badge,
.version-selected-badge {
  flex-shrink: 0;
  padding: 3px 7px;
  border-radius: var(--radius-full);
  font-size: 11px;
}

.version-primary-badge {
  background: var(--bg-secondary);
  color: var(--text-secondary);
}

.version-selected-badge {
  background: var(--primary);
  color: white;
}

.version-delete-button {
  flex-shrink: 0;
  padding: 5px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  cursor: pointer;
}

.version-delete-button:hover {
  background: rgba(255, 59, 48, 0.1);
}

.btn-danger {
  color: var(--danger);
}

.btn-danger:hover {
  background: rgba(255, 59, 48, 0.1);
}

.book-rating {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  width: fit-content;
  margin-bottom: 18px;
  padding: 10px 0 16px;
  border: 0;
  border-bottom: 1px solid var(--border-color-light);
  border-radius: 0;
  background: transparent;
}

.rating-label {
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.rating-stars {
  display: flex;
  gap: 4px;
}

.star {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--text-tertiary);
  font-size: 26px;
  line-height: 1;
  cursor: pointer;
  transition: all var(--transition-fast);
}

.star:hover {
  transform: scale(1.2);
}

.star.active {
  color: var(--warning);
}

.rating-hint {
  color: var(--text-tertiary);
  font-size: 11px;
}

/* 内容区 */
.book-body {
  overflow: hidden;
  border: 1px solid var(--border-color-light);
  border-radius: 18px;
  background: var(--surface-card);
  box-shadow: 0 10px 28px rgba(45, 65, 98, 0.05);
}

.tab-content {
  padding: 26px 32px 32px;
}

.book-description {
  line-height: 1.8;
  color: var(--text-secondary);
  font-size: var(--font-size-base);
}

.book-description + .book-description {
  padding-top: 24px;
  margin-top: 24px;
  border-top: 1px solid var(--border-color-light);
}

.description-panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.description-panel-header h2,
.description-panel-header p {
  margin: 0;
}

.description-panel-header h2 {
  color: var(--text-primary);
  font-size: 17px;
  line-height: 1.4;
}

.description-panel-header p {
  margin-top: 4px;
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 1.5;
}

.description-edit-actions {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

.description-edit-button {
  flex-shrink: 0;
  color: var(--primary);
}

.description-editor {
  display: grid;
  gap: 8px;
}

.description-editor :deep(.el-textarea__inner) {
  padding: 14px 16px;
  border-radius: var(--radius-md);
  background: var(--bg-primary);
  color: var(--text-primary);
  font: inherit;
  line-height: 1.8;
  resize: vertical;
}

.description-shortcut {
  justify-self: end;
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 1.4;
}

.book-description-text {
  margin: 0;
  white-space: pre-line;
}

.no-description {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--spacing-sm);
  color: var(--text-tertiary);
}

.no-description small {
  color: var(--text-tertiary);
}

/* 书签 */
.bookmarks-state {
  display: flex;
  min-height: 190px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 10px;
  color: var(--text-secondary);
  text-align: center;
}

.bookmarks-state p {
  margin: 0;
}

.bookmarks-state-icon {
  font-size: 34px;
}

.bookmarks-state-hint {
  color: var(--text-tertiary);
  font-size: 12px;
}

.detail-bookmark-list {
  overflow: hidden;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  background: var(--surface-card);
}

.detail-bookmark-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border-bottom: 1px solid var(--border-color);
  color: var(--text-secondary);
  font-size: 13px;
}

.detail-bookmark-summary span:first-child {
  color: var(--text-primary);
  font-size: 15px;
  font-weight: 600;
}

.detail-bookmark-item {
  display: grid;
  grid-template-columns: 38px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding: 16px 18px;
  border-bottom: 1px solid var(--border-color-light);
}

.detail-bookmark-item:last-child {
  border-bottom: 0;
}

.detail-bookmark-icon {
  display: grid;
  width: 36px;
  height: 36px;
  place-items: center;
  border-radius: 50%;
  background: var(--primary-alpha-10);
  font-size: 17px;
}

.detail-bookmark-content {
  min-width: 0;
}

.detail-bookmark-content h3,
.detail-bookmark-content p {
  margin: 0;
}

.detail-bookmark-content h3 {
  overflow: hidden;
  color: var(--text-primary);
  font-size: 14px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-bookmark-content p {
  display: -webkit-box;
  overflow: hidden;
  margin-top: 5px;
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.5;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.detail-bookmark-meta {
  display: grid;
  justify-items: end;
  gap: 7px;
  color: var(--text-tertiary);
  font-size: 12px;
  white-space: nowrap;
}

.bookmark-chapter-badge {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--primary-alpha-10);
  color: var(--primary);
  font-weight: 600;
}

/* 信息列表 */
.info-panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.info-panel-header h2,
.info-panel-header p {
  margin: 0;
}

.info-header-actions {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

.metadata-source-summary {
  margin: -4px 0 12px;
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 1.6;
}

.info-panel-header h2 {
  color: var(--text-primary);
  font-size: 17px;
}

.info-panel-header p {
  margin-top: 4px;
  color: var(--text-tertiary);
  font-size: 12px;
}

.info-edit-actions {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

.info-edit-button {
  flex-shrink: 0;
  color: var(--primary);
}

.info-list {
  background: var(--bg-primary);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
  border-radius: var(--radius-md);
  overflow: hidden;
}

.info-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: var(--spacing-md) var(--spacing-lg);
  border-bottom: 1px solid var(--border-light);
}

.info-item:last-child {
  border-bottom: none;
}

.info-label {
  width: 100px;
  color: var(--text-tertiary);
  font-size: var(--font-size-sm);
}

.info-value {
  flex: 1;
  color: var(--text-primary);
}

.info-edit-control {
  min-width: 0;
  flex: 1;
}

.info-date-control {
  width: 100%;
}

.source-path {
  min-width: 0;
  overflow-wrap: anywhere;
  word-break: break-word;
}

/* 笔记 */
.book-notes {
  background: var(--bg-primary);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
  border-radius: var(--radius-md);
  padding: var(--spacing-lg);
}

.notes-header {
  margin-bottom: var(--spacing-lg);
}

.notes-header h3 {
  font-size: var(--font-size-xl);
  font-weight: 600;
  color: var(--text-primary);
  margin: 0 0 var(--spacing-sm) 0;
}

.notes-hint {
  font-size: var(--font-size-sm);
  color: var(--text-tertiary);
  margin: 0;
}

.book-notes .textarea {
  min-height: 200px;
  background: var(--bg-secondary);
  border: 1px solid var(--border-light);
  border-radius: var(--radius-md);
  padding: var(--spacing-md);
  font-size: var(--font-size-base);
  line-height: 1.6;
  resize: vertical;
  width: 100%;
  box-sizing: border-box;
}

.book-notes .textarea:focus {
  border-color: var(--primary);
  box-shadow: 0 0 0 3px var(--primary-alpha-10);
  outline: none;
}

.notes-actions {
  margin-top: var(--spacing-md);
  display: flex;
  justify-content: flex-end;
}

.notes-actions .btn {
  display: inline-flex;
  align-items: center;
  gap: var(--spacing-sm);
}

/* 响应式 */
@media (max-width: 1240px) {
  .book-hero {
    grid-template-columns: 208px minmax(0, 1fr);
  }

  .book-cover {
    width: 208px;
    height: 294px;
  }

  .cover-action-row {
    width: 208px;
  }

  .book-side-card {
    grid-column: 1 / -1;
  }

  .book-side-card :deep(.series-panel) {
    padding-bottom: 18px;
  }

  .organization-panel {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .side-book-info dl {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .book-hero {
    grid-template-columns: 180px minmax(0, 1fr);
    gap: 26px;
  }

  .book-cover {
    width: 180px;
    height: 254px;
  }

  .cover-action-row {
    width: 180px;
  }

  .organization-panel {
    grid-template-columns: 1fr;
  }

  .side-book-info dl {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .book-detail-view {
    padding: var(--spacing-sm) 10px 28px;
  }

  .book-content {
    padding: 16px;
  }

  .detail-toolbar {
    align-items: stretch;
    flex-direction: column;
    margin-bottom: 24px;
  }

  .back-btn {
    align-self: flex-start;
  }

  .detail-toolbar-actions {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .detail-toolbar-actions .btn,
  .more-actions-button {
    width: 100%;
    justify-content: center;
  }

  .book-hero {
    grid-template-columns: 1fr;
    gap: 24px;
    padding-right: 0;
    padding-left: 0;
  }

  .cover-column {
    justify-items: center;
  }

  .book-title-wrapper {
    justify-content: flex-start;
    text-align: left;
  }

  .book-title {
    font-size: 30px;
  }

  .book-byline,
  .book-badges,
  .primary-actions {
    justify-content: flex-start;
  }

  .current-reading-card {
    margin-right: auto;
    margin-left: auto;
    text-align: left;
  }

  .organization-panel {
    max-width: none;
  }

  .book-side-card {
    padding: 18px;
  }

  .version-panel-header {
    align-items: stretch;
    flex-direction: column;
  }

  .version-upload-button {
    justify-content: center;
  }

  .version-header-actions {
    flex-direction: column;
  }

  .version-list {
    grid-template-columns: 1fr;
  }

  .version-panel {
    padding: 18px;
  }

  .version-panel-header p {
    display: block;
    margin: 4px 0 0;
  }

  .tab-content {
    padding: 22px 18px 24px;
  }

  .version-item {
    gap: 9px;
    padding: 11px;
  }

  .version-primary-badge {
    display: none;
  }

  .toc-pagination {
    justify-content: flex-start;
    padding: 14px 12px;
  }

  .detail-bookmark-item {
    grid-template-columns: 32px minmax(0, 1fr);
    padding: 14px;
  }

  .detail-bookmark-icon {
    width: 32px;
    height: 32px;
  }

  .detail-bookmark-meta {
    grid-column: 2;
    justify-items: start;
    grid-template-columns: auto auto;
    align-items: center;
  }

  .info-panel-header {
    align-items: stretch;
    flex-direction: column;
  }

  .description-panel-header {
    align-items: stretch;
    flex-direction: column;
  }

  .description-edit-actions,
  .description-edit-button,
  .info-edit-actions,
  .info-header-actions,
  .info-edit-button {
    align-self: flex-end;
  }
}

@media (max-width: 480px) {
  .detail-toolbar-actions {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .detail-toolbar-actions > :last-child {
    grid-column: 1 / -1;
  }

  .detail-toolbar-actions .btn {
    min-width: 0;
    padding: 10px 6px;
    font-size: 12px;
  }

  .cover-column {
    display: flex;
    align-items: center;
    justify-content: flex-start;
    gap: 16px;
  }

  .cover-column .book-cover {
    flex: 0 0 104px;
    width: 104px;
    height: 156px;
  }

  .cover-action-row {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }

  .book-hero {
    gap: 18px;
  }

  .book-title {
    font-size: 24px;
  }

  .detail-toolbar-actions :deep(.el-dropdown) {
    width: 100%;
  }

  .primary-actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .read-button {
    grid-column: 1 / -1;
  }

  .organization-row {
    grid-template-columns: 22px minmax(0, 1fr);
    align-items: stretch;
  }

  .organization-label {
    align-self: center;
    text-align: left;
  }

  .organization-row .category-select,
  .organization-row .book-tag-select,
  .organization-row .tag-manage-link {
    grid-column: 2;
    width: 100%;
  }

  .tag-manage-link {
    align-self: flex-start;
  }

  .version-selected-badge {
    display: none;
  }

  .version-primary-badge {
    display: none;
  }

  .side-book-info dl {
    grid-template-columns: 1fr;
  }

  .info-item {
    align-items: stretch;
    flex-direction: column;
    gap: 7px;
  }

  .info-label {
    width: auto;
  }
}

/* 弹窗样式 */
.dialog-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2000;
}

.dialog {
  width: 420px;
  max-width: 90vw;
  max-height: 80vh;
  background: var(--surface-elevated);
  border-radius: var(--radius-xl);
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.3);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.dialog-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
  font-weight: 600;
  font-size: var(--font-size-lg);
  flex-shrink: 0;
}

.dialog-close {
  width: 32px;
  height: 32px;
  border-radius: var(--radius-full);
  border: none;
  background: var(--bg-secondary);
  color: var(--text-secondary);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all var(--transition-fast);
}

.dialog-close:hover {
  background: var(--bg-tertiary);
  color: var(--text-primary);
}

.dialog-body {
  padding: var(--spacing-lg);
  overflow-y: auto;
  flex: 1;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--spacing-md);
  padding: var(--spacing-lg);
  border-top: 1px solid var(--border-color-light);
  flex-shrink: 0;
}

.loading-spinner-small {
  width: 20px;
  height: 20px;
  border: 2px solid var(--border-color);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

/* 动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

@media (prefers-reduced-motion: reduce) {
  .cover-image,
  .detail-tab-slider {
    transition: none;
  }
}
</style>
