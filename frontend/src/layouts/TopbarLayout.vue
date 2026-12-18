<template>
  <div class="layout-container">
    <!-- 顶部导航栏 -->
    <header class="layout-header">
      <div class="header-content">
        <div class="header-left">
          <div class="logo" @click="router.push('/')">
            <span class="logo-icon">📚</span>
            <span class="logo-text">汗牛充栋</span>
          </div>
        </div>

        <nav class="header-nav">
          <template v-for="item in desktopMenuItems" :key="item.path">
            <el-dropdown v-if="item.path === '/tools'" trigger="click">
              <button
                type="button"
                class="nav-item tools-trigger"
                :class="{ active: toolItems.some(tool => isActiveRoute(tool.path)) }"
                aria-label="工具菜单"
              >
                <span class="nav-icon" aria-hidden="true">{{ item.icon }}</span>
                <span class="nav-text">工具</span>
                <svg
                  class="tools-chevron"
                  width="12"
                  height="12"
                  viewBox="0 0 12 12"
                  fill="none"
                  aria-hidden="true"
                  focusable="false"
                >
                  <path d="M3 4.5 6 7.5 9 4.5" />
                </svg>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="tool in toolItems"
                    :key="tool.path"
                    class="topbar-tool-item"
                    :class="{ 'is-active-tool': isActiveRoute(tool.path) }"
                    @click="router.push(tool.path)"
                  >
                    <span class="tool-item-icon" aria-hidden="true">{{ tool.icon }}</span>
                    <span>{{ tool.title }}</span>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <router-link
              v-else
              :to="item.path"
              class="nav-item"
              :class="{ active: isActiveRoute(item.path) }"
            >
              <span class="nav-icon">{{ item.icon }}</span>
              <span class="nav-text">{{ item.title }}</span>
            </router-link>
          </template>
        </nav>

        <div class="header-right">
          <div class="search-box">
            <span class="search-icon">🔍</span>
            <input
              v-model="searchKeyword"
              type="text"
              class="search-input"
              placeholder="搜索书籍..."
              @keyup.enter="handleSearch"
            />
          </div>

          <div class="user-menu" @click="showDropdown = !showDropdown">
            <div class="user-avatar">
              <img v-if="userStore.avatarObjectUrl" :src="userStore.avatarObjectUrl" alt="用户头像" />
              <template v-else>
                {{ userStore.userInfo?.username?.charAt(0)?.toUpperCase() || 'U' }}
              </template>
            </div>
            <span class="username">
              {{ userStore.userInfo?.nickname || userStore.userInfo?.username || '用户' }}
            </span>

            <Transition name="fade">
              <div v-if="showDropdown" class="dropdown-menu">
                <div class="dropdown-item" @click="handleLogout">
                  <span class="dropdown-icon">🚪</span>
                  <span>退出登录</span>
                </div>
              </div>
            </Transition>
          </div>
        </div>
      </div>
    </header>

    <!-- 内容区 -->
    <main
      class="layout-main"
      :class="{
        'library-layout-main': route.path === '/books' || route.path === '/audiobooks',
        'home-layout-main': route.path === '/',
      }"
    >
      <router-view v-slot="{ Component }">
        <Transition name="fade" mode="out-in">
          <component :is="Component" />
        </Transition>
      </router-view>
    </main>

    <nav class="mobile-nav" aria-label="手机端主导航">
      <router-link
        v-for="item in menuItems"
        :key="item.path"
        :to="item.path"
        class="mobile-nav-item"
        :class="{ active: isActiveRoute(item.path) }"
        :aria-label="item.title"
      >
        <span aria-hidden="true">{{ item.icon }}</span>
        <small>{{ item.title }}</small>
      </router-link>
    </nav>
  </div>
</template>

<script setup lang="ts">
import { sortNavigationMenu } from '@/utils/navigationMenu'
import { usePreferencesStore } from '@/stores/preferences'
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { confirm } from '@/utils/message'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const searchKeyword = ref('')
const showDropdown = ref(false)

const baseMenuItems = [
  { path: '/', icon: '🏠', title: '首页' },
  { path: '/books', icon: '📚', title: '书库' },
  { path: '/curation', icon: '🗂️', title: '书库整理' },
  { path: '/rewrite', icon: '✎', title: '重写' },
  { path: '/shelf', icon: '📖', title: '书架' },
  { path: '/libraries', icon: '🏛️', title: '图书馆' },
  { path: '/recommendations', icon: '📚', title: '推荐阅读' },
  { path: '/text-repair', icon: '🔧', title: '内容修复' },
  { path: '/format-conversion', icon: '🔄', title: '格式转换' },
  { path: '/crawler', icon: '🕸️', title: '书籍爬虫' },
  { path: '/statistics', icon: '📊', title: '阅读统计' },
  { path: '/settings', icon: '⚙️', title: '设置' },
]

const toolItems = [
  { path: '/text-repair', icon: '🔧', title: '内容修复' },
  { path: '/rewrite', icon: '✎', title: '重写' },
  { path: '/format-conversion', icon: '🔄', title: '格式转换' },
]
const preferencesStore = usePreferencesStore()
const menuItems = computed(() => sortNavigationMenu(baseMenuItems, preferencesStore.navigationMenuOrder))
const desktopMenuItems = computed(() => sortNavigationMenu([
  ...baseMenuItems.filter(item => !toolItems.some(tool => tool.path === item.path)),
  { path: '/tools', icon: '🧰', title: '工具' },
], preferencesStore.navigationMenuOrder))

const isActiveRoute = (path: string) => {
  if (path === '/') return route.path === '/'
  return route.path.startsWith(path)
}

const handleSearch = () => {
  if (searchKeyword.value.trim()) {
    router.push({ path: '/books', query: { search: searchKeyword.value } })
  }
}

const handleLogout = async () => {
  const result = await confirm('确定要退出登录吗？')
  if (result) {
    userStore.logout()
    router.push('/login')
  }
  showDropdown.value = false
}

const handleClickOutside = (e: MouseEvent) => {
  const target = e.target as HTMLElement
  if (!target.closest('.user-menu')) {
    showDropdown.value = false
  }
}

onMounted(() => document.addEventListener('click', handleClickOutside))
onUnmounted(() => document.removeEventListener('click', handleClickOutside))
</script>

<style scoped>
.layout-container {
  --topbar-content-width: 1600px;

  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: var(--bg-page-gradient);
}

/* 顶部导航栏 */
.layout-header {
  position: sticky;
  top: 0;
  z-index: 100;
  background: var(--nav-bg);
  border-bottom: 1px solid var(--border-color);
  box-shadow: var(--shadow-sm);
  color: var(--nav-text-primary, var(--text-primary));
  backdrop-filter: var(--glass-blur);
}

.header-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
  max-width: var(--topbar-content-width);
  margin: 0 auto;
  gap: var(--spacing-md);
  padding: 0 var(--spacing-lg);
  height: 64px;
}

.header-left {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}

.logo {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  cursor: pointer;
}

.logo-icon {
  font-size: 28px;
}

.logo-text {
  font-size: var(--font-size-xl);
  font-weight: 700;
  color: var(--nav-text-primary, var(--text-primary));
}

/* 水平导航 */
.header-nav {
  flex: 1;
  min-width: 0;
  overflow-x: auto;
  display: flex;
  align-items: center;
  gap: var(--spacing-xs);
}

.nav-item {
  flex-shrink: 0;
  white-space: nowrap;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border-radius: var(--radius-xl);
  text-decoration: none;
  color: var(--nav-text-secondary, var(--text-secondary));
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: all var(--transition-fast);
}

.tools-trigger {
  border: 0;
  background: transparent;
  cursor: pointer;
  font-family: inherit;
}

.tools-chevron {
  flex: 0 0 12px;
  align-self: center;
  margin-left: 2px;
  opacity: 0.65;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.tools-trigger:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: 2px;
}

:global(.el-dropdown-menu__item.topbar-tool-item) {
  gap: 12px;
  padding-inline: 14px;
}

:global(.topbar-tool-item .tool-item-icon) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  flex: 0 0 24px;
}

:global(.el-dropdown-menu__item.is-active-tool) {
  color: var(--primary);
  background: var(--primary-alpha-10);
}

.nav-item:hover {
  background: var(--surface-hover);
  color: var(--nav-text-primary, var(--text-primary));
}

.nav-item.active {
  background: var(--primary-alpha-10);
  color: var(--primary);
}

.nav-icon {
  font-size: 16px;
}

.header-right {
  display: flex;
  align-items: center;
  gap: var(--spacing-md);
  flex-shrink: 0;
}

/* 搜索框 */
.search-box {
  position: relative;
  display: flex;
  align-items: center;
}

.search-icon {
  position: absolute;
  left: 12px;
  font-size: 14px;
  pointer-events: none;
}

.search-input {
  width: 200px;
  padding: 8px 14px 8px 36px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-xl);
  font-size: var(--font-size-sm);
  background: var(--surface-card);
  transition: all var(--transition-normal);
  outline: none;
  color: var(--text-primary);
}

.search-input:focus {
  width: 260px;
  border-color: var(--primary);
  box-shadow: 0 0 0 3px var(--primary-alpha-10);
}

.search-input::placeholder {
  color: var(--text-tertiary);
}

/* 用户菜单 */
.user-menu {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  padding: 6px 0 6px 6px;
  border-radius: var(--radius-xl);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.user-menu:hover {
  background: var(--surface-hover);
}

.user-avatar {
  order: 1;
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-full);
  background: var(--primary-gradient);
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-weight: 600;
  font-size: var(--font-size-base);
  overflow: hidden;
}

.user-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.username {
  font-weight: 500;
  color: var(--nav-text-primary, var(--text-primary));
  font-size: var(--font-size-sm);
}

.dropdown-menu {
  position: absolute;
  top: 100%;
  right: 0;
  margin-top: var(--spacing-sm);
  min-width: 160px;
  background: var(--surface-elevated);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
}

.dropdown-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  padding: 12px 16px;
  color: var(--danger);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.dropdown-item:hover {
  background: var(--surface-hover);
}

.dropdown-icon {
  font-size: 16px;
}

/* 内容区 */
.layout-main {
  flex: 1;
  padding: var(--spacing-lg);
  max-width: var(--topbar-content-width);
  margin: 0 auto;
  width: 100%;
}

.layout-main.library-layout-main,
.layout-main.home-layout-main {
  max-width: none;
}

/* 常规页面与导航共用宽度，移除页面根容器的二次限宽与横向留白。 */
.layout-container:not(.app-layout--immersive)
  .layout-main:not(.library-layout-main):not(.home-layout-main) > :deep(*) {
  width: 100%;
  min-width: 0;
  max-width: none;
  margin-inline: 0;
  padding-inline: 0;
}

.mobile-nav {
  display: none;
}

/* 动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.fade-enter-from {
  opacity: 0;
  transform: translateY(10px);
}

.fade-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}

/* 响应式 */
@media (max-width: 768px) {
  .header-content {
    padding: 0 var(--spacing-md);
    height: 56px;
  }

  .header-nav {
    display: none;
  }

  .search-input {
    width: 140px;
  }

  .search-input:focus {
    width: 180px;
  }

  .username {
    display: none;
  }

  .layout-main {
    padding: var(--spacing-md);
    padding-bottom: calc(76px + env(safe-area-inset-bottom));
  }

  .mobile-nav {
    position: fixed;
    right: 0;
    bottom: 0;
    left: 0;
    z-index: 100;
    display: flex;
    gap: 4px;
    overflow-x: auto;
    padding: 6px 8px calc(6px + env(safe-area-inset-bottom));
    border-top: 1px solid var(--border-color);
    background: color-mix(in srgb, var(--nav-bg) 94%, transparent);
    backdrop-filter: blur(18px);
    overscroll-behavior-inline: contain;
    scrollbar-width: none;
  }

  .mobile-nav::-webkit-scrollbar {
    display: none;
  }

  .mobile-nav-item {
    display: grid;
    min-width: 64px;
    min-height: 50px;
    flex: 1 0 64px;
    place-items: center;
    gap: 2px;
    border-radius: 12px;
    color: var(--nav-text-secondary, var(--text-secondary));
    text-decoration: none;
  }

  .mobile-nav-item span {
    font-size: 18px;
  }

  .mobile-nav-item small {
    font-size: 10px;
    white-space: nowrap;
  }

  .mobile-nav-item.active {
    background: var(--primary-alpha-10);
    color: var(--primary);
    font-weight: 700;
  }
}
</style>
