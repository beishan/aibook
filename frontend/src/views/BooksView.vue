<template>
  <div class="books-view">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="library-heading">
        <div class="library-title-row">
          <h1 class="page-title">书库</h1>
          <AudioSegmented
            model-value="ebook"
            label="书库内容"
            :options="[{ value: 'ebook', label: '电子书' }, { value: 'audio', label: '有声书' }]"
            @update:model-value="value => value === 'audio' && $router.push('/audiobooks')"
          />
        </div>
        <p class="page-subtitle">共 {{ bookStore.totalElements }} 本书</p>
      </div>
      <div class="page-header-actions">
        <button class="btn btn-primary" @click="showUploadDialog = true">
          <span>📤</span>
          <span>上传书籍</span>
        </button>
        <el-dropdown trigger="click">
          <button class="btn" aria-label="书库更多操作">
            <el-icon aria-hidden="true"><MoreFilled /></el-icon>
            <span>更多</span>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="$router.push('/curation')">书库整理</el-dropdown-item>
              <el-dropdown-item
                :title="allBookCoversHidden ? '默认显示书籍封面，单书设置优先' : '默认隐藏书籍封面，单书设置优先'"
                @click="toggleAllBookCovers"
              >
                <el-icon aria-hidden="true"><View v-if="allBookCoversHidden" /><Hide v-else /></el-icon>
                <span>{{ allBookCoversHidden ? '默认显示封面' : '默认隐藏封面' }}</span>
              </el-dropdown-item>
              <el-dropdown-item
                divided
                title="选择多本书籍并合并到其中一本"
                @click="openBookMergeEntry"
              >
                合并书籍
              </el-dropdown-item>
              <el-dropdown-item
                title="遍历书库并自动聚合同一本书的不同文件版本"
                @click="showVersionRebuildDialog = true"
              >
                重建多版本
              </el-dropdown-item>
              <el-dropdown-item
                title="扫描整个书库的相似书名，核对后选择合并"
                @click="showSimilarityScanDialog = true"
              >
                扫描相似书名
              </el-dropdown-item>
              <el-dropdown-item @click="openOrganizationBatches(false)">
                元信息整理任务
              </el-dropdown-item>
              <el-dropdown-item divided @click="$router.push('/series')">
                系列与阅读顺序
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>

    <!-- 筛选区 -->
    <div class="filter-card glass">
      <div class="filter-row">
        <div class="search-box">
          <span class="search-icon">🔍</span>
          <input
            v-model="searchKeyword"
            type="text"
            class="input"
            :placeholder="semanticSearchAvailable ? '搜索书名、作者、ISBN 或主题' : '搜索书名、作者、ISBN...'"
            @keyup.enter="handleSearch"
          />
        </div>
        <el-select
          v-model="filterFormat"
          class="select-input"
          placeholder="全部格式"
          aria-label="格式筛选"
          @change="handleFilterChange('format')"
        >
          <template #prefix><span class="filter-select-label">格式</span></template>
          <el-option label="全部格式" value="" />
          <el-option label="EPUB" value="epub" />
          <el-option label="在线章节" value="structured" />
          <el-option label="PDF" value="pdf" />
          <el-option label="TXT" value="txt" />
          <el-option label="MOBI" value="mobi" />
          <el-option label="DOCX" value="docx" />
          <el-option label="HTML" value="html" />
          <el-option label="Markdown" value="md" />
        </el-select>
        <el-select
          v-model="filterStatus"
          class="select-input"
          placeholder="全部状态"
          aria-label="阅读状态筛选"
          @change="handleFilterChange('status')"
        >
          <template #prefix><span class="filter-select-label">状态</span></template>
          <el-option label="全部状态" value="" />
          <el-option label="未读" value="UNREADING" />
          <el-option label="正在阅读" value="READING" />
          <el-option label="已读完" value="FINISHED" />
        </el-select>
        <el-select
          v-model="filterCategoryId"
          class="select-input"
          filterable
          placeholder="全部分类"
          aria-label="分类筛选"
          @change="handleFilterChange('category')"
        >
          <template #prefix><span class="filter-select-label">分类</span></template>
          <el-option label="全部分类" value="" />
          <el-option
            v-for="category in categoryStore.flatTree"
            :key="category.id"
            :value="String(category.id)"
            :label="`${'　'.repeat(category.depth)}${category.name}`"
          />
        </el-select>
        <el-select
          v-model="filterTagId"
          class="select-input"
          filterable
          placeholder="全部标签"
          aria-label="标签筛选"
          @change="handleFilterChange('tag')"
        >
          <template #prefix><span class="filter-select-label">标签</span></template>
          <el-option label="全部标签" value="" />
          <el-option
            v-for="tag in tagStore.tags"
            :key="tag.id"
            :value="String(tag.id)"
            :label="tag.name"
          />
        </el-select>
        <el-popover
          v-model:visible="sourceMenuOpen"
          trigger="click"
          placement="bottom-start"
          :show-arrow="false"
          :width="sourceDetailLabel ? 'min(414px, calc(100vw - 24px))' : '158px'"
          :popper-style="{ padding: '6px' }"
          @after-enter="focusSourceMenu"
          @after-leave="sourceSearch = ''"
        >
          <template #reference>
            <button
              ref="sourceTrigger"
              type="button"
              class="select-input source-trigger"
              :aria-label="'书籍来源筛选：' + sourceSummary"
              :aria-expanded="sourceMenuOpen"
              :title="sourceSummary"
              @keydown.down.prevent="sourceMenuOpen = true"
            >
              <span class="filter-select-label">来源</span>
              <span class="source-value">{{ sourceSummary }}</span>
              <el-icon><ArrowDown /></el-icon>
            </button>
          </template>
          <div class="source-menu" @keydown.esc.stop.prevent="closeSourceMenu">
            <div ref="sourceRoots" class="source-roots" role="group" aria-label="书籍来源">
              <button
                v-for="(item, index) in sourceTypes"
                :key="item.value"
                type="button"
                :aria-pressed="filterSource === item.value"
                @click="chooseSource(item.value)"
                @keydown.down.prevent="focusSource(index + 1)"
                @keydown.up.prevent="focusSource(index - 1)"
                @keydown.right.prevent="expandSource(item.value)"
              >
                {{ item.label }}
                <el-icon v-if="item.details"><ArrowRight /></el-icon>
              </button>
            </div>
            <div
              v-if="sourceDetailLabel"
              :key="filterSource"
              class="source-children"
              role="group"
              :aria-label="sourceDetailLabel"
            >
              <input
                ref="sourceSearchInput"
                v-model="sourceSearch"
                class="source-search"
                type="search"
                :aria-label="'搜索' + sourceDetailLabel"
                :placeholder="'搜索' + sourceDetailLabel"
                @keydown.left="returnToSource"
              />
              <div class="source-tools">
                <button type="button" :disabled="!sourceOptions.length" @click="selectAllSources">
                  全选
                </button>
                <button type="button" :disabled="!selectedSources.length" @click="setSourceDetails([])">
                  清空
                </button>
                <span>已选 {{ selectedSources.length }}</span>
              </div>
              <p v-if="loadingSources" role="status">加载中…</p>
              <button v-else-if="sourceLoadFailed" type="button" @click="loadSourceOptions">
                加载失败，点击重试
              </button>
              <p v-else-if="!visibleSourceOptions.length" role="status">
                {{ sourceSearch ? '没有匹配项' : '暂无可选' + sourceDetailLabel }}
              </p>
              <div
                v-else
                class="source-list"
                @keydown.left.prevent="focusSourceMenu"
              >
                <label
                  v-for="option in visibleSourceOptions"
                  :key="option.value"
                  :title="option.path || option.label"
                >
                  <input
                    v-model="selectedSources"
                    type="checkbox"
                    :value="option.value"
                    @change="handleFilterChange('source')"
                  />
                  <span>
                    {{ option.label }}
                    <small v-if="option.path" class="source-path">{{ option.path }}</small>
                  </span>
                </label>
              </div>
            </div>
          </div>
        </el-popover>
        <el-select v-model="sortBy" class="select-input" aria-label="排序方式" @change="loadBooks">
          <template #prefix><span class="filter-select-label">排序</span></template>
          <el-option label="添加时间" value="createdAt" />
          <el-option label="书名" value="title" />
          <el-option label="作者" value="author" />
          <el-option label="最近更新" value="updatedAt" />
        </el-select>
        <div class="filter-actions">
          <button class="btn" @click="handleSearch">关键词搜索</button>
          <button
            v-if="semanticSearchAvailable"
            class="btn"
            type="button"
            :disabled="!searchKeyword.trim()"
            @click="handleSemanticSearch"
          >
            综合搜索
          </button>
          <button class="btn btn-text" @click="resetFilters">重置</button>
        </div>
      </div>
      <p v-if="searchResultMode === 'hybrid'" class="search-mode-status" role="status">
        综合搜索结果按相关度排列。
      </p>
      <p v-else-if="searchResultMode === 'keyword-fallback'" class="search-mode-status" role="status">
        当前使用关键词结果，语义索引暂不可用或没有可用候选。
      </p>
    </div>

    <!-- 视图切换 -->
    <div class="view-controls">
      <div class="btn-group" role="tablist" aria-label="书库显示方式" @keydown="handleViewModeKey">
        <span class="view-mode-slider" :style="{ transform: `translateX(${viewModeIndex * 100}%)` }" aria-hidden="true" />
        <button
          class="btn"
          type="button"
          role="tab"
          :aria-selected="viewMode === 'card'"
          :tabindex="viewMode === 'card' ? 0 : -1"
          :class="{ active: viewMode === 'card' }"
          @click="handleViewModeChange('card')"
        >
          <span>▦</span>
          <span>卡片</span>
        </button>
        <button
          class="btn"
          type="button"
          role="tab"
          :aria-selected="viewMode === 'compact-card'"
          :tabindex="viewMode === 'compact-card' ? 0 : -1"
          :class="{ active: viewMode === 'compact-card' }"
          @click="handleViewModeChange('compact-card')"
        >
          <span>▪︎</span>
          <span>小卡片</span>
        </button>
        <button
          class="btn"
          type="button"
          role="tab"
          :aria-selected="viewMode === 'list'"
          :tabindex="viewMode === 'list' ? 0 : -1"
          :class="{ active: viewMode === 'list' }"
          @click="handleViewModeChange('list')"
        >
          <span>☰</span>
          <span>列表</span>
        </button>
      </div>
      <div class="selection-controls">
        <button
          class="btn"
          @click="openBatchScraper('all-incomplete')"
          title="刮削所有缺少作者或简介的书籍"
        >
          <span>✨</span>
          <span>刮削所有不完整</span>
        </button>
        <button
          class="btn"
          :class="{ active: selectionMode }"
          @click="toggleSelectionMode"
        >
          <span>☑</span>
          <span>{{ selectionMode ? '退出多选' : '多选' }}</span>
        </button>
      </div>
    </div>

    <!-- 多选工具栏 -->
    <div v-if="selectionMode && selectedBooks.size > 0" class="batch-toolbar glass">
      <span class="selection-count">已选择 {{ selectedBooks.size }} 本</span>
      <div class="batch-actions">
        <div class="batch-action-group" role="group" aria-label="批量加入与收藏">
          <button class="btn" :disabled="membershipBusy" @click="openBatchBookLists">
            加入书单
          </button>
          <button class="btn" :disabled="membershipBusy" @click="addSelectedMembership('SHELF')">
            加入书架
          </button>
          <button class="btn" :disabled="membershipBusy" @click="addSelectedMembership('FAVORITE')">
            收藏
          </button>
          <span v-if="membershipBusy" role="status">处理中…</span>
        </div>
        <button class="btn" @click="openLibraryDialog(Array.from(selectedBooks))">添加到图书馆</button>
        <div class="batch-action-group" role="group" aria-label="批量选择">
          <button class="btn btn-text" @click="selectAllCurrentPage">全选当前页</button>
          <button class="btn btn-text" @click="clearSelection">取消全选</button>
        </div>
        <div class="batch-action-group" role="group" aria-label="批量分类">
          <el-select
            v-model="batchCategoryId"
            class="batch-category-select"
            aria-label="批量设置的分类"
            placeholder="选择分类"
            filterable
          >
            <el-option label="设为未分类" value="" />
            <el-option
              v-for="category in categoryStore.flatTree"
              :key="category.id"
              :value="String(category.id)"
              :label="category.path"
            />
          </el-select>
          <button class="btn" @click="applyBatchCategory">
            <span aria-hidden="true">🗂️</span>
            <span>设置分类</span>
          </button>
        </div>
        <div class="batch-action-group batch-tag-group" role="group" aria-label="批量标签">
          <el-select
            v-model="batchTagIds"
            multiple
            collapse-tags
            collapse-tags-tooltip
            placeholder="选择标签"
            aria-label="批量设置的标签"
            class="batch-tag-select"
          >
            <el-option
              v-for="tag in tagStore.tags"
              :key="tag.id"
              :label="tag.name"
              :value="tag.id"
            />
          </el-select>
          <el-select v-model="batchTagMode" class="batch-tag-mode" aria-label="标签处理方式">
            <el-option label="添加标签" value="ADD" />
            <el-option label="移除标签" value="REMOVE" />
            <el-option label="替换标签" value="REPLACE" />
          </el-select>
          <button class="btn" :disabled="batchTagIds.length === 0" @click="applyBatchTags">
            <span aria-hidden="true">🏷️</span>
            <span>应用标签</span>
          </button>
        </div>
        <div class="batch-action-group" role="group" aria-label="批量书籍操作">
          <button class="btn btn-primary" @click="openBatchScraper('selected')">
            <span aria-hidden="true">✨</span>
            <span>批量刮削</span>
          </button>
          <button v-if="metadataOrganizationConfigured" class="btn" @click="openOrganizationBatches(true)">
            批量整理元信息
          </button>
          <button class="btn" :disabled="selectedBooks.size < 2" @click="openSelectedBookMerge">
            <span aria-hidden="true">⇄</span>
            <span>合并书籍</span>
          </button>
          <button class="btn batch-trash-button" @click="moveSelectedToTrash">
            <span aria-hidden="true">🗑️</span>
            <span>移入回收站</span>
          </button>
        </div>
      </div>
    </div>

    <!-- 加载中 -->
    <div v-if="libraryLoading" class="loading" role="status" aria-live="polite">
      <div class="loading-spinner"></div>
      <p>{{ bookStore.loading ? '加载中...' : '正在准备封面...' }}</p>
    </div>

    <!-- 空状态 -->
    <div v-else-if="bookStore.books.length === 0" class="empty glass">
      <div class="empty-icon">📚</div>
      <p>书库空空如也</p>
      <button class="btn btn-primary" @click="showUploadDialog = true">上传书籍</button>
    </div>

    <!-- 卡片视图 -->
    <div
      v-else-if="viewMode !== 'list'"
      class="books-grid"
      :class="{ 'books-grid-compact': viewMode === 'compact-card' }"
    >
      <div
        v-for="(book, index) in bookStore.books"
        :key="book.id"
        class="book-card"
        :class="{ selected: selectionMode && selectedBooks.has(book.id) }"
        @click="handleCardClick(book.id)"
      >
        <!-- 多选复选框 -->
        <div v-if="selectionMode" class="book-select-checkbox" @click.stop>
          <input
            type="checkbox"
            :checked="selectedBooks.has(book.id)"
            :aria-label="`选择书籍：${displayBookName(book.title)}`"
            @change="toggleBookSelection(book.id)"
          />
        </div>

        <div class="book-cover">
          <img
            v-if="book.coverUrl && shouldLoadBookCover(book.id)"
            :src="getCoverThumbnailUrl(book.coverUrl)"
            alt="封面"
            class="cover-image"
            :loading="index < PRIORITY_COVER_COUNT ? 'eager' : 'lazy'"
            decoding="async"
          />
          <div v-else class="no-cover">
            <span><BookCoverPlaceholderText :title="displayBookName(book.title)" /></span>
          </div>
          <BookCoverPrivacyButton
            v-if="book.coverUrl && !selectionMode"
            :book-id="book.id"
            :book-title="book.title"
          />
          <div v-if="!selectionMode" class="book-cover-actions" @click.stop>
            <button
              class="action-btn"
              :class="{ 'active-favorite': book.isFavorite }"
              @click.stop="handleToggleFavorite(book.id)"
              :aria-label="book.isFavorite ? '取消收藏' : '收藏'"
              :title="book.isFavorite ? '取消收藏' : '收藏'"
            >
              <span class="action-icon">{{ book.isFavorite ? '⭐' : '☆' }}</span>
            </button>
            <button
              class="action-btn"
              :class="{ 'active-wanted': book.isWanted }"
              @click.stop="handleToggleWanted(book.id)"
              :aria-label="book.isWanted ? '取消想读' : '想读'"
              :title="book.isWanted ? '取消想读' : '想读'"
            >
              <span class="action-icon">{{ book.isWanted ? '🔖' : '📑' }}</span>
            </button>
            <button
              class="action-btn"
              :class="{ 'is-processing': downloadingBookId === book.id }"
              :disabled="downloadingBookId !== null"
              aria-label="下载到本地"
              title="下载到本地"
              @click.stop="handleDownloadBook(book)"
            >
              <span class="action-icon">⇩</span>
            </button>
            <button
              class="action-btn"
              :class="{ 'is-processing': processingBookId === book.id }"
              aria-label="更多操作"
              title="更多操作"
              @click.stop
            >
              <el-dropdown
                trigger="click"
                :persistent="false"
                popper-class="library-book-menu"
                :disabled="processingBookId === book.id"
                @click.stop
                @command="command => handleMoreCommand(command, book)"
              >
                <span class="more-trigger">
                  <el-icon><MoreFilled /></el-icon>
                </span>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="toggle-shelf">
                      {{ book.onShelf ? '移出书架' : '加入书架' }}
                    </el-dropdown-item>
                    <el-dropdown-item command="add-to-library">加入图书馆</el-dropdown-item>
                    <el-dropdown-item v-if="book.format !== 'cbz' && book.format !== 'cbr'" divided command="quick-read">▣ 小窗阅读</el-dropdown-item>
                    <el-dropdown-item
                      v-if="book.format !== 'cbz' && book.format !== 'cbr'"
                      command="independent-read"
                    >小窗阅读（独立窗口）</el-dropdown-item>
                    <el-dropdown-item command="scrape">✨ 刮削元数据</el-dropdown-item>
                    <el-dropdown-item command="random-cover">🎲 随机封面</el-dropdown-item>
                    <el-dropdown-item command="reparse">🔄 重新解析</el-dropdown-item>
                    <el-dropdown-item command="repair">🔧 内容修复</el-dropdown-item>
                    <el-dropdown-item command="edit">✏️ 编辑书籍</el-dropdown-item>
                    <el-dropdown-item command="add-to-list">📚 加入书单</el-dropdown-item>
                    <el-dropdown-item divided command="delete">🗑️ 移入回收站</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </button>
          </div>
          <div class="book-meta-badge" :title="getCardMetaLabel(book)">
            {{ getCardMetaLabel(book) }}
          </div>
        </div>

        <div class="book-info">
          <div class="book-title" :title="displayBookName(book.title)">{{ displayBookName(book.title) }}</div>
          <BookSearchMatch v-if="searchResultMode === 'hybrid' && book.searchMatch" :match="book.searchMatch" />
          <div v-if="book.tags?.length" class="book-tag-list">
            <span
              v-for="tag in book.tags.slice(0, 3)"
              :key="tag.id"
              class="book-tag-chip"
              :style="getTagStyle(tag.color)"
            >
              {{ tag.name }}
            </span>
            <span v-if="book.tags.length > 3" class="book-tag-more">
              +{{ book.tags.length - 3 }}
            </span>
          </div>
        </div>
      </div>
    </div>

    <!-- 列表视图 -->
    <div v-else class="books-list glass">
      <div
        v-for="(row, index) in bookStore.books"
        :key="row.id"
        class="book-list-item"
        :class="{ selected: selectionMode && selectedBooks.has(row.id) }"
        @click="handleListClick(row.id)"
      >
        <!-- 多选复选框 -->
        <div v-if="selectionMode" class="list-select-checkbox" @click.stop>
          <input
            type="checkbox"
            :checked="selectedBooks.has(row.id)"
            :aria-label="`选择书籍：${displayBookName(row.title)}`"
            @change="toggleBookSelection(row.id)"
          />
        </div>

        <div class="book-cover-small">
          <img
            v-if="row.coverUrl && shouldLoadBookCover(row.id)"
            :src="getCoverThumbnailUrl(row.coverUrl, 'list')"
            alt="封面"
            :loading="index < PRIORITY_COVER_COUNT ? 'eager' : 'lazy'"
            decoding="async"
          />
          <div v-else class="no-cover-small"><BookCoverPlaceholderText :title="displayBookName(row.title)" /></div>
          <BookCoverPrivacyButton
            v-if="row.coverUrl && !selectionMode"
            :book-id="row.id"
            :book-title="row.title"
            compact
          />
        </div>
        <div class="book-list-info">
          <div class="book-list-title">{{ displayBookName(row.title) }}</div>
          <div class="book-list-author">{{ row.author || '未知作者' }}</div>
          <BookSearchMatch v-if="searchResultMode === 'hybrid' && row.searchMatch" :match="row.searchMatch" />
        </div>
        <div class="book-list-meta">
          <span class="tag tag-info">{{ row.format === 'structured' ? '在线章节' : row.format.toUpperCase() }}</span>
          <span class="tag" :class="getStatusClass(row.readingStatus)">
            {{ getStatusText(row.readingStatus) }}
          </span>
          <span v-if="row.categoryName" class="tag tag-info">{{ row.categoryName }}</span>
          <span
            v-for="tag in row.tags?.slice(0, 3)"
            :key="tag.id"
            class="book-tag-chip"
            :style="getTagStyle(tag.color)"
          >
            {{ tag.name }}
          </span>
          <span class="book-date">{{ formatDate(row.createdAt) }}</span>
        </div>
        <div v-if="!selectionMode" class="book-list-actions">
          <button
            class="btn btn-text list-state-button"
            :class="{ 'is-favorite': row.isFavorite }"
            :title="row.isFavorite ? '取消收藏' : '收藏'"
            @click.stop="handleToggleFavorite(row.id)"
          >
            <span>{{ row.isFavorite ? '⭐' : '☆' }}</span>
            <span class="list-action-label">{{ row.isFavorite ? '已收藏' : '收藏' }}</span>
          </button>
          <button
            class="btn btn-text list-state-button"
            :class="{ 'is-wanted': row.isWanted }"
            :title="row.isWanted ? '取消想读' : '想读'"
            @click.stop="handleToggleWanted(row.id)"
          >
            <span>{{ row.isWanted ? '🔖' : '📑' }}</span>
            <span class="list-action-label">{{ row.isWanted ? '已想读' : '想读' }}</span>
          </button>
          <button
            class="btn btn-text list-state-button"
            :class="{ 'is-on-shelf': row.onShelf }"
            :title="row.onShelf ? '移出书架' : '加入书架'"
            :aria-label="row.onShelf ? '移出书架' : '加入书架'"
            @click.stop="handleToggleShelf(row)"
          >
            <span>{{ row.onShelf ? '📚' : '➕' }}</span>
            <span class="list-action-label">{{ row.onShelf ? '移出书架' : '加入书架' }}</span>
          </button>
          <button
            type="button"
            class="btn btn-text list-state-button"
            @click.stop="openLibraryDialog([row.id])"
          >
            加入图书馆
          </button>
          <button class="btn btn-text"
            @click.stop="$router.push(row.format === 'cbz' || row.format === 'cbr' ? `/books/${row.id}` : `/reader/${row.id}`)">
            阅读
          </button>
          <button v-if="row.format !== 'cbz' && row.format !== 'cbr'" class="btn btn-text" @click.stop="openQuickReader(row)">小窗阅读</button>
          <button
            class="btn btn-text"
            :disabled="downloadingBookId !== null"
            @click.stop="handleDownloadBook(row)"
          >
            {{ downloadingBookId === row.id ? '下载中...' : '下载到本地' }}
          </button>
          <el-dropdown
            trigger="click"
            :persistent="false"
            popper-class="library-book-menu"
            :disabled="processingBookId === row.id"
            @click.stop
            @command="command => handleMoreCommand(command, row)"
          >
            <button class="btn btn-text more-list-button" @click.stop>
              <el-icon><MoreFilled /></el-icon>
              <span>{{ processingBookId === row.id ? '处理中' : '更多' }}</span>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="scrape">✨ 刮削元数据</el-dropdown-item>
                <el-dropdown-item command="random-cover">🎲 随机封面</el-dropdown-item>
                <el-dropdown-item command="reparse">🔄 重新解析</el-dropdown-item>
                <el-dropdown-item command="repair">🔧 内容修复</el-dropdown-item>
                <el-dropdown-item command="edit">✏️ 编辑书籍</el-dropdown-item>
                <el-dropdown-item command="add-to-list">📚 加入书单</el-dropdown-item>
                <el-dropdown-item divided command="delete">🗑️ 移入回收站</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </div>

    <!-- 分页 -->
    <div class="pagination" v-if="bookStore.totalElements > 0">
      <label class="page-size-control">
        <span>每页</span>
        <el-select
          v-model="pageSize"
          class="page-size-select"
          :disabled="libraryLoading"
          @change="handlePageSizeChange"
        >
          <el-option
            v-for="size in pageSizeOptions"
            :key="size"
            :label="`${size} 条`"
            :value="size"
          />
        </el-select>
      </label>
      <button class="btn" :disabled="libraryLoading || currentPage <= 1" @click="prevPage">
        <span>‹</span>
        <span>上一页</span>
      </button>
      <nav class="page-number-list" aria-label="书库分页">
        <template v-for="item in visiblePageItems" :key="item.key">
          <span v-if="item.type === 'ellipsis'" class="page-ellipsis" aria-hidden="true">…</span>
          <button
            v-else
            class="page-number-button"
            :class="{ active: item.page === currentPage }"
            :disabled="libraryLoading"
            :aria-current="item.page === currentPage ? 'page' : undefined"
            :aria-label="`跳转到第 ${item.page} 页`"
            @click="goToPage(item.page)"
          >
            {{ item.page }}
          </button>
        </template>
      </nav>
      <button class="btn" :disabled="libraryLoading || currentPage >= totalPages" @click="nextPage">
        <span>下一页</span>
        <span>›</span>
      </button>
      <span class="page-info">
        第 {{ currentPage }} / {{ totalPages }} 页
        · {{ pageRangeStart }}–{{ pageRangeEnd }} 条
      </span>
    </div>

    <!-- 上传对话框 -->
    <Teleport to="body">
      <Transition name="fade">
        <div v-if="showUploadDialog" class="dialog-overlay" @click.self="showUploadDialog = false">
          <div class="dialog">
            <div class="dialog-header">
              <span>📤 上传书籍</span>
              <button class="dialog-close" @click="showUploadDialog = false">✕</button>
            </div>
            <div class="dialog-body">
              <FileUpload @success="handleUploadSuccess" />
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>

    <BookOrganizationBatchDialog
      v-if="showOrganizationBatches"
      :book-ids="organizationBookIds"
      :configured="metadataOrganizationConfigured"
      @close="showOrganizationBatches = false"
      @applied="loadBooks"
    />

    <!-- 批量刮削对话框 -->
    <BatchScraperDialog
      :visible="showBatchScraperDialog"
      :book-ids="Array.from(selectedBooks)"
      :mode="batchScraperMode"
      @close="showBatchScraperDialog = false"
      @complete="handleBatchScraperComplete"
    />

    <ScraperDialog
      :book="scrapingBook"
      :visible="showScraperDialog"
      @running="processingBookId = $event ? scrapingBook?.id || null : null"
      @close="showScraperDialog = false"
      @refresh="loadBooks"
    />

    <BookEditDialog
      :visible="showEditDialog"
      :book="editingBook"
      @close="closeEditDialog"
      @saved="handleBookSaved"
    />

    <AddToLibraryDialog v-model="showLibraryDialog" :book-ids="libraryBookIds" />
    <AddToBookListDialog
      :visible="showAddToListDialog"
      :book="bookToAddToList"
      :book-ids="batchListBookIds"
      @close="closeAddToListDialog"
    />

    <BookVersionRebuildDialog
      :visible="showVersionRebuildDialog"
      @close="showVersionRebuildDialog = false"
      @complete="handleVersionRebuildComplete"
    />

    <BookMergeDialog
      :visible="showBookMergeDialog"
      :books="selectedBookItems"
      @close="showBookMergeDialog = false"
      @complete="handleBookMergeComplete"
    />

    <BookSimilarityScanDialog
      :visible="showSimilarityScanDialog"
      @close="showSimilarityScanDialog = false"
      @merged="loadBooks"
    />

    <BookQuickReader ref="quickReader" @closed="loadBooks" />
  </div>
</template>

<script setup lang="ts">
import { openIndependentReader } from '@/utils/independentReader'
import BookCoverPlaceholderText from '@/components/BookCoverPlaceholderText.vue'
import AudioSegmented from '@/components/audio/AudioSegmented.vue'
import { useBookNameDisplay } from '@/composables/useBookNameDisplay'
import { ref, computed, nextTick, onMounted, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ArrowDown, ArrowRight, Hide, MoreFilled, View } from '@element-plus/icons-vue'
import { message, confirm } from '@/utils/message'
import api from '@/utils/api'
import { formatChinaDate } from '@/utils/dateTime'
import { useBookStore, type Book } from '@/stores/book'
import { useCategoryStore } from '@/stores/category'
import { useTagStore } from '@/stores/tag'
import {
  LIBRARY_PAGE_SIZE_OPTIONS,
  usePreferencesStore,
  type LibraryPageSize,
} from '@/stores/preferences'
import BookQuickReader from '@/components/BookQuickReader.vue'
import FileUpload from '@/components/FileUpload.vue'
import BookOrganizationBatchDialog from '@/components/BookOrganizationBatchDialog.vue'
import BookSearchMatch from '@/components/BookSearchMatch.vue'
import BatchScraperDialog from '@/components/BatchScraperDialog.vue'
import BookEditDialog from '@/components/BookEditDialog.vue'
import ScraperDialog from '@/components/ScraperDialog.vue'
import AddToLibraryDialog from '@/components/library/AddToLibraryDialog.vue'
import AddToBookListDialog from '@/components/AddToBookListDialog.vue'
import BookVersionRebuildDialog from '@/components/BookVersionRebuildDialog.vue'
import BookMergeDialog from '@/components/BookMergeDialog.vue'
import BookSimilarityScanDialog from '@/components/BookSimilarityScanDialog.vue'
import BookCoverPrivacyButton from '@/components/BookCoverPrivacyButton.vue'
import { getCoverThumbnailUrl } from '@/utils/cover'
import {
  allBookCoversHidden,
  shouldLoadBookCover,
  toggleAllBookCovers,
} from '@/utils/imagePrivacy'
import { downloadBookToLocal } from '@/utils/bookDownload'

const { displayBookName } = useBookNameDisplay()

const route = useRoute()
const router = useRouter()
const bookStore = useBookStore()
const categoryStore = useCategoryStore()
const tagStore = useTagStore()
const preferencesStore = usePreferencesStore()
const {
  libraryViewMode: viewMode,
  libraryCardPageSize,
  libraryListPageSize,
} = storeToRefs(preferencesStore)

const pageSize = computed<LibraryPageSize>({
  get: () => viewMode.value === 'list'
    ? libraryListPageSize.value
    : libraryCardPageSize.value,
  set: value => {
    if (viewMode.value === 'list') {
      preferencesStore.setLibraryListPageSize(value)
    } else {
      preferencesStore.setLibraryCardPageSize(value)
    }
  },
})

const searchKeyword = ref('')
const semanticSearchAvailable = ref(false)
const semanticSearch = ref(false)
const searchResultMode = ref<'hybrid' | 'keyword-fallback' | ''>('')
const filterSource = ref<NonNullable<Book['sourceType']> | ''>('')
const sourceTypes = [
  { value: '', label: '全部来源', details: '' },
  { value: 'UPLOAD', label: '上传', details: '' },
  { value: 'DIRECTORY_SCAN', label: '目录扫描', details: '扫描配置' },
  { value: 'CRAWLER', label: '爬取', details: '来源网站' },
] as const
const currentSource = computed(() => sourceTypes.find(item => item.value === filterSource.value)!)
const sourceDetailLabel = computed(() => currentSource.value.details)
const sourceMenuOpen = ref(false)
const sourceTrigger = ref<HTMLButtonElement>()
const sourceRoots = ref<HTMLElement>()
const sourceSearchInput = ref<HTMLInputElement>()
const sourceSearch = ref('')
const selectedSources = ref<string[]>([])
const sourceOptions = ref<{ value: string, label: string, path?: string }[]>([])
const loadingSources = ref(false)
const sourceLoadFailed = ref(false)
let sourceRequest = 0

const visibleSourceOptions = computed(() => {
  const query = sourceSearch.value.trim().toLowerCase()
  return sourceOptions.value.filter(item =>
    item.label.toLowerCase().includes(query) || item.path?.toLowerCase().includes(query)
  )
})

const sourceSummary = computed(() => {
  const count = selectedSources.value.length
  if (!count) return currentSource.value.label
  if (count > 1) return `${currentSource.value.label} (${count})`
  return sourceOptions.value.find(item => item.value === selectedSources.value[0])?.label
    ?? currentSource.value.label
})

function focusSource(index: number) {
  const size = sourceTypes.length
  sourceRoots.value?.querySelectorAll('button')[(index + size) % size]?.focus()
}

function focusSourceMenu() {
  focusSource(sourceTypes.indexOf(currentSource.value))
}

function closeSourceMenu() {
  sourceMenuOpen.value = false
  sourceTrigger.value?.focus()
}

function returnToSource(event: KeyboardEvent) {
  if (sourceSearchInput.value?.selectionStart === 0) {
    event.preventDefault()
    focusSourceMenu()
  }
}

function expandSource(value: typeof filterSource.value) {
  if (!sourceTypes.some(item => item.value === value && item.details)) return
  void chooseSource(value)
  nextTick(() => sourceSearchInput.value?.focus())
}

function chooseSource(value: typeof filterSource.value) {
  if (value === filterSource.value) {
    if (!sourceDetailLabel.value) closeSourceMenu()
    return
  }
  filterSource.value = value
  sourceSearch.value = ''
  selectedSources.value = []
  sourceOptions.value = []
  if (!sourceDetailLabel.value) closeSourceMenu()
  handleFilterChange('source')
  return loadSourceOptions()
}

async function loadSourceOptions() {
  const request = ++sourceRequest
  sourceLoadFailed.value = false
  loadingSources.value = !!sourceDetailLabel.value
  if (!loadingSources.value) return
  try {
    if (filterSource.value === 'CRAWLER') {
      const { data } = await api.get<string[]>('/api/books/source-sites')
      if (request !== sourceRequest) return
      sourceOptions.value = data.map(site => ({ value: site, label: site }))
    } else {
      type Directory = { id: number, path: string, alias?: string | null, libraryVisible?: boolean }
      const { data } = await api.get<Directory[]>('/api/scan-directories')
      if (request !== sourceRequest) return
      sourceOptions.value = data
        .filter(directory => directory.libraryVisible !== false)
        .map(directory => ({
          value: String(directory.id),
          label: directory.alias || directory.path,
          path: directory.alias ? directory.path : undefined,
        }))
    }
  } catch {
    if (request === sourceRequest) sourceLoadFailed.value = true
  } finally {
    if (request === sourceRequest) loadingSources.value = false
  }
}

function selectAllSources() {
  setSourceDetails(sourceOptions.value.map(option => option.value))
}

function setSourceDetails(values: string[]) {
  selectedSources.value = values
  handleFilterChange('source')
}

const filterFormat = ref('')
const filterStatus = ref('')
const filterCategoryId = ref('')
const filterIncludeChildren = ref(true)
const filterTagId = ref('')
const sortBy = ref('createdAt')
const currentPage = ref(1)
const pageSizeOptions = LIBRARY_PAGE_SIZE_OPTIONS
const showUploadDialog = ref(false)
const showScraperDialog = ref(false)
const showEditDialog = ref(false)
const editingBook = ref<Book | null>(null)
const showLibraryDialog = ref(false)
const libraryBookIds = ref<number[]>([])

function openLibraryDialog(bookIds: number[]) {
  libraryBookIds.value = [...bookIds]
  showLibraryDialog.value = true
}

const showAddToListDialog = ref(false)
const bookToAddToList = ref<Book | null>(null)
const batchListBookIds = ref<number[]>([])
const membershipBusy = ref(false)
const processingBookId = ref<number | null>(null)
const downloadingBookId = ref<number | null>(null)
const showVersionRebuildDialog = ref(false)
const showBookMergeDialog = ref(false)
const showSimilarityScanDialog = ref(false)
const quickReader = ref<InstanceType<typeof BookQuickReader> | null>(null)
const scrapingBook = ref<Book | null>(null)
const coversPreparing = ref(false)
const libraryLoading = computed(() => bookStore.loading || coversPreparing.value)
const coverImageCache = new Map<string, HTMLImageElement>()
const coverImageLoads = new Map<string, Promise<void>>()
const MAX_DECODED_COVER_CACHE_SIZE = 200
const PRIORITY_COVER_COUNT = 12
const COVER_DISPLAY_WAIT_MS = 200
let loadBooksSequence = 0

// 多选相关状态
const selectionMode = ref(false)
const selectedBooks = ref<Set<number>>(new Set())
const selectedBookSnapshots = ref<Map<number, Book>>(new Map())
const selectedBookItems = computed(() => Array.from(selectedBookSnapshots.value.values()))
const showOrganizationBatches = ref(false)
const organizationBookIds = ref<number[]>([])
const metadataOrganizationConfigured = ref(false)

const openOrganizationBatches = (includeSelection: boolean) => {
  organizationBookIds.value = includeSelection ? Array.from(selectedBooks.value) : []
  showOrganizationBatches.value = true
}

const showBatchScraperDialog = ref(false)
const batchScraperMode = ref<'selected' | 'all-incomplete'>('selected')
const batchCategoryId = ref('')
const batchTagIds = ref<number[]>([])
const batchTagMode = ref<'ADD' | 'REMOVE' | 'REPLACE'>('ADD')

const totalPages = computed(() => Math.ceil(bookStore.totalElements / pageSize.value))
const pageRangeStart = computed(() => (currentPage.value - 1) * pageSize.value + 1)
const pageRangeEnd = computed(() =>
  Math.min(currentPage.value * pageSize.value, bookStore.totalElements)
)
type PageItem =
  | { type: 'page'; page: number; key: string }
  | { type: 'ellipsis'; key: string }

const visiblePageItems = computed<PageItem[]>(() => {
  const pageCount = totalPages.value
  if (pageCount <= 7) {
    return Array.from({ length: pageCount }, (_, index) => ({
      type: 'page',
      page: index + 1,
      key: `page-${index + 1}`,
    }))
  }

  if (currentPage.value <= 4) {
    return [
      ...Array.from({ length: 5 }, (_, index) => ({
        type: 'page' as const,
        page: index + 1,
        key: `page-${index + 1}`,
      })),
      { type: 'ellipsis', key: 'ellipsis-end' },
      { type: 'page', page: pageCount, key: `page-${pageCount}` },
    ]
  }

  if (currentPage.value >= pageCount - 3) {
    return [
      { type: 'page', page: 1, key: 'page-1' },
      { type: 'ellipsis', key: 'ellipsis-start' },
      ...Array.from({ length: 5 }, (_, index) => {
        const page = pageCount - 4 + index
        return { type: 'page' as const, page, key: `page-${page}` }
      }),
    ]
  }

  return [
    { type: 'page', page: 1, key: 'page-1' },
    { type: 'ellipsis', key: 'ellipsis-start' },
    ...[-1, 0, 1].map(offset => {
      const page = currentPage.value + offset
      return { type: 'page' as const, page, key: `page-${page}` }
    }),
    { type: 'ellipsis', key: 'ellipsis-end' },
    { type: 'page', page: pageCount, key: `page-${pageCount}` },
  ]
})

const getCardMetaLabel = (book: Book) => {
  const parts: string[] = []
  const author = book.author?.trim()
  const normalizedAuthor = author?.toLowerCase()
  if (
    author
    && !['未知', '未知作者', 'unknown', 'unknown author'].includes(normalizedAuthor || '')
  ) {
    parts.push(author)
  }

  if (book.format?.trim()) {
    parts.push(book.format.trim() === 'structured' ? '在线章节' : book.format.trim().toUpperCase())
  }

  const category = (book.categoryPath || book.categoryName)?.trim()
  if (category && category !== '未分类') {
    parts.push(category)
  }

  return parts.join('｜')
}

const handleUploadSuccess = () => {
  showUploadDialog.value = false
  loadBooks()
}

const handleVersionRebuildComplete = () => {
  currentPage.value = 1
  clearSelection()
  void loadBooks()
}

const rememberCoverImage = (url: string, image: HTMLImageElement) => {
  coverImageCache.delete(url)
  coverImageCache.set(url, image)
  while (coverImageCache.size > MAX_DECODED_COVER_CACHE_SIZE) {
    const oldestUrl = coverImageCache.keys().next().value
    if (!oldestUrl) break
    coverImageCache.delete(oldestUrl)
  }
}

const preloadCoverImage = (url: string) => {
  const activeLoad = coverImageLoads.get(url)
  if (activeLoad) return activeLoad

  const cachedImage = coverImageCache.get(url)
  if (cachedImage?.complete && cachedImage.naturalWidth > 0) {
    rememberCoverImage(url, cachedImage)
    return Promise.resolve()
  }

  const image = new Image()
  image.decoding = 'async'

  const load = new Promise<void>(resolve => {
    let settled = false
    const finish = () => {
      if (settled) return
      settled = true
      window.clearTimeout(timeoutId)
      image.onload = null
      image.onerror = null
      if (image.complete && image.naturalWidth > 0) rememberCoverImage(url, image)
      resolve()
    }
    const decodeAndFinish = () => {
      const decode = image.decode?.()
      if (decode) decode.then(finish).catch(finish)
      else finish()
    }
    const timeoutId = window.setTimeout(finish, 4000)
    image.onload = decodeAndFinish
    image.onerror = finish
    image.src = url
    if (image.complete) decodeAndFinish()
  })

  coverImageLoads.set(url, load)
  void load.then(() => coverImageLoads.delete(url))
  return load
}

const prepareBookCovers = async (books: Book[]) => {
  const coverUrls = Array.from(new Set(
    books
      .slice(0, PRIORITY_COVER_COUNT)
      .filter(book => shouldLoadBookCover(book.id))
      .map(book => getCoverThumbnailUrl(book.coverUrl, viewMode.value === 'list' ? 'list' : 'card'))
      .filter((url): url is string => Boolean(url)),
  ))
  // 快图仍可一起展示；慢图继续加载，但不能阻塞整页书籍和分页操作。
  let timeoutId: number | undefined
  try {
    await Promise.race([
      Promise.all(coverUrls.map(preloadCoverImage)),
      new Promise<void>(resolve => {
        timeoutId = window.setTimeout(resolve, COVER_DISPLAY_WAIT_MS)
      }),
    ])
  } finally {
    window.clearTimeout(timeoutId)
  }
}

const loadBooks = async () => {
  const sequence = ++loadBooksSequence
  coversPreparing.value = true
  searchResultMode.value = ''
  try {
    const details = selectedSources.value.length ? selectedSources.value : undefined
    const useSemantic = semanticSearch.value && !!searchKeyword.value.trim()
    const data = await bookStore.fetchBooks(currentPage.value - 1, pageSize.value, sortBy.value, 'desc', {
      keyword: searchKeyword.value.trim() || undefined,
      semantic: useSemantic || undefined,
      format: filterFormat.value || undefined,
      status: filterStatus.value || undefined,
      categoryId: filterCategoryId.value ? Number(filterCategoryId.value) : undefined,
      includeChildren: Boolean(filterCategoryId.value) && filterIncludeChildren.value,
      tagId: filterTagId.value ? Number(filterTagId.value) : undefined,
      sourceType: filterSource.value || undefined,
      sourceSiteName: filterSource.value === 'CRAWLER' ? details : undefined,
      scanDirectoryIds: filterSource.value === 'DIRECTORY_SCAN' ? details : undefined,
    })
    if (sequence !== loadBooksSequence) return
    if (useSemantic) {
      searchResultMode.value = data.appliedSearchMode === 'hybrid' ? 'hybrid' : 'keyword-fallback'
    }
    await prepareBookCovers(data.content)
  } finally {
    if (sequence === loadBooksSequence) coversPreparing.value = false
  }
}

const handleSearch = () => {
  semanticSearch.value = false
  currentPage.value = 1
  loadBooks()
}

const handleSemanticSearch = () => {
  semanticSearch.value = true
  currentPage.value = 1
  loadBooks()
}

const handleFilterChange = (_type: 'format' | 'status' | 'category' | 'tag' | 'source') => {
  if (_type === 'category') filterIncludeChildren.value = true
  currentPage.value = 1
  loadBooks()
}

const resetFilters = () => {
  semanticSearch.value = false
  filterSource.value = ''
  sourceMenuOpen.value = false
  sourceSearch.value = ''
  sourceLoadFailed.value = false
  selectedSources.value = []
  sourceOptions.value = []
  sourceRequest++
  loadingSources.value = false
  searchKeyword.value = ''
  filterFormat.value = ''
  filterStatus.value = ''
  filterCategoryId.value = ''
  filterTagId.value = ''
  sortBy.value = 'createdAt'
  currentPage.value = 1
  loadBooks()
}

const handleToggleFavorite = async (id: number) => {
  try {
    await bookStore.toggleFavorite(id)
    message.success('操作成功')
  } catch (error) {
    message.error('操作失败')
  }
}

const handleToggleWanted = async (id: number) => {
  try {
    await bookStore.toggleWanted(id)
    message.success('操作成功')
  } catch (error) {
    message.error('操作失败')
  }
}

const handleToggleShelf = async (book: Book) => {
  try {
    if (book.onShelf) {
      await bookStore.removeFromShelf(book.id)
      message.success('已移出书架')
    } else {
      await bookStore.addToShelf(book.id)
      message.success('已加入书架')
    }
  } catch (error) {
    message.error(book.onShelf ? '移出书架失败' : '加入书架失败')
  }
}

const handleDownloadBook = async (book: Book) => {
  if (downloadingBookId.value !== null) return
  downloadingBookId.value = book.id
  try {
    await downloadBookToLocal({
      bookId: book.id,
      title: book.title,
      format: book.format,
    })
    message.success('已开始下载到本地')
  } catch (error: any) {
    message.error(error.response?.data?.message || '书籍下载失败，请稍后重试')
  } finally {
    downloadingBookId.value = null
  }
}

function captureMembershipSelection() {
  const ids = Array.from(selectedBooks.value)
  if (ids.length === 0) return null
  if (ids.length > 200) {
    message.warning('每次最多操作 200 本书，请减少勾选数量')
    return null
  }
  return ids
}

function openBatchBookLists() {
  if (membershipBusy.value) return
  const ids = captureMembershipSelection()
  if (!ids) return
  bookToAddToList.value = null
  batchListBookIds.value = ids
  showAddToListDialog.value = true
}

async function addSelectedMembership(action: 'SHELF' | 'FAVORITE') {
  if (membershipBusy.value) return
  const ids = captureMembershipSelection()
  if (!ids) return
  membershipBusy.value = true
  try {
    const updated = await bookStore.addMembershipBatch(ids, action)
    for (const book of updated) {
      if (selectedBooks.value.has(book.id)) selectedBookSnapshots.value.set(book.id, book)
    }
    message.success(`已将 ${updated.length} 本书${action === 'SHELF' ? '加入书架' : '设为收藏'}`)
  } catch (error: any) {
    message.error(error.response?.data?.message || '批量操作失败，请重试')
  } finally {
    membershipBusy.value = false
  }
}

// 多选相关函数
const toggleSelectionMode = () => {
  selectionMode.value = !selectionMode.value
  if (!selectionMode.value) {
    clearSelection()
  }
}

const toggleBookSelection = (bookId: number) => {
  if (selectedBooks.value.has(bookId)) {
    selectedBooks.value.delete(bookId)
    selectedBookSnapshots.value.delete(bookId)
  } else {
    selectedBooks.value.add(bookId)
    const book = bookStore.books.find(item => item.id === bookId)
    if (book) selectedBookSnapshots.value.set(bookId, book)
  }
}

const selectAllCurrentPage = () => {
  bookStore.books.forEach(book => {
    selectedBooks.value.add(book.id)
    selectedBookSnapshots.value.set(book.id, book)
  })
}

const clearSelection = () => {
  selectedBooks.value.clear()
  selectedBookSnapshots.value.clear()
}

const openBookMergeEntry = () => {
  if (selectedBooks.value.size >= 2) {
    openSelectedBookMerge()
    return
  }
  selectionMode.value = true
  message.info('请选择至少两本要合并的书籍，然后点击“合并书籍”')
}

const openSelectedBookMerge = () => {
  if (selectedBooks.value.size < 2 || selectedBookItems.value.length < 2) {
    message.warning('请至少选择两本要合并的书籍')
    return
  }
  showBookMergeDialog.value = true
}

const handleBookMergeComplete = async () => {
  showBookMergeDialog.value = false
  selectionMode.value = false
  clearSelection()
  currentPage.value = 1
  await loadBooks()
}

const moveSelectedToTrash = async () => {
  const bookIds = Array.from(selectedBooks.value)
  const accepted = await confirm(
    `确定将选中的 ${bookIds.length} 本书移入回收站吗？\n\nNAS 上的原始文件不会被删除或移动，可随时从回收站恢复。`,
    '移入回收站',
  )
  if (!accepted) return
  try {
    await bookStore.moveBooksToTrash(bookIds)
    clearSelection()
    message.success(`已将 ${bookIds.length} 本书移入回收站`)
    await loadBooks()
  } catch {
    message.error('批量移入回收站失败')
  }
}

const applyBatchCategory = async () => {
  try {
    await bookStore.updateBookCategories(
      Array.from(selectedBooks.value),
      batchCategoryId.value ? Number(batchCategoryId.value) : undefined,
    )
    message.success('书籍分类已更新')
    clearSelection()
  } catch {
    message.error('设置分类失败')
  }
}

const applyBatchTags = async () => {
  if (batchTagIds.value.length === 0) {
    message.warning('请先选择标签')
    return
  }
  try {
    await bookStore.updateBookTagsBatch(
      Array.from(selectedBooks.value),
      batchTagIds.value,
      batchTagMode.value,
    )
    const actionText = {
      ADD: '添加',
      REMOVE: '移除',
      REPLACE: '替换',
    }[batchTagMode.value]
    message.success(`已批量${actionText}标签`)
    batchTagIds.value = []
    clearSelection()
    await tagStore.fetchTags()
  } catch (error: any) {
    message.error(error.response?.data?.message || '批量设置标签失败')
  }
}

const openBatchScraper = (mode: 'selected' | 'all-incomplete') => {
  batchScraperMode.value = mode
  showBatchScraperDialog.value = true
}

const handleBatchScraperComplete = () => {
  showBatchScraperDialog.value = false
  loadBooks()
}

const handleCardClick = (bookId: number) => {
  if (selectionMode.value) {
    toggleBookSelection(bookId)
  } else {
    router.push(`/books/${bookId}`)
  }
}

const handleListClick = (bookId: number) => {
  if (selectionMode.value) {
    toggleBookSelection(bookId)
  } else {
    router.push(`/books/${bookId}`)
  }
}

const openQuickReader = (book:Book) => quickReader.value?.open(book)

const handleDelete = async (id: number) => {
  const result = await confirm(
    '确定将这本书移入回收站吗？\n\nNAS 上的原始文件不会被删除或移动，可随时恢复。',
    '移入回收站',
  )
  if (result) {
    try {
      await bookStore.deleteBook(id)
      message.success('已移入回收站')
    } catch (error) {
      message.error('移入回收站失败')
    }
  }
}

const handleMoreCommand = async (command: string, book: Book) => {
  switch (command) {
    case 'toggle-shelf':
      await handleToggleShelf(book)
      break
    case 'add-to-library':
      openLibraryDialog([book.id])
      break
    case 'independent-read':
      openIndependentReader(router, book)
      break
    case 'quick-read':
      openQuickReader(book)
      break
    case 'scrape':
      await handleScrapeBook(book)
      break
    case 'random-cover':
      await handleRandomCover(book)
      break
    case 'reparse':
      await handleReparseBook(book)
      break
    case 'repair':
      router.push(`/books/${book.id}/repair`)
      break
    case 'edit':
      editingBook.value = book
      showEditDialog.value = true
      break
    case 'add-to-list':
      batchListBookIds.value = []
      bookToAddToList.value = book
      showAddToListDialog.value = true
      break
    case 'delete':
      await handleDelete(book.id)
      break
  }
}

const handleRandomCover = async (book: Book) => {
  processingBookId.value = book.id
  try {
    await bookStore.randomizeBookCover(book.id)
    message.success('已随机更换书籍封面')
  } catch (error: any) {
    message.warning(error.response?.data?.message || '随机封面失败')
  } finally {
    processingBookId.value = null
  }
}

const closeAddToListDialog = () => {
  showAddToListDialog.value = false
  bookToAddToList.value = null
  batchListBookIds.value = []
}

const handleScrapeBook = (book: Book) => {
  if (processingBookId.value) return
  scrapingBook.value = book
  showScraperDialog.value = true
}

const handleReparseBook = async (book: Book) => {
  processingBookId.value = book.id
  try {
    const result = await bookStore.reparseBook(book.id)
    const chapterText =
      typeof result.chapterCount === 'number'
        ? `，共 ${result.chapterCount} 章`
        : ''
    message.success(`${result.message || '解析完成'}${chapterText}`)
  } catch (error: any) {
    message.error(error.response?.data?.message || '重新解析失败')
  } finally {
    processingBookId.value = null
  }
}

const closeEditDialog = () => {
  showEditDialog.value = false
  editingBook.value = null
}

const handleBookSaved = (book: Book) => {
  const index = bookStore.books.findIndex(item => item.id === book.id)
  if (index !== -1) bookStore.books[index] = book
  void tagStore.fetchTags()
}

const getStatusClass = (status: string) => {
  switch (status) {
    case 'READING':
      return 'tag-primary'
    case 'FINISHED':
      return 'tag-success'
    default:
      return 'tag-info'
  }
}

const getStatusText = (status: string) => {
  switch (status) {
    case 'READING':
      return '正在阅读'
    case 'FINISHED':
      return '已读完'
    default:
      return '未读'
  }
}

const formatDate = (dateStr: string) => {
  return formatChinaDate(dateStr)
}

const getTagStyle = (color?: string) => {
  const safeColor = /^#[0-9a-fA-F]{6}$/.test(color || '') ? color! : '#64748B'
  return {
    color: safeColor,
    borderColor: `${safeColor}80`,
    backgroundColor: `${safeColor}14`,
  }
}

const prevPage = () => {
  if (currentPage.value > 1) {
    currentPage.value--
    loadBooks()
  }
}

const nextPage = () => {
  if (currentPage.value < totalPages.value) {
    currentPage.value++
    loadBooks()
  }
}

const goToPage = (page: number) => {
  if (page < 1 || page > totalPages.value || page === currentPage.value) return
  currentPage.value = page
  loadBooks()
}

const handlePageSizeChange = () => {
  currentPage.value = 1
  clearSelection()
  loadBooks()
}

const handleViewModeChange = (mode: 'card' | 'compact-card' | 'list') => {
  if (viewMode.value === mode) return
  preferencesStore.setLibraryViewMode(mode)
  currentPage.value = 1
  clearSelection()
  loadBooks()
}

const viewModes = ['card', 'compact-card', 'list'] as const
const viewModeIndex = computed(() => Math.max(0, viewModes.indexOf(viewMode.value)))
const handleViewModeKey = (event: KeyboardEvent) => {
  const index = viewModeIndex.value
  const next = event.key === 'ArrowRight' ? (index + 1) % viewModes.length
    : event.key === 'ArrowLeft' ? (index + viewModes.length - 1) % viewModes.length
    : event.key === 'Home' ? 0
    : event.key === 'End' ? viewModes.length - 1 : -1
  if (next < 0) return
  event.preventDefault()
  handleViewModeChange(viewModes[next])
  ;(event.currentTarget as HTMLElement).querySelectorAll<HTMLButtonElement>('[role="tab"]')[next]?.focus()
}

function applyHomeRouteFilters() {
  searchKeyword.value = typeof route.query.search === 'string' ? route.query.search : ''
  const category = Number(route.query.categoryId)
  filterCategoryId.value = Number.isSafeInteger(category) && category > 0 ? String(category) : ''
  filterIncludeChildren.value = route.query.includeChildren !== 'false'
  if (typeof route.query.sortBy === 'string'
      && ['createdAt', 'updatedAt', 'title', 'author'].includes(route.query.sortBy)) {
    sortBy.value = route.query.sortBy
  }
}

watch(
  () => [route.query.search, route.query.categoryId, route.query.includeChildren, route.query.sortBy],
  () => {
    applyHomeRouteFilters()
    handleSearch()
  },
)

onMounted(async () => {
  void api.get<{ configured: boolean }>('/api/books/metadata-organization/status', {
    headers: { 'X-Suppress-Error-Toast': 'true' },
  }).then(({ data }) => {
    metadataOrganizationConfigured.value = data.configured
  }).catch(() => {
    metadataOrganizationConfigured.value = false
  })
  void api.get<{ available: boolean }>('/api/books/semantic-search/status', {
    headers: { 'X-Suppress-Error-Toast': 'true' },
  }).then(({ data }) => {
    semanticSearchAvailable.value = data.available
  }).catch(() => {
    semanticSearchAvailable.value = false
  })
  await preferencesStore.hydrate()
  categoryStore.refresh()
  tagStore.fetchTags()
  applyHomeRouteFilters()
  loadBooks()
})

</script>

<style scoped>
.search-mode-status {
  margin: var(--spacing-sm) 0 0;
}

.books-view {
  width: 100%;
  max-width: none;
  margin: 0 auto;
  padding: var(--spacing-lg) 0;
}

/* 页面头部 */
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: var(--spacing-xl);
}

.library-heading {
  min-width: 0;
}

.library-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--spacing-sm) var(--spacing-lg);
  margin-bottom: var(--spacing-sm);
}

.library-title-row .page-title {
  margin-bottom: 0;
}

.library-title-row .audio-segmented {
  max-width: 100%;
}

.page-header-actions {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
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

/* 筛选区 */
.filter-card {
  background: var(--surface-card);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  padding: 12px var(--spacing-lg);
  margin-bottom: var(--spacing-lg);
}

.filter-row {
  display: grid;
  grid-template-columns:
    minmax(180px, 1.8fr)
    minmax(0, 0.78fr)
    minmax(0, 0.82fr)
    minmax(0, 0.92fr)
    minmax(0, 0.86fr)
    minmax(0, 1.1fr)
    minmax(0, 0.9fr)
    auto;
  gap: 10px;
  align-items: center;
}

.search-box {
  position: relative;
  min-width: 0;
}

.search-icon {
  position: absolute;
  left: 14px;
  top: 50%;
  transform: translateY(-50%);
  pointer-events: none;
}

.search-box .input {
  padding-left: 40px;
}

.select-input {
  min-width: 140px;
}

.source-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  padding: 8px 12px;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--bg-primary);
  color: var(--text-primary);
  font-size: 14px;
  cursor: pointer;
}

.source-value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  text-align: left;
}

.source-trigger .el-icon {
  color: var(--text-tertiary);
}

.source-trigger[aria-expanded="true"] .el-icon {
  transform: rotate(180deg);
}

.source-menu {
  display: flex;
  color: var(--el-text-color-regular);
  font-size: 14px;
  max-height: 65dvh;
  overflow: auto;
}

.source-roots {
  flex: 1;
  min-width: 108px;
}

.source-menu button,
.source-list label {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  border: 0;
  border-radius: 6px;
  padding: 6px 10px;
  background: transparent;
  color: inherit;
  font: inherit;
  cursor: pointer;
}

.source-roots button {
  width: 100%;
  justify-content: space-between;
}

.source-menu button:enabled:hover,
.source-list label:hover {
  background: var(--el-fill-color-light);
}

.source-menu .source-roots [aria-pressed="true"] {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-weight: 600;
}

.source-trigger:focus-visible,
.source-menu :focus-visible {
  outline: 2px solid var(--el-color-primary);
  outline-offset: -2px;
}

.source-children {
  flex: 0 1 72%;
  min-width: 0;
  margin-left: 6px;
  padding: 4px 4px 4px 10px;
  border-left: 1px solid var(--el-border-color-lighter);
}

.source-search {
  box-sizing: border-box;
  width: 100%;
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  padding: 7px 9px;
  background: var(--el-bg-color);
  color: inherit;
}

.source-tools {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}

.source-tools button {
  padding-inline: 6px;
  color: var(--el-color-primary);
}

.source-tools button:disabled {
  cursor: default;
  color: var(--el-text-color-disabled);
}

.source-tools span {
  margin-left: auto;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.source-list {
  max-height: min(260px, 38dvh);
  overflow-y: auto;
  overscroll-behavior: contain;
}

.source-list label {
  overflow-wrap: anywhere;
}

.source-path {
  display: block;
  margin-top: 2px;
  color: var(--el-text-color-secondary);
}

.source-list input {
  flex: none;
  accent-color: var(--el-color-primary);
}

.filter-row > .select-input {
  width: 100%;
  min-width: 0;
}

.filter-select-label {
  flex: none;
  color: var(--text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: 600;
  white-space: nowrap;
}

.filter-select-label::after {
  content: '·';
  margin-left: 6px;
  color: var(--border-color);
}

.select-input :deep(.el-select__wrapper) {
  min-height: 44px;
  border-radius: var(--radius-md);
  background: var(--bg-primary);
  box-shadow: none;
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
}

.filter-actions {
  display: flex;
  gap: var(--spacing-sm);
  white-space: nowrap;
}

/* 视图切换 */
.view-controls {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-lg);
}

.btn-group {
  display: inline-flex;
  background: var(--surface-card);
  border-radius: var(--radius-lg);
  padding: 4px;
  gap: 2px;
  border: 1px solid var(--border-color-light);
}

.btn-group .btn {
  padding: 8px 16px;
  border-radius: var(--radius-md);
  background: transparent;
  border: none;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  transition: all 0.2s ease;
}

.btn-group .btn:hover {
  background: var(--surface-hover);
  transform: none;
  box-shadow: none;
}

.btn-group .btn.active {
  background: transparent;
  color: var(--primary);
  box-shadow: none;
}

.btn-group {
  position: relative;
  display: inline-grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  padding: 3px;
  gap: 0;
  isolation: isolate;
}

.view-mode-slider {
  position: absolute;
  z-index: -1;
  inset: 3px auto 3px 3px;
  width: calc((100% - 6px) / 3);
  border: 1px solid var(--border-color-light);
  border-radius: var(--radius-md);
  background: var(--surface-elevated);
  transition: transform 250ms cubic-bezier(.2, .8, .2, 1);
}

.btn-group .btn {
  flex: 1 1 0;
  min-width: 0;
  white-space: nowrap;
}

.btn-group .btn:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: -2px;
}

.selection-controls {
  display: flex;
  gap: var(--spacing-sm);
}

.selection-controls .btn {
  padding: 8px 16px;
  border-radius: var(--radius-md);
  font-size: var(--font-size-sm);
  background: var(--surface-card);
  border: 1px solid var(--border-color);
  color: var(--text-secondary);
  transition: all 0.2s ease;
}

.selection-controls .btn:hover {
  background: var(--surface-hover);
  border-color: var(--primary);
  color: var(--primary);
  transform: none;
  box-shadow: none;
}

.selection-controls .btn.active {
  background: var(--primary);
  border-color: var(--primary);
  color: white;
  box-shadow: 0 2px 8px var(--primary-alpha-30);
}

/* 批量操作工具栏 */
.batch-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-md);
  align-items: flex-start;
  padding: var(--spacing-md) var(--spacing-lg);
  margin-bottom: var(--spacing-lg);
  background: var(--surface-card);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  animation: slideDown 0.3s ease;
}

@keyframes slideDown {
  from {
    opacity: 0;
    transform: translateY(-10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.selection-count {
  flex: 0 0 auto;
  padding-block: 8px;
  white-space: nowrap;
  font-weight: 500;
  color: var(--text-primary);
}

.batch-actions {
  display: flex;
  flex: 1 1 640px;
  flex-wrap: wrap;
  min-width: 0;
  gap: var(--spacing-md);
  align-items: center;
}

.batch-action-group {
  display: flex;
  flex: 0 1 auto;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--spacing-sm);
  min-width: 0;
  max-width: 100%;
}

.batch-actions .btn {
  flex: 0 0 auto;
  min-height: 36px;
  white-space: nowrap;
  padding: 8px 16px;
  border-radius: var(--radius-md);
  font-size: var(--font-size-sm);
}

.batch-actions .btn-text {
  color: var(--text-secondary);
  background: transparent;
  border: none;
}

.batch-actions .btn-text:hover {
  color: var(--primary);
  background: var(--primary-alpha-10);
}

.batch-category-select {
  width: 200px;
}

.batch-tag-select {
  width: 210px;
}

.batch-tag-mode {
  width: 130px;
}

.batch-actions .el-select {
  flex: 0 1 auto;
  min-width: 0;
  max-width: 100%;
}

.batch-actions :deep(.el-select__wrapper) {
  min-height: 36px;
}

.batch-trash-button {
  color: var(--danger, #dc2626);
  border-color: color-mix(in srgb, var(--danger, #dc2626) 45%, transparent);
}

@media (max-width: 640px) {
  .page-header {
    gap: var(--spacing-md);
    flex-direction: column;
  }

  .page-header-actions {
    width: 100%;
    flex-wrap: wrap;
  }

  .page-header-actions > .btn,
  .page-header-actions > .el-dropdown {
    flex: 1 1 calc(50% - var(--spacing-sm));
  }

  .page-header-actions > .el-dropdown > .btn {
    width: 100%;
  }
}

/* 复选框样式 */
.book-select-checkbox {
  position: absolute;
  z-index: 10;
  top: var(--spacing-md);
  left: var(--spacing-md);
}

.list-select-checkbox {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: var(--spacing-md);
  flex-shrink: 0;
}

.book-select-checkbox input,
.list-select-checkbox input {
  width: 20px;
  height: 20px;
  cursor: pointer;
  accent-color: var(--primary);
}

/* 选中状态 */
.book-card.selected {
  border-color: var(--primary);
  box-shadow: 0 0 0 2px var(--primary-alpha-30);
}

.book-list-item.selected {
  background: var(--primary-alpha-10);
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

/* 书籍网格 */
.books-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: var(--spacing-lg);
  margin-bottom: var(--spacing-xl);
}

.books-grid-compact {
  grid-template-columns: repeat(auto-fill, minmax(112px, 1fr));
  gap: var(--spacing-md);
}

.books-grid-compact .book-cover {
  height: 150px;
}

.books-grid-compact .book-info {
  padding: var(--spacing-xs) var(--spacing-sm);
}

.books-grid-compact .book-title {
  font-size: var(--font-size-sm);
}

.books-grid-compact .book-tag-list {
  gap: 2px;
  min-height: 17px;
}

.books-grid-compact .book-tag-chip {
  max-width: 62px;
  padding: 1px 4px;
  font-size: 9px;
}

.books-grid-compact .book-cover-actions {
  gap: 3px;
  padding: 5px;
}

.books-grid-compact .action-btn {
  --card-action-size: 24px;
  min-width: 16px;
  width: 24px;
  font-size: 12px;
}

.book-card {
  position: relative;
  background: var(--surface-card);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
  cursor: pointer;
  contain: layout paint style;
  content-visibility: auto;
  contain-intrinsic-size: 250px;
  transition:
    transform var(--transition-normal),
    box-shadow var(--transition-normal),
    border-color var(--transition-normal);
}

.book-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 24px rgba(0, 0, 0, 0.12);
}

.book-cover {
  height: 200px;
  position: relative;
  overflow: hidden;
}

.cover-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: filter 0.2s ease, transform 0.2s ease;
}

.cover-image.is-hidden {
  filter: blur(16px);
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
  font-size: 40px;
  font-weight: 600;
}

.book-meta-badge {
  position: absolute;
  bottom: 8px;
  left: 8px;
  right: 46px;
  width: fit-content;
  max-width: calc(100% - 54px);
  padding: 3px 7px;
  overflow: hidden;
  color: rgba(255, 255, 255, 0.95);
  font-size: 10px;
  font-weight: 500;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
  background: rgba(15, 23, 42, 0.42);
  border: 1px solid rgba(255, 255, 255, 0.68);
  border-radius: 4px;
}

.book-info {
  padding: var(--spacing-sm) var(--spacing-md);
}

.book-title {
  font-size: var(--font-size-base);
  font-weight: 500;
  color: var(--text-primary);
  margin-bottom: var(--spacing-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.book-tag-list {
  display: flex;
  align-items: center;
  gap: 4px;
  min-height: 20px;
  margin-bottom: var(--spacing-xs);
  overflow: hidden;
}

.book-tag-chip {
  display: inline-flex;
  align-items: center;
  flex: 0 0 auto;
  max-width: 92px;
  padding: 2px 6px;
  border: 1px solid;
  border-radius: 999px;
  font-size: 10px;
  line-height: 1.3;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.book-tag-more {
  color: var(--text-secondary);
  font-size: 10px;
}

.book-cover-actions {
  position: absolute;
  z-index: 3;
  top: 0;
  right: 0;
  left: 0;
  display: flex;
  justify-content: flex-end;
  gap: 4px;
  padding: 8px;
  background: rgba(15, 23, 42, 0.72);
  border-bottom: 1px solid rgba(255, 255, 255, 0.22);
  opacity: 0;
  transform: translateY(-105%);
  transition:
    transform 0.24s ease,
    opacity 0.2s ease;
}

.book-card:hover .book-cover-actions,
.book-card:focus-within .book-cover-actions {
  opacity: 1;
  transform: translateY(0);
}

.action-btn {
  --card-action-size: 30px;
  flex: 0 1 var(--card-action-size);
  min-width: 22px;
  width: 30px;
  height: auto;
  aspect-ratio: 1;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, 0.34);
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.16);
  cursor: pointer;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s ease;
  color: rgba(255, 255, 255, 0.96);
  position: relative;
  overflow: hidden;
}

.action-btn::before {
  content: '';
  position: absolute;
  inset: 0;
  background: currentColor;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.action-btn:hover {
  transform: translateY(-1px);
  background: rgba(255, 255, 255, 0.28);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.2);
}

.action-btn:hover::before {
  opacity: 0.08;
}

.action-btn:active {
  transform: translateY(0);
}

.action-icon {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.action-btn.active-favorite {
  background: rgba(254, 243, 199, 0.88);
  border-color: rgba(253, 230, 138, 0.94);
  color: #b45309;
}

.action-btn.active-wanted {
  background: rgba(252, 231, 243, 0.88);
  border-color: rgba(251, 207, 232, 0.94);
  color: #be185d;
}

.action-btn.active-shelf {
  color: #166534;
  background: rgba(220, 252, 231, 0.9);
  border-color: rgba(134, 239, 172, 0.95);
}

.more-trigger {
  display: grid;
  width: 100%;
  height: 100%;
  place-items: center;
  color: inherit;
  outline: none;
}

.action-btn.is-processing {
  opacity: 0.55;
  cursor: wait;
}

.more-list-button {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

/* 书籍列表 */
.books-list {
  background: var(--surface-card);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  border: var(--glass-border);
  border-radius: var(--radius-lg);
  overflow: hidden;
  margin-bottom: var(--spacing-xl);
}

.book-list-item {
  display: flex;
  align-items: center;
  padding: var(--spacing-md) var(--spacing-lg);
  border-bottom: 1px solid var(--border-color-light);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.book-list-item:last-child {
  border-bottom: none;
}

.book-list-item:hover {
  background: var(--surface-hover);
}

.book-cover-small {
  position: relative;
  width: 50px;
  height: 70px;
  border-radius: var(--radius-sm);
  overflow: hidden;
  margin-right: var(--spacing-md);
  flex-shrink: 0;
  box-shadow: var(--shadow-sm);
}

.book-cover-small img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: filter 0.2s ease, transform 0.2s ease;
}

.book-cover-small img.is-hidden {
  filter: blur(16px);
  transform: scale(1.18);
}

.no-cover-small {
  width: 100%;
  height: 100%;
  background: var(--primary-gradient);
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-size: var(--font-size-lg);
  font-weight: 600;
}

.book-list-info {
  flex: 1;
  min-width: 0;
}

.book-list-title {
  font-size: var(--font-size-base);
  font-weight: 500;
  color: var(--text-primary);
  margin-bottom: var(--spacing-xs);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.book-list-author {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}

.book-list-meta {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  margin: 0 var(--spacing-lg);
}

.book-date {
  font-size: var(--font-size-sm);
  color: var(--text-tertiary);
  min-width: 80px;
  text-align: right;
}

.book-list-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  align-items: center;
  gap: var(--spacing-sm);
}

.list-state-button {
  white-space: nowrap;
}

.list-state-button.is-favorite {
  background: rgba(254, 243, 199, 0.7);
  color: #b45309;
}

.list-state-button.is-wanted {
  background: rgba(252, 231, 243, 0.7);
  color: #be185d;
}

.list-state-button.is-on-shelf {
  color: #166534;
  background: rgba(220, 252, 231, 0.72);
}

.btn-danger {
  color: var(--danger) !important;
}

.btn-danger:hover {
  background: var(--danger-alpha-10, rgba(255, 59, 48, 0.1)) !important;
}

/* 分页 */
.pagination {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: var(--spacing-md);
  flex-wrap: wrap;
}

.page-size-control {
  display: inline-flex;
  align-items: center;
  gap: var(--spacing-xs);
  color: var(--text-on-page-bg-secondary);
  font-size: var(--font-size-sm);
}

.page-size-select {
  width: 94px;
}

.page-size-select :deep(.el-select__wrapper) {
  min-height: 36px;
  border-radius: var(--radius-md);
  background: var(--surface-card);
}

.page-info {
  color: var(--text-on-page-bg-secondary);
  font-size: var(--font-size-sm);
}

.page-number-list {
  display: inline-flex;
  align-items: center;
  gap: var(--spacing-xs);
}

.page-number-button {
  min-width: 36px;
  height: 36px;
  padding: 0 8px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: var(--surface-card);
  color: var(--text-primary);
  font: inherit;
  cursor: pointer;
  transition: all var(--transition-fast);
}

.page-number-button:hover {
  border-color: var(--primary);
  color: var(--primary);
  background: var(--primary-alpha-10);
}

.page-number-button.active {
  border-color: var(--primary);
  background: var(--primary);
  color: white;
  cursor: default;
}

.page-ellipsis {
  min-width: 24px;
  color: var(--text-on-page-bg-secondary);
  text-align: center;
}

/* 响应式 */
@media (max-width: 768px), (max-width: 1024px) and (max-height: 500px) and (pointer: coarse) {
  .view-controls {
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
  }

  .btn-group {
    display: grid;
    width: 100%;
  }

  .selection-controls {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 8px;
  }

  .selection-controls .btn {
    padding: 10px;
    white-space: nowrap;
  }

  .batch-toolbar {
    align-items: stretch;
    flex-direction: column;
    padding: 14px;
  }

  .batch-actions {
    flex: 0 1 auto;
    flex-wrap: wrap;
    gap: 8px;
    min-width: 0;
  }

  .batch-action-group {
    width: 100%;
  }

  .batch-actions .el-select {
    width: 100%;
    min-width: 0;
  }

  .pagination {
    flex-wrap: wrap;
    gap: 10px;
  }
  .filter-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .filter-row > .search-box,
  .filter-actions {
    grid-column: 1 / -1;
  }

  .filter-card {
    padding: 10px 14px;
    border-radius: 18px;
  }

  .books-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
  }

  .book-cover {
    height: auto;
    aspect-ratio: 3 / 4;
  }

  .book-info {
    padding: 10px;
  }

  .book-list-item {
    flex-wrap: wrap;
    gap: 10px;
  }

  .search-box {
    width: 100%;
    min-width: 0;
  }

  .filter-actions {
    width: 100%;
  }

  .book-list-meta {
    display: none;
  }

  .list-action-label {
    display: none;
  }
}

@media (hover: none), (pointer: coarse) {
  .book-cover-actions {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .view-mode-slider {
    transition: none;
  }
  .book-cover-actions,
  .cover-image,
  .book-cover-small img {
    transition: none;
  }
}
</style>
