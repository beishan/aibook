import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { loadWebsiteSettings } from '@/utils/siteSettings'
import { installRouteLoadRecovery } from '@/utils/routeLoadRecovery'
import { message } from '@/utils/message'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { requiresAuth: false },
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { requiresAuth: false },
  },
  {
    path: '/comic/:id/:versionId',
    name: 'ComicReader',
    component: () => import('@/views/ComicReaderView.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/',
    name: 'Layout',
    component: () => import('@/layouts/ThemeLayoutWrapper.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: 'libraries',
        name: 'Libraries',
        component: () => import('@/views/LibrariesView.vue'),
      },
      {
        path: 'libraries/:libraryId',
        name: 'PersonalLibrary',
        component: () => import('@/views/PersonalLibraryView.vue'),
        meta: { libraryTab: 'home' },
      },
      {
        path: 'libraries/:libraryId/shelf',
        name: 'LibraryShelf',
        component: () => import('@/views/PersonalLibraryView.vue'),
        meta: { libraryTab: 'shelf' },
      },
      {
        path: 'libraries/:libraryId/booklists',
        name: 'LibraryLists',
        component: () => import('@/views/PersonalLibraryView.vue'),
        meta: { libraryTab: 'lists' },
      },
      {
        path: 'libraries/:libraryId/booklists/:listId',
        name: 'LibraryList',
        component: () => import('@/views/PersonalLibraryView.vue'),
        meta: { libraryTab: 'shelf' },
      },
      {
        path: 'libraries/:libraryId/favorites',
        name: 'LibraryFavorites',
        component: () => import('@/views/PersonalLibraryView.vue'),
        meta: { libraryTab: 'favorites' },
      },
      {
        path: 'libraries/:libraryId/settings',
        name: 'LibrarySettings',
        component: () => import('@/views/PersonalLibraryView.vue'),
        meta: { libraryTab: 'settings' },
      },
      {
        path: 'audiobooks',
        name: 'Audiobooks',
        component: () => import('@/views/AudiobooksView.vue'),
      },
      {
        path: 'audiobooks/:id',
        name: 'AudiobookDetail',
        component: () => import('@/views/AudiobookDetailView.vue'),
      },
      {
        path: 'audiobooks/:id/listen',
        name: 'AudiobookPlayer',
        component: () => import('@/views/AudiobookPlayerView.vue'),
      },
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/HomeView.vue'),
      },
      {
        path: 'curation',
        name: 'Curation',
        component: () => import('@/views/CurationView.vue'),
      },
      {
        path: 'books',
        name: 'Books',
        component: () => import('@/views/BooksView.vue'),
      },
      {
        path: 'books/:id',
        name: 'BookDetail',
        component: () => import('@/views/BookDetailView.vue'),
      },
      {
        path: 'rewrite',
        name: 'RewriteList',
        component: () => import('@/views/RewriteListView.vue'),
      },
      {
        path: 'rewrite/:projectId',
        name: 'RewriteEditor',
        component: () => import('@/views/RewriteEditorView.vue'),
      },
      {
        path: 'series',
        name: 'Series',
        component: () => import('@/views/SeriesView.vue'),
      },
      {
        path: 'books/:id/repair',
        name: 'TextRepair',
        component: () => import('@/views/TextRepairView.vue'),
      },
      {
        path: 'text-repair',
        name: 'TextRepairConfig',
        component: () => import('@/views/TextRepairConfigView.vue'),
      },
      {
        path: 'format-conversion',
        name: 'FormatConversion',
        component: () => import('@/views/FormatConversionView.vue'),
      },
      {
        path: 'crawler',
        name: 'Crawler',
        component: () => import('@/views/CrawlerView.vue'),
      },
      {
        path: 'crawler/books/:id/trial',
        name: 'CrawlerTrialReader',
        component: () => import('@/views/CrawlerTrialReaderView.vue'),
      },
      {
        path: 'reader/:id',
        name: 'Reader',
        component: () => import('@/views/ReaderView.vue'),
      },
      {
        path: 'shelf',
        name: 'Shelf',
        component: () => import('@/views/ShelfView.vue'),
      },
      {
        path: 'recommendations',
        name: 'Recommendations',
        component: () => import('@/views/RecommendationsView.vue'),
      },
      {
        path: 'statistics',
        name: 'Statistics',
        component: () => import('@/views/ReadingStatisticsView.vue'),
      },
      {
        path: 'booklists/:id',
        name: 'BookList',
        component: () => import('@/views/BookListView.vue'),
      },
      {
        path: 'connections',
        name: 'Connections',
        redirect: { path: '/settings', query: { tab: 'connections' } },
      },
      {
        path: 'categories',
        name: 'Categories',
        redirect: { path: '/settings', query: { tab: 'categories' } },
      },
      {
        path: 'tags',
        name: 'Tags',
        redirect: { path: '/settings', query: { tab: 'tags' } },
      },
      {
        path: 'authors',
        name: 'Authors',
        redirect: { path: '/settings', query: { tab: 'authors' } },
      },
      {
        path: 'settings',
        name: 'Settings',
        component: () => import('@/views/SettingsView.vue'),
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

installRouteLoadRecovery(router, message.error)

// 路由守卫
router.beforeEach(async (to, _from, next) => {
  const token = localStorage.getItem('token')

  if (to.meta.requiresAuth && !token) {
    next({ path: '/login', query: { redirect: to.fullPath } })
  } else if ((to.path === '/login' || to.path === '/register') && token) {
    next('/')
  } else if (to.path === '/register' && !(await loadWebsiteSettings()).registrationEnabled) {
    next('/login')
  } else {
    next()
  }
})

export default router
