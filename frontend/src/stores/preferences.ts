import { CHAPTER_TITLE_STYLES, type ChapterTitleStyle } from '@/reader/chapterTitle'
import { defaultNavigationMenuOrder, normalizeNavigationMenuOrder } from '@/utils/navigationMenu'
import { isBookNameMaskCharacter, normalizeBookNameMaskCharacter, normalizeBookNamePrefixLength, type BookNameMaskMode } from '@/utils/bookName'
import { parseStatisticsWindow } from '../utils/crawlerStatistics'
import { defineStore } from 'pinia'
import { ref } from 'vue'
import api from '@/utils/api'
import { useThemeStore } from '@/stores/theme'
import { useFontStore } from '@/stores/font'
import {
  DEFAULT_THEME_BACKGROUND_SETTINGS,
  THEMES,
  type ThemeBackgroundConfig,
  type ThemeBackgroundSettings,
  type ThemeId,
} from '@/types/theme'
import { normalizeThemeBackgroundConfig } from '@/utils/themeBackground'

export type ShelfViewMode = 'grid' | 'list'
export type ShelfCardSize = 'small' | 'medium' | 'large'
export type LibraryViewMode = 'card' | 'compact-card' | 'list'
export type CrawlerDiscoveryViewMode = 'table' | 'card'
export type CrawlerBookViewMode = 'table' | 'card'
export type ScraperTrialViewMode = 'table' | 'card'
export const CRAWLER_POLLING_INTERVAL_OPTIONS = [1, 3, 5, 10, 30] as const
export type CrawlerPollingIntervalSeconds = number
export type DockIconStyle = 'minimal' | 'skeuomorphic' | 'macos26' | 'custom'
export type DockNavigationKey = 'libraries' | 'recommendations' | 'home' | 'library' | 'curation' | 'rewrite' | 'shelf' | 'repair' | 'conversion' | 'crawler' | 'statistics' | 'settings'
export type DockNavigationIcon = 'home' | 'library' | 'curation' | 'libraries' | 'rewrite' | 'shelf' | 'repair' | 'conversion' | 'crawler' | 'statistics' | 'settings' | 'trashEmpty' | 'trashFull'
export interface DockNavigationItem {
  key: DockNavigationKey
  title: string
  icon: DockNavigationIcon
  iconExplicit?: boolean
  enabled: boolean
  order: number
}

export const DEFAULT_DOCK_NAVIGATION_ITEMS: DockNavigationItem[] = [
  { key: 'home', title: '首页', icon: 'home', enabled: true, order: 0 },
  { key: 'library', title: '书库', icon: 'library', enabled: true, order: 1 },
  { key: 'curation', title: '书库整理', icon: 'curation', enabled: true, order: 2 },
  { key: 'rewrite', title: '重写', icon: 'rewrite', enabled: true, order: 3 },
  { key: 'shelf', title: '书架', icon: 'shelf', enabled: true, order: 4 },
  { key: 'repair', title: '内容修复', icon: 'repair', enabled: true, order: 5 },
  { key: 'conversion', title: '格式转换', icon: 'conversion', enabled: true, order: 6 },
  { key: 'crawler', title: '书籍爬虫', icon: 'crawler', enabled: true, order: 7 },
  { key: 'statistics', title: '阅读统计', icon: 'statistics', enabled: true, order: 8 },
  { key: 'settings', title: '设置', icon: 'settings', enabled: true, order: 9 },
  { key: 'recommendations', title: '推荐阅读', icon: 'shelf', enabled: true, order: 10 },
  { key: 'libraries', title: '图书馆', icon: 'libraries', enabled: true, order: 11 },
]
export const LIBRARY_PAGE_SIZE_OPTIONS = [10, 30, 50, 100, 200] as const
export type LibraryPageSize = (typeof LIBRARY_PAGE_SIZE_OPTIONS)[number]
export const SHELF_PAGE_SIZE_OPTIONS = [12, 24, 48, 96] as const
export const TAG_MANAGE_PAGE_SIZE_OPTIONS = [10, 20, 50, 100] as const
export const AUTHOR_PAGE_SIZE_OPTIONS = [10, 20, 50] as const
export type AuthorPageSize = (typeof AUTHOR_PAGE_SIZE_OPTIONS)[number]
export type ReaderAppearance =
  | 'classic'
  | 'readingRoom'
  | 'trialReader'
  | 'blueGray'
  | 'warmPaper'
  | 'spreadsheet'
  | 'spreadsheetWarm'
export type ReaderEpubEngine = 'epubjs' | 'readium'
export type ReaderContentWidth = 'narrow' | 'medium' | 'wide' | 'wider' | 'full'
export type ReaderScreenMode = 'single' | 'double'
export interface QuickReaderWindow {
  overlayTransparency?: number
  width: number
  height: number
  left: number
  top: number
}

export interface DesktopReaderSettings {
  icon?: string
  opacity: number
  backgroundOpacity: number
  textOpacity: number
  alwaysOnTop: boolean
}

export const DEFAULT_DESKTOP_READER_SETTINGS: DesktopReaderSettings = {
  icon: 'book',
  opacity: 100,
  backgroundOpacity: 0,
  textOpacity: 85,
  alwaysOnTop: true,
}

export interface ReaderSettings {
  desktop?: DesktopReaderSettings
  quickChapterTitleStyle: ChapterTitleStyle
  quickChapterTitleFontSize: number | null
  appearance: ReaderAppearance
  epubEngine: ReaderEpubEngine
  fontFamily: string
  fontSize: number
  lineHeight: number
  paragraphSpacing: number
  backgroundColor: string
  backgroundImageId: string
  textIndent: boolean
  showProgress: boolean
  paginationMode: boolean
  preferScrollMode: boolean
  quickReaderTocOpen: boolean | null
  contentWidth: ReaderContentWidth
  screenMode: ReaderScreenMode
  blueGray?: ReaderTypography
  warmPaper?: ReaderTypography
}

export interface ReaderTypography {
  textAlign?: 'left' | 'center' | 'justify'
  fontFamily: string
  fontSize: number
  lineHeight: number
  paragraphSpacing: number
  contentWidth: ReaderContentWidth
  backgroundColor: string
  backgroundImageId: string
}

export const DEFAULT_BLUE_GRAY_TYPOGRAPHY: ReaderTypography = {
  fontFamily: 'default',
  fontSize: 22,
  lineHeight: 1.9,
  paragraphSpacing: 32,
  contentWidth: 'wide',
  backgroundColor: 'auto',
  backgroundImageId: 'none',
}

export const DEFAULT_WARM_PAPER_TYPOGRAPHY: ReaderTypography = {
  fontFamily: 'default',
  fontSize: 24,
  lineHeight: 1.9,
  paragraphSpacing: 30,
  contentWidth: 'wide',
  backgroundColor: 'auto',
  backgroundImageId: 'none',
  textAlign: 'justify',
}

export const DEFAULT_READER_SETTINGS: ReaderSettings = {
  quickChapterTitleStyle: 'original',
  quickChapterTitleFontSize: null,
  appearance: 'classic',
  epubEngine: 'epubjs',
  fontFamily: 'default',
  fontSize: 16,
  lineHeight: 1.8,
  paragraphSpacing: 16,
  backgroundColor: 'auto',
  backgroundImageId: 'none',
  textIndent: true,
  showProgress: true,
  paginationMode: false,
  preferScrollMode: false,
  quickReaderTocOpen: null,
  contentWidth: 'medium',
  screenMode: 'single',
}

interface UserPreferences {
  theme: ThemeId | null
  libraryViewMode: LibraryViewMode | null
  libraryPageSize: number | null
  libraryCardPageSize: number | null
  libraryListPageSize: number | null
  authorPageSize: number | null
  tagManagePageSize: number | null
  hideBookNames: boolean | null
  navigationMenuOrder?: string[] | null
  bookDisplaySettingsTab?: string | null
  bookNameMaskMode: BookNameMaskMode | null
  bookNamePrefixLength: number | null
  bookNameMaskCharacter: string | null
  bookListViewMode?: 'grid' | 'small' | 'list' | null
  shelfViewMode?: ShelfViewMode | null
  shelfCardSize?: ShelfCardSize | null
  libraryPickerPageSize?: number | null
  shelfPageSize: number | null
  categoryPageSize: number | null
  scanThreadCount: number | null
  crawlerStatisticsWindow: string | null
  crawlerPollingIntervalSeconds: number | null
  crawlerFollowCurrentChapter: boolean | null
  crawlerChapterPageSize: number | null
  crawlerDiscoveryViewMode: CrawlerDiscoveryViewMode | null
  crawlerHideBookNames: boolean | null
  crawlerBookViewMode: CrawlerBookViewMode | null
  scraperTrialViewMode: ScraperTrialViewMode | null
  modernThemeColor: string | null
  warmThemeColor: string | null
  naturalThemeColor: string | null
  macos26ThemeColor: string | null
  themeBackgrounds: ThemeBackgroundSettings | null
  dockSize: number | null
  dockOpacity: number | null
  dockMagnification: number | null
  dockBlur: number | null
  dockIconStyle: DockIconStyle | null
  dockNavigationItems: DockNavigationItem[] | null
  uiFontId: number | null
  readerFontId: number | null
  readerSettings: ReaderSettings | null
  quickReaderWindow: QuickReaderWindow | null
}

const LIBRARY_VIEW_MODE_KEY = 'ai-book-view-mode'
const LIBRARY_PAGE_SIZE_KEY = 'aibook-library-page-size'
const LIBRARY_CARD_PAGE_SIZE_KEY = 'aibook-library-card-page-size'
const LIBRARY_LIST_PAGE_SIZE_KEY = 'aibook-library-list-page-size'
const AUTHOR_PAGE_SIZE_KEY = 'aibook-author-page-size'
const CRAWLER_FOLLOW_CURRENT_CHAPTER_KEY = 'aibook.crawler.followCurrentChapter'
const CRAWLER_POLLING_INTERVAL_KEY = 'aibook.crawler.pollingIntervalSeconds'
const CRAWLER_CHAPTER_PAGE_SIZE_KEY = 'aibook.crawler.chapterPageSize'
const CRAWLER_DISCOVERY_VIEW_MODE_KEY = 'aibook.crawler.discoveryViewMode'
const CRAWLER_BOOK_VIEW_MODE_KEY = 'aibook.crawler.bookViewMode'
const DOCK_SIZE_KEY = 'aibook-dock-size'
const DOCK_OPACITY_KEY = 'aibook-dock-opacity'
const DOCK_MAGNIFICATION_KEY = 'aibook-dock-magnification'
const DOCK_BLUR_KEY = 'aibook-dock-blur'
const DOCK_ICON_STYLE_KEY = 'aibook-dock-icon-style'
export const READER_SETTINGS_STORAGE_KEY = 'ai-book-reader-settings'
const QUICK_READER_WINDOW_STORAGE_KEY = 'aibook.quick-reader-window'
const READER_SETTINGS_SAVE_DELAY_MS = 500
const QUICK_READER_WINDOW_SAVE_DELAY_MS = 250
const DEFAULT_LIBRARY_PAGE_SIZE: LibraryPageSize = 10
const DEFAULT_AUTHOR_PAGE_SIZE: AuthorPageSize = 10
const DEFAULT_SCAN_THREAD_COUNT = 2
const DEFAULT_CRAWLER_POLLING_INTERVAL_SECONDS: CrawlerPollingIntervalSeconds = 3
const CRAWLER_CHAPTER_PAGE_SIZE_OPTIONS = [20, 50, 100] as const
type CrawlerChapterPageSize = (typeof CRAWLER_CHAPTER_PAGE_SIZE_OPTIONS)[number]
const DEFAULT_CRAWLER_CHAPTER_PAGE_SIZE: CrawlerChapterPageSize = 20
export const DEFAULT_DOCK_SIZE = 58
export const DEFAULT_DOCK_OPACITY = 72
export const DEFAULT_DOCK_MAGNIFICATION = 128
export const DEFAULT_DOCK_BLUR = 24
export const DEFAULT_DOCK_ICON_STYLE: DockIconStyle = 'minimal'

const readLocalLibraryViewMode = (): LibraryViewMode => {
  const saved = localStorage.getItem(LIBRARY_VIEW_MODE_KEY)
  return saved === 'list' || saved === 'card' || saved === 'compact-card' ? saved : 'card'
}

const isLibraryPageSize = (value: unknown): value is LibraryPageSize =>
  typeof value === 'number'
  && LIBRARY_PAGE_SIZE_OPTIONS.some(size => size === value)

const isAuthorPageSize = (value: unknown): value is AuthorPageSize =>
  typeof value === 'number'
  && AUTHOR_PAGE_SIZE_OPTIONS.includes(value as AuthorPageSize)

const readLocalLibraryPageSize = (key: string): LibraryPageSize => {
  const saved = Number(localStorage.getItem(key) || localStorage.getItem(LIBRARY_PAGE_SIZE_KEY))
  return isLibraryPageSize(saved) ? saved : DEFAULT_LIBRARY_PAGE_SIZE
}

const readLocalNumber = (key: string, fallback: number, min: number, max: number) => {
  const saved = Number(localStorage.getItem(key))
  return Number.isFinite(saved) && saved >= min && saved <= max ? saved : fallback
}

const isDockIconStyle = (value: unknown): value is DockIconStyle =>
  value === 'minimal' || value === 'skeuomorphic' || value === 'macos26' || value === 'custom'

const isDockNavigationItems = (value: unknown): value is DockNavigationItem[] => {
  if (!Array.isArray(value) || value.length !== DEFAULT_DOCK_NAVIGATION_ITEMS.length) return false
  const keys = new Set<string>()
  const orders = new Set<number>()
  return value.every((item: any) => {
    if (!item || typeof item !== 'object'
        || !DEFAULT_DOCK_NAVIGATION_ITEMS.some(defaultItem => defaultItem.key === item.key)
        || keys.has(item.key)
        || typeof item.title !== 'string' || !item.title.trim() || item.title.length > 30
        || !['home', 'library', 'curation', 'libraries', 'rewrite', 'shelf', 'repair', 'conversion', 'crawler', 'statistics', 'settings', 'trashEmpty', 'trashFull'].includes(item.icon)
        || typeof item.enabled !== 'boolean'
        || !Number.isInteger(item.order) || item.order < 0 || item.order >= value.length
        || orders.has(item.order)) return false
    keys.add(item.key)
    orders.add(item.order)
    return true
  }) && keys.size === DEFAULT_DOCK_NAVIGATION_ITEMS.length
}

// Preserve customized navigation while the server still returns the previous 11 entries.
const withCuration = (items: DockNavigationItem[] | null) => {
  if (!Array.isArray(items) || items.length !== DEFAULT_DOCK_NAVIGATION_ITEMS.length - 1
      || items.some(item => !item || item.key === 'curation')) return items
  const ordered = [...items].sort((a, b) => a.order - b.order)
  const library = ordered.findIndex(item => item.key === 'library')
  const curation = DEFAULT_DOCK_NAVIGATION_ITEMS.find(item => item.key === 'curation')
  if (library < 0 || !curation) return items
  ordered.splice(library + 1, 0, curation)
  return ordered.map((item, order) => ({ ...item, order }))
}

const readLocalDockIconStyle = (): DockIconStyle => {
  const saved = localStorage.getItem(DOCK_ICON_STYLE_KEY)
  return isDockIconStyle(saved) ? saved : DEFAULT_DOCK_ICON_STYLE
}

const isNumberInRange = (value: unknown, min: number, max: number): value is number =>
  typeof value === 'number' && Number.isFinite(value) && value >= min && value <= max

const isTheme = (value: unknown): value is ThemeId =>
  typeof value === 'string' && THEMES.some(theme => theme.id === value)

const isLibraryViewMode = (value: unknown): value is LibraryViewMode =>
  value === 'card' || value === 'compact-card' || value === 'list'

const isScanThreadCount = (value: unknown): value is number =>
  Number.isInteger(value) && Number(value) >= 1 && Number(value) <= 16

const isCrawlerChapterPageSize = (value: unknown): value is CrawlerChapterPageSize =>
  typeof value === 'number' && CRAWLER_CHAPTER_PAGE_SIZE_OPTIONS.includes(value as CrawlerChapterPageSize)

const isCrawlerPollingIntervalSeconds = (
  value: unknown,
): value is CrawlerPollingIntervalSeconds =>
  typeof value === 'number'
  && Number.isInteger(value)
  && value >= 1
  && value <= 3600

const isCrawlerDiscoveryViewMode = (value: unknown): value is CrawlerDiscoveryViewMode =>
  value === 'table' || value === 'card'

const isCrawlerBookViewMode = (value: unknown): value is CrawlerBookViewMode =>
  value === 'table' || value === 'card'

const isThemeColor = (value: unknown): value is string =>
  typeof value === 'string' && /^#[0-9a-f]{6}$/i.test(value)

const isBackgroundConfig = (value: unknown): value is ThemeBackgroundConfig => {
  if (!value || typeof value !== 'object') return false
  const config = value as Partial<ThemeBackgroundConfig>
  return (config.mode === 'solid' || config.mode === 'gradient')
    && isThemeColor(config.pageColor)
    && isThemeColor(config.secondaryColor)
    && isThemeColor(config.navColor)
    && isNumberInRange(config.navOpacity, 20, 100)
    && isThemeColor(config.surfaceColor)
    && isNumberInRange(config.surfaceOpacity, 35, 100)
}

const isBackgroundSettings = (value: unknown): value is ThemeBackgroundSettings => {
  if (!value || typeof value !== 'object') return false
  const settings = value as Partial<ThemeBackgroundSettings>
  return isBackgroundConfig(settings.modern)
    && isBackgroundConfig(settings.warm)
    && isBackgroundConfig(settings.natural)
    && isBackgroundConfig(settings.macos26)
}

const READER_APPEARANCES: ReaderAppearance[] = [
  'classic', 'readingRoom', 'trialReader', 'blueGray', 'warmPaper',
  'spreadsheet', 'spreadsheetWarm',
]
const READER_EPUB_ENGINES: ReaderEpubEngine[] = ['epubjs', 'readium']
const READER_CONTENT_WIDTHS: ReaderContentWidth[] = ['narrow', 'medium', 'wide', 'wider', 'full']
const READER_SCREEN_MODES: ReaderScreenMode[] = ['single', 'double']
const READER_BACKGROUND_COLORS = [
  'auto', '#ffffff', '#f5f5dc', '#e8f5e9', '#fff8e1', '#2d2d2d', '#1a1a2e',
]
const READER_BUILT_IN_FONTS = [
  'default', 'SimSun, serif', 'SimHei, sans-serif', 'KaiTi, serif', 'FangSong, serif',
]

const isOneOf = <T extends string>(value: unknown, values: readonly T[]): value is T =>
  typeof value === 'string' && values.includes(value as T)

const normalizedNumber = (value: unknown, fallback: number, min: number, max: number) => {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed >= min && parsed <= max ? parsed : fallback
}

const isQuickReaderWindow = (value: unknown): value is QuickReaderWindow => {
  if (!value || typeof value !== 'object') return false
  const window = value as Partial<QuickReaderWindow>
  return Number.isInteger(window.width) && window.width! >= 120 && window.width! <= 10000
    && Number.isInteger(window.height) && window.height! >= 160 && window.height! <= 10000
    && Number.isInteger(window.left) && window.left! >= 0 && window.left! <= 10000
    && Number.isInteger(window.top) && window.top! >= 0 && window.top! <= 10000
    && (window.overlayTransparency === undefined
      || (Number.isInteger(window.overlayTransparency)
        && window.overlayTransparency >= 0 && window.overlayTransparency <= 100))
}

const readLocalQuickReaderWindow = (): QuickReaderWindow | null => {
  try {
    const saved = localStorage.getItem(QUICK_READER_WINDOW_STORAGE_KEY)
    const parsed = saved ? JSON.parse(saved) : null
    return isQuickReaderWindow(parsed) ? parsed : null
  } catch {
    return null
  }
}

export const normalizeReaderSettings = (value: unknown): ReaderSettings => {
  const source = value && typeof value === 'object' ? value as Partial<ReaderSettings> : {}
  const fontFamily = typeof source.fontFamily === 'string'
    && (READER_BUILT_IN_FONTS.includes(source.fontFamily) || /^managed:[1-9]\d*$/.test(source.fontFamily))
    ? source.fontFamily
    : DEFAULT_READER_SETTINGS.fontFamily
  const backgroundImageId = typeof source.backgroundImageId === 'string'
    && /^(none|warm-paper|rice-paper|sage-linen|mist-blue|custom-[1-9]\d*)$/.test(source.backgroundImageId)
    ? source.backgroundImageId
    : DEFAULT_READER_SETTINGS.backgroundImageId

  const blueGray = source.blueGray && typeof source.blueGray === 'object'
    ? source.blueGray : DEFAULT_BLUE_GRAY_TYPOGRAPHY
  const blueGrayDefaults = DEFAULT_BLUE_GRAY_TYPOGRAPHY
  const warmPaper = source.warmPaper && typeof source.warmPaper === 'object'
    ? source.warmPaper : DEFAULT_WARM_PAPER_TYPOGRAPHY
  const paperDefaults = DEFAULT_WARM_PAPER_TYPOGRAPHY

  return {
    desktop: {
      icon: typeof source.desktop?.icon === 'string'
        && (['book', 'note', 'grid', 'calendar'].includes(source.desktop.icon)
          || (source.desktop.icon.length <= 43714 && /^data:image\/png;base64,[A-Za-z0-9+/]+={0,2}$/.test(source.desktop.icon)))
        ? source.desktop.icon : 'book',
      opacity: normalizedNumber(source.desktop?.opacity, 100, 15, 100),
      backgroundOpacity: normalizedNumber(source.desktop?.backgroundOpacity, 0, 0, 100),
      textOpacity: normalizedNumber(source.desktop?.textOpacity, 85, 15, 100),
      alwaysOnTop: typeof source.desktop?.alwaysOnTop === 'boolean' ? source.desktop.alwaysOnTop : true,
    },
    quickChapterTitleStyle: isOneOf(source.quickChapterTitleStyle, CHAPTER_TITLE_STYLES)
      ? source.quickChapterTitleStyle : 'original',
    quickChapterTitleFontSize: typeof source.quickChapterTitleFontSize === 'number'
      && Number.isInteger(source.quickChapterTitleFontSize)
      && source.quickChapterTitleFontSize >= 12 && source.quickChapterTitleFontSize <= 40
      ? source.quickChapterTitleFontSize : null,
    appearance: isOneOf(source.appearance, READER_APPEARANCES)
      ? source.appearance : DEFAULT_READER_SETTINGS.appearance,
    epubEngine: isOneOf(source.epubEngine, READER_EPUB_ENGINES)
      ? source.epubEngine : DEFAULT_READER_SETTINGS.epubEngine,
    fontFamily,
    fontSize: normalizedNumber(source.fontSize, DEFAULT_READER_SETTINGS.fontSize, 12, 28),
    lineHeight: normalizedNumber(source.lineHeight, DEFAULT_READER_SETTINGS.lineHeight, 1.2, 2.5),
    paragraphSpacing: normalizedNumber(
      source.paragraphSpacing, DEFAULT_READER_SETTINGS.paragraphSpacing, 0, 40,
    ),
    backgroundColor: isOneOf(source.backgroundColor, READER_BACKGROUND_COLORS)
      ? source.backgroundColor : DEFAULT_READER_SETTINGS.backgroundColor,
    backgroundImageId,
    textIndent: typeof source.textIndent === 'boolean'
      ? source.textIndent : DEFAULT_READER_SETTINGS.textIndent,
    showProgress: typeof source.showProgress === 'boolean'
      ? source.showProgress : DEFAULT_READER_SETTINGS.showProgress,
    preferScrollMode: typeof source.preferScrollMode === 'boolean'
      ? source.preferScrollMode : source.paginationMode === false,
    quickReaderTocOpen: typeof source.quickReaderTocOpen === 'boolean' ? source.quickReaderTocOpen : null,
    paginationMode: typeof source.paginationMode === 'boolean'
      ? source.paginationMode : DEFAULT_READER_SETTINGS.paginationMode,
    contentWidth: isOneOf(source.contentWidth, READER_CONTENT_WIDTHS)
      ? source.contentWidth : DEFAULT_READER_SETTINGS.contentWidth,
    screenMode: isOneOf(source.screenMode, READER_SCREEN_MODES)
      ? source.screenMode : DEFAULT_READER_SETTINGS.screenMode,
    blueGray: {
      fontFamily: typeof blueGray.fontFamily === 'string'
        && (READER_BUILT_IN_FONTS.includes(blueGray.fontFamily)
          || /^managed:[1-9]\d*$/.test(blueGray.fontFamily))
        ? blueGray.fontFamily : blueGrayDefaults.fontFamily,
      fontSize: normalizedNumber(blueGray.fontSize, blueGrayDefaults.fontSize, 12, 28),
      lineHeight: normalizedNumber(blueGray.lineHeight, blueGrayDefaults.lineHeight, 1.2, 2.5),
      paragraphSpacing: normalizedNumber(
        blueGray.paragraphSpacing, blueGrayDefaults.paragraphSpacing, 0, 40,
      ),
      contentWidth: isOneOf(blueGray.contentWidth, READER_CONTENT_WIDTHS)
        ? blueGray.contentWidth : blueGrayDefaults.contentWidth,
      backgroundColor: isOneOf(blueGray.backgroundColor, READER_BACKGROUND_COLORS)
        ? blueGray.backgroundColor : blueGrayDefaults.backgroundColor,
      backgroundImageId: typeof blueGray.backgroundImageId === 'string'
        && /^(none|warm-paper|rice-paper|sage-linen|mist-blue|custom-[1-9]\d*)$/.test(blueGray.backgroundImageId)
        ? blueGray.backgroundImageId : blueGrayDefaults.backgroundImageId,
    },
    warmPaper: {
      textAlign: isOneOf(warmPaper.textAlign, ['left', 'center', 'justify'] as const)
        ? warmPaper.textAlign : paperDefaults.textAlign,
      fontFamily: typeof warmPaper.fontFamily === 'string'
        && (READER_BUILT_IN_FONTS.includes(warmPaper.fontFamily)
          || /^managed:[1-9]\d*$/.test(warmPaper.fontFamily))
        ? warmPaper.fontFamily : paperDefaults.fontFamily,
      fontSize: normalizedNumber(warmPaper.fontSize, paperDefaults.fontSize, 12, 28),
      lineHeight: normalizedNumber(warmPaper.lineHeight, paperDefaults.lineHeight, 1.2, 2.5),
      paragraphSpacing: normalizedNumber(
        warmPaper.paragraphSpacing, paperDefaults.paragraphSpacing, 0, 40,
      ),
      contentWidth: isOneOf(warmPaper.contentWidth, READER_CONTENT_WIDTHS)
        ? warmPaper.contentWidth : paperDefaults.contentWidth,
      backgroundColor: isOneOf(warmPaper.backgroundColor, READER_BACKGROUND_COLORS)
        ? warmPaper.backgroundColor : paperDefaults.backgroundColor,
      backgroundImageId: typeof warmPaper.backgroundImageId === 'string'
        && /^(none|warm-paper|rice-paper|sage-linen|mist-blue|custom-[1-9]\d*)$/.test(warmPaper.backgroundImageId)
        ? warmPaper.backgroundImageId : paperDefaults.backgroundImageId,
    },
  }
}

const readLocalReaderSettings = (): ReaderSettings => {
  try {
    const saved = localStorage.getItem(READER_SETTINGS_STORAGE_KEY)
    return normalizeReaderSettings(saved ? JSON.parse(saved) : null)
  } catch {
    return { ...DEFAULT_READER_SETTINGS }
  }
}

const readLegacyShelfDisplay = (): { viewMode?: ShelfViewMode; cardSize?: ShelfCardSize } => {
  try {
    const source = JSON.parse(localStorage.getItem('shelf-settings') || '{}')
    return {
      viewMode: ['grid', 'list'].includes(source?.viewMode) ? source.viewMode : undefined,
      cardSize: ['small', 'medium', 'large'].includes(source?.cardSize) ? source.cardSize : undefined,
    }
  } catch {
    return {}
  }
}

export const usePreferencesStore = defineStore('preferences', () => {
  const hideBookNames = ref(false)
  const navigationMenuOrder = ref(defaultNavigationMenuOrder())
  const bookDisplaySettingsTab = ref('name')
  const bookNameMaskMode = ref<BookNameMaskMode>('HEAD_TAIL')
  const bookNamePrefixLength = ref(2)
  const bookNameMaskCharacter = ref('*')
  const bookListViewMode = ref<'grid' | 'small' | 'list'>('grid')
  let bookListViewRevision = 0
  const shelfViewMode = ref<ShelfViewMode>('grid')
  const shelfCardSize = ref<ShelfCardSize>('medium')
  let shelfViewRevision = 0
  let shelfSizeRevision = 0
  const libraryPickerPageSize = ref(24)
  let libraryPickerPageRevision = 0
  const shelfPageSize = ref(24)
  let shelfPageSizeRevision = 0
  const categoryPageSize = ref(20)
  const themeStore = useThemeStore()
  const libraryViewMode = ref<LibraryViewMode>(readLocalLibraryViewMode())
  const libraryCardPageSize = ref<LibraryPageSize>(
    readLocalLibraryPageSize(LIBRARY_CARD_PAGE_SIZE_KEY)
  )
  const libraryListPageSize = ref<LibraryPageSize>(
    readLocalLibraryPageSize(LIBRARY_LIST_PAGE_SIZE_KEY)
  )
  const tagManagePageSize = ref(20)
  let tagManagePageSizeRevision = 0
  const storedAuthorPageSize = Number(localStorage.getItem(AUTHOR_PAGE_SIZE_KEY))
  const authorPageSize = ref<AuthorPageSize>(
    isAuthorPageSize(storedAuthorPageSize) ? storedAuthorPageSize : DEFAULT_AUTHOR_PAGE_SIZE
  )
  const crawlerHideBookNames = ref(false)
  const crawlerStatisticsWindow = ref('day:30')
  const scanThreadCount = ref(DEFAULT_SCAN_THREAD_COUNT)
  const storedCrawlerPollingIntervalSeconds = Number(
    localStorage.getItem(CRAWLER_POLLING_INTERVAL_KEY),
  )
  const crawlerPollingIntervalSeconds = ref<CrawlerPollingIntervalSeconds>(
    isCrawlerPollingIntervalSeconds(storedCrawlerPollingIntervalSeconds)
      ? storedCrawlerPollingIntervalSeconds
      : DEFAULT_CRAWLER_POLLING_INTERVAL_SECONDS,
  )
  const crawlerFollowCurrentChapter = ref(localStorage.getItem(CRAWLER_FOLLOW_CURRENT_CHAPTER_KEY) === 'true')
  const storedCrawlerChapterPageSize = Number(localStorage.getItem(CRAWLER_CHAPTER_PAGE_SIZE_KEY))
  const crawlerChapterPageSize = ref<CrawlerChapterPageSize>(
    isCrawlerChapterPageSize(storedCrawlerChapterPageSize)
      ? storedCrawlerChapterPageSize
      : DEFAULT_CRAWLER_CHAPTER_PAGE_SIZE
  )
  const crawlerDiscoveryViewMode = ref<CrawlerDiscoveryViewMode>(
    localStorage.getItem(CRAWLER_DISCOVERY_VIEW_MODE_KEY) === 'card' ? 'card' : 'table'
  )
  const crawlerBookViewMode = ref<CrawlerBookViewMode>(
    localStorage.getItem(CRAWLER_BOOK_VIEW_MODE_KEY) === 'card' ? 'card' : 'table'
  )
  const scraperTrialViewMode = ref<ScraperTrialViewMode>('table')
  const dockSize = ref(readLocalNumber(DOCK_SIZE_KEY, DEFAULT_DOCK_SIZE, 44, 76))
  const dockOpacity = ref(readLocalNumber(DOCK_OPACITY_KEY, DEFAULT_DOCK_OPACITY, 40, 96))
  const dockMagnification = ref(readLocalNumber(DOCK_MAGNIFICATION_KEY, DEFAULT_DOCK_MAGNIFICATION, 100, 150))
  const dockBlur = ref(readLocalNumber(DOCK_BLUR_KEY, DEFAULT_DOCK_BLUR, 8, 40))
  const dockIconStyle = ref<DockIconStyle>(readLocalDockIconStyle())
  const dockNavigationItems = ref<DockNavigationItem[]>(DEFAULT_DOCK_NAVIGATION_ITEMS.map(item => ({ ...item })))
  const uiFontId = ref<number | null>(null)
  const readerFontId = ref<number | null>(null)
  const readerSettings = ref<ReaderSettings>(
    localStorage.getItem('token')
      ? { ...DEFAULT_READER_SETTINGS }
      : readLocalReaderSettings(),
  )
  const quickReaderWindow = ref<QuickReaderWindow | null>(
    localStorage.getItem('token') ? null : readLocalQuickReaderWindow(),
  )
  const hydrated = ref(false)
  let hydrationSequence = 0
  let saveQueue: Promise<unknown> = Promise.resolve()
  let readerSettingsSaveTimer: ReturnType<typeof setTimeout> | null = null
  let quickReaderWindowSaveTimer: ReturnType<typeof setTimeout> | null = null

  const persistRemote = (
    preferences: Partial<UserPreferences>,
    expectedToken = localStorage.getItem('token'),
  ) => {
    if (!expectedToken) return Promise.resolve()

    saveQueue = saveQueue
      .catch(() => undefined)
      .then(() => {
        if (localStorage.getItem('token') !== expectedToken) return
        return api.put('/api/user/preferences', preferences)
      })
      .catch(error => {
        console.error('Failed to persist user preferences:', error)
      })
    return saveQueue
  }

  const setTheme = (theme: ThemeId, syncRemote = true) => {
    themeStore.setTheme(theme)
    if (syncRemote) persistRemote({ theme })
  }

  const setLibraryViewMode = (mode: LibraryViewMode, syncRemote = true) => {
    libraryViewMode.value = mode
    localStorage.setItem(LIBRARY_VIEW_MODE_KEY, mode)
    if (syncRemote) persistRemote({ libraryViewMode: mode })
  }

  const setLibraryCardPageSize = (value: LibraryPageSize, syncRemote = true) => {
    if (!isLibraryPageSize(value)) return
    libraryCardPageSize.value = value
    localStorage.setItem(LIBRARY_CARD_PAGE_SIZE_KEY, String(value))
    if (syncRemote) persistRemote({ libraryCardPageSize: value })
  }

  const setLibraryListPageSize = (value: LibraryPageSize, syncRemote = true) => {
    if (!isLibraryPageSize(value)) return
    libraryListPageSize.value = value
    localStorage.setItem(LIBRARY_LIST_PAGE_SIZE_KEY, String(value))
    if (syncRemote) persistRemote({ libraryListPageSize: value })
  }

  const setTagManagePageSize = (value: number, syncRemote = true) => {
    if (!(TAG_MANAGE_PAGE_SIZE_OPTIONS as readonly number[]).includes(value)) return
    tagManagePageSize.value = value
    if (syncRemote) {
      tagManagePageSizeRevision++
      return persistRemote({ tagManagePageSize: value })
    }
  }

  const setAuthorPageSize = (value: number, syncRemote = true) => {
    if (!isAuthorPageSize(value)) return
    authorPageSize.value = value
    localStorage.setItem(AUTHOR_PAGE_SIZE_KEY, String(value))
    if (syncRemote) persistRemote({ authorPageSize: value })
  }

  const setScanThreadCount = (value: number, syncRemote = true) => {
    if (!isScanThreadCount(value)) return
    scanThreadCount.value = value
    if (syncRemote) persistRemote({ scanThreadCount: value })
  }

  const setCrawlerFollowCurrentChapter = (value: boolean, syncRemote = true) => {
    crawlerFollowCurrentChapter.value = value
    localStorage.setItem(CRAWLER_FOLLOW_CURRENT_CHAPTER_KEY, String(value))
    if (syncRemote) persistRemote({ crawlerFollowCurrentChapter: value })
  }

  const setCrawlerStatisticsWindow = (value: string, syncRemote = true) => {
    if (!parseStatisticsWindow(value)) return
    crawlerStatisticsWindow.value = value
    if (syncRemote) persistRemote({ crawlerStatisticsWindow: value })
  }

  const setCrawlerPollingIntervalSeconds = (value: number, syncRemote = true) => {
    if (!isCrawlerPollingIntervalSeconds(value)) return
    crawlerPollingIntervalSeconds.value = value
    localStorage.setItem(CRAWLER_POLLING_INTERVAL_KEY, String(value))
    if (syncRemote) persistRemote({ crawlerPollingIntervalSeconds: value })
  }

  const setCrawlerChapterPageSize = (value: number, syncRemote = true) => {
    if (!isCrawlerChapterPageSize(value)) return
    crawlerChapterPageSize.value = value
    localStorage.setItem(CRAWLER_CHAPTER_PAGE_SIZE_KEY, String(value))
    if (syncRemote) persistRemote({ crawlerChapterPageSize: value })
  }

  const setCrawlerDiscoveryViewMode = (
    value: CrawlerDiscoveryViewMode,
    syncRemote = true,
  ) => {
    if (!isCrawlerDiscoveryViewMode(value)) return
    crawlerDiscoveryViewMode.value = value
    localStorage.setItem(CRAWLER_DISCOVERY_VIEW_MODE_KEY, value)
    if (syncRemote) persistRemote({ crawlerDiscoveryViewMode: value })
  }

  const setCrawlerHideBookNames = (value: boolean, syncRemote = true) => {
    crawlerHideBookNames.value = value
    if (syncRemote) persistRemote({ crawlerHideBookNames: value })
  }

  const setCrawlerBookViewMode = (
    value: CrawlerBookViewMode,
    syncRemote = true,
  ) => {
    if (!isCrawlerBookViewMode(value)) return
    crawlerBookViewMode.value = value
    localStorage.setItem(CRAWLER_BOOK_VIEW_MODE_KEY, value)
    if (syncRemote) persistRemote({ crawlerBookViewMode: value })
  }

  const setScraperTrialViewMode = (value: ScraperTrialViewMode, syncRemote = true) => {
    if (value !== 'table' && value !== 'card') return
    scraperTrialViewMode.value = value
    if (syncRemote) persistRemote({ scraperTrialViewMode: value })
  }

  const themeColorPreferenceKey: Record<ThemeId, keyof UserPreferences> = {
    modern: 'modernThemeColor',
    warm: 'warmThemeColor',
    natural: 'naturalThemeColor',
    macos26: 'macos26ThemeColor',
  }

  const setThemeAccentColor = (theme: ThemeId, color: string, syncRemote = true) => {
    if (!isThemeColor(color) || !themeStore.setAccentColor(theme, color)) return
    if (syncRemote) persistRemote({ [themeColorPreferenceKey[theme]]: color.toUpperCase() })
  }

  const resetThemeAccentColor = (theme: ThemeId) => {
    themeStore.resetAccentColor(theme)
    persistRemote({ [themeColorPreferenceKey[theme]]: themeStore.accentColors[theme] })
  }

  const resetAllThemeAccentColors = () => {
    themeStore.resetAllAccentColors()
    persistRemote({
      modernThemeColor: themeStore.accentColors.modern,
      warmThemeColor: themeStore.accentColors.warm,
      naturalThemeColor: themeStore.accentColors.natural,
      macos26ThemeColor: themeStore.accentColors.macos26,
    })
  }

  const setThemeBackground = (
    theme: ThemeId,
    config: ThemeBackgroundConfig,
    syncRemote = true,
  ) => {
    const normalized = normalizeThemeBackgroundConfig(
      config,
      DEFAULT_THEME_BACKGROUND_SETTINGS[theme],
    )
    themeStore.setBackgroundSettings(theme, normalized)
    if (syncRemote) persistRemote({ themeBackgrounds: themeStore.backgroundSettings })
  }

  const resetThemeBackground = (theme: ThemeId) => {
    themeStore.resetBackgroundSettings(theme)
    persistRemote({ themeBackgrounds: themeStore.backgroundSettings })
  }

  const resetAllThemeBackgrounds = () => {
    themeStore.resetAllBackgroundSettings()
    persistRemote({ themeBackgrounds: themeStore.backgroundSettings })
  }

  const setDockSize = (value: number, syncRemote = true) => {
    if (!isNumberInRange(value, 44, 76)) return
    dockSize.value = value
    localStorage.setItem(DOCK_SIZE_KEY, String(value))
    if (syncRemote) persistRemote({ dockSize: value })
  }

  const setDockOpacity = (value: number, syncRemote = true) => {
    if (!isNumberInRange(value, 40, 96)) return
    dockOpacity.value = value
    localStorage.setItem(DOCK_OPACITY_KEY, String(value))
    if (syncRemote) persistRemote({ dockOpacity: value })
  }

  const setDockMagnification = (value: number, syncRemote = true) => {
    if (!isNumberInRange(value, 100, 150)) return
    dockMagnification.value = value
    localStorage.setItem(DOCK_MAGNIFICATION_KEY, String(value))
    if (syncRemote) persistRemote({ dockMagnification: value })
  }

  const setDockBlur = (value: number, syncRemote = true) => {
    if (!isNumberInRange(value, 8, 40)) return
    dockBlur.value = value
    localStorage.setItem(DOCK_BLUR_KEY, String(value))
    if (syncRemote) persistRemote({ dockBlur: value })
  }

  const setDockIconStyle = (value: DockIconStyle, syncRemote = true) => {
    if (!isDockIconStyle(value)) return
    dockIconStyle.value = value
    localStorage.setItem(DOCK_ICON_STYLE_KEY, value)
    if (syncRemote) persistRemote({ dockIconStyle: value })
  }

  const setDockNavigationItems = (value: DockNavigationItem[], syncRemote = true) => {
    if (!isDockNavigationItems(value)) return
    dockNavigationItems.value = [...value].sort((a, b) => a.order - b.order)
      .map(item => ({ ...item }))
    if (syncRemote) persistRemote({ dockNavigationItems: dockNavigationItems.value })
  }

  const saveDockNavigationItems = async (value: DockNavigationItem[]) => {
    if (!isDockNavigationItems(value)) throw new Error('Dock 导航配置无效')
    await api.put('/api/user/preferences', { dockNavigationItems: value })
    setDockNavigationItems(value, false)
  }

  const resetDockNavigationItems = () => {
    setDockNavigationItems(DEFAULT_DOCK_NAVIGATION_ITEMS.map(item => ({ ...item })))
  }

  const resetDockAppearance = () => {
    setDockSize(DEFAULT_DOCK_SIZE, false)
    setDockOpacity(DEFAULT_DOCK_OPACITY, false)
    setDockMagnification(DEFAULT_DOCK_MAGNIFICATION, false)
    setDockBlur(DEFAULT_DOCK_BLUR, false)
    setDockIconStyle(DEFAULT_DOCK_ICON_STYLE, false)
    persistRemote({
      dockSize: DEFAULT_DOCK_SIZE,
      dockOpacity: DEFAULT_DOCK_OPACITY,
      dockMagnification: DEFAULT_DOCK_MAGNIFICATION,
      dockBlur: DEFAULT_DOCK_BLUR,
      dockIconStyle: DEFAULT_DOCK_ICON_STYLE,
    })
  }

  const setUiFontId = (value: number | null, syncRemote = true) => {
    uiFontId.value = value
    void useFontStore().applySystemFont(value)
    if (syncRemote) persistRemote({ uiFontId: value })
  }

  const setReaderFontId = (value: number | null, syncRemote = true) => {
    readerFontId.value = value
    if (syncRemote) persistRemote({ readerFontId: value })
  }

  const setReaderSettings = (
    value: ReaderSettings,
    syncRemote = true,
    debounceRemote = true,
  ) => {
    const normalized = normalizeReaderSettings(value)
    // ReaderView holds a local draft; later saves must preserve desktop controls.
    if (syncRemote) normalized.desktop = readerSettings.value.desktop ?? normalized.desktop
    readerSettings.value = normalized
    const accountToken = localStorage.getItem('token')
    if (!accountToken) {
      try {
        localStorage.setItem(READER_SETTINGS_STORAGE_KEY, JSON.stringify(normalized))
      } catch {
        // localStorage 不可用时仍保留当前会话内的阅读设置。
      }
      return
    }
    if (!syncRemote) return
    if (readerSettingsSaveTimer) clearTimeout(readerSettingsSaveTimer)
    const persist = () => {
      readerSettingsSaveTimer = null
      persistRemote({ readerSettings: normalized }, accountToken)
    }
    if (debounceRemote) readerSettingsSaveTimer = setTimeout(persist, READER_SETTINGS_SAVE_DELAY_MS)
    else persist()
  }

  const saveNavigationMenuOrder = async (value: string[]) => {
    const normalized = normalizeNavigationMenuOrder(value)
    const accountToken = localStorage.getItem('token')
    await api.put('/api/user/preferences', { navigationMenuOrder: normalized })
    if (accountToken === localStorage.getItem('token')) navigationMenuOrder.value = normalized
  }

  const setBookDisplaySettingsTab = (value: string, syncRemote = true) => {
    if (!['name', 'cover', 'badges', 'placeholder'].includes(value)) return
    bookDisplaySettingsTab.value = value
    if (syncRemote) persistRemote({ bookDisplaySettingsTab: value })
  }

  const setHideBookNames = (value: boolean, syncRemote = true) => {
    hideBookNames.value = value
    if (syncRemote) persistRemote({ hideBookNames: value })
  }

  const setBookNameMaskMode = (value: BookNameMaskMode, syncRemote = true) => {
    if (value !== 'HEAD_TAIL' && value !== 'PREFIX') return
    bookNameMaskMode.value = value
    if (syncRemote) persistRemote({ bookNameMaskMode: value })
  }

  const setBookNamePrefixLength = (value: number, syncRemote = true) => {
    if (normalizeBookNamePrefixLength(value) !== value) return
    bookNamePrefixLength.value = value
    if (syncRemote) persistRemote({ bookNamePrefixLength: value })
  }

  const setBookNameMaskCharacter = (value: string, syncRemote = true) => {
    if (!isBookNameMaskCharacter(value)) return
    bookNameMaskCharacter.value = value
    if (syncRemote) persistRemote({ bookNameMaskCharacter: value })
  }

  const setBookListViewMode = (value: string, syncRemote = true) => {
    if (value !== 'grid' && value !== 'small' && value !== 'list') return
    bookListViewMode.value = value
    if (syncRemote) {
      bookListViewRevision++
      return persistRemote({ bookListViewMode: value })
    }
  }

  const setShelfViewMode = (value: ShelfViewMode, syncRemote = true) => {
    if (!['grid', 'list'].includes(value)) return
    shelfViewMode.value = value
    if (syncRemote) {
      shelfViewRevision++
      return persistRemote({ shelfViewMode: value })
    }
  }
  const setShelfCardSize = (value: ShelfCardSize, syncRemote = true) => {
    if (!['small', 'medium', 'large'].includes(value)) return
    shelfCardSize.value = value
    if (syncRemote) {
      shelfSizeRevision++
      return persistRemote({ shelfCardSize: value })
    }
  }

  const setLibraryPickerPageSize = (value: number, syncRemote = true) => {
    if (!(SHELF_PAGE_SIZE_OPTIONS as readonly number[]).includes(value)) return
    if (syncRemote) libraryPickerPageRevision++
    libraryPickerPageSize.value = value
    if (syncRemote) return persistRemote({ libraryPickerPageSize: value })
  }

  const setShelfPageSize = (value: number, syncRemote = true) => {
    if (!(SHELF_PAGE_SIZE_OPTIONS as readonly number[]).includes(value)) return
    if (syncRemote) shelfPageSizeRevision++
    shelfPageSize.value = value
    if (syncRemote) persistRemote({ shelfPageSize: value })
  }

  const setCategoryPageSize = (value:number, syncRemote = true) => {
    if (![10, 20, 50, 100].includes(value)) return
    categoryPageSize.value = value
    if (syncRemote) persistRemote({ categoryPageSize:value })
  }

  const flushReaderSettings = () => {
    if (readerSettingsSaveTimer) {
      clearTimeout(readerSettingsSaveTimer)
      readerSettingsSaveTimer = null
    }

    const accountToken = localStorage.getItem('token')
    const normalized = normalizeReaderSettings(readerSettings.value)
    if (!accountToken) {
      try {
        localStorage.setItem(READER_SETTINGS_STORAGE_KEY, JSON.stringify(normalized))
      } catch {
        // localStorage 不可用时仍保留当前会话内的阅读设置。
      }
      return Promise.resolve()
    }

    return persistRemote({ readerSettings: normalized }, accountToken)
  }

  const setQuickReaderWindow = (
    value: QuickReaderWindow,
    syncRemote = true,
    debounceRemote = true,
  ) => {
    if (!isQuickReaderWindow(value)) return
    const normalized = { ...value }
    quickReaderWindow.value = normalized
    const accountToken = localStorage.getItem('token')
    if (!accountToken) {
      try {
        localStorage.setItem(QUICK_READER_WINDOW_STORAGE_KEY, JSON.stringify(normalized))
      } catch {
        // localStorage 不可用时仍保留当前会话内的窗口尺寸与位置。
      }
      return
    }
    if (!syncRemote) return
    if (quickReaderWindowSaveTimer) clearTimeout(quickReaderWindowSaveTimer)
    const persist = () => {
      quickReaderWindowSaveTimer = null
      persistRemote({ quickReaderWindow: normalized }, accountToken)
    }
    if (debounceRemote) {
      quickReaderWindowSaveTimer = setTimeout(persist, QUICK_READER_WINDOW_SAVE_DELAY_MS)
    } else {
      persist()
    }
  }

  const flushQuickReaderWindow = () => {
    if (quickReaderWindowSaveTimer) {
      clearTimeout(quickReaderWindowSaveTimer)
      quickReaderWindowSaveTimer = null
    }

    const value = quickReaderWindow.value
    if (!value) return Promise.resolve()
    const accountToken = localStorage.getItem('token')
    if (!accountToken) {
      try {
        localStorage.setItem(QUICK_READER_WINDOW_STORAGE_KEY, JSON.stringify(value))
      } catch {
        // localStorage 不可用时仍保留当前会话内的窗口尺寸与位置。
      }
      return Promise.resolve()
    }
    return persistRemote({ quickReaderWindow: value }, accountToken)
  }

  const hydrate = async (force = false) => {
    if (hydrated.value && !force) return
    const accountToken = localStorage.getItem('token')
    if (!accountToken) return
    const sequence = ++hydrationSequence
    const tagPageRevision = tagManagePageSizeRevision
    const listViewRevision = bookListViewRevision
    const viewRevision = shelfViewRevision
    const sizeRevision = shelfSizeRevision
    const pickerPageRevision = libraryPickerPageRevision
    const pageSizeRevision = shelfPageSizeRevision

    try {
      const { data } = await api.get<UserPreferences>('/api/user/preferences')
      if (sequence !== hydrationSequence || localStorage.getItem('token') !== accountToken) return
      if (listViewRevision === bookListViewRevision) {
        setBookListViewMode(data.bookListViewMode ?? 'grid', false)
      }
      const missingPreferences: Partial<UserPreferences> = {}
      const legacyShelf = readLegacyShelfDisplay()
      if (viewRevision === shelfViewRevision) {
        if (data.shelfViewMode === 'grid' || data.shelfViewMode === 'list') {
          setShelfViewMode(data.shelfViewMode, false)
        } else {
          setShelfViewMode(legacyShelf.viewMode || 'grid', false)
          if (legacyShelf.viewMode) missingPreferences.shelfViewMode = legacyShelf.viewMode
        }
      }
      if (sizeRevision === shelfSizeRevision) {
        if (data.shelfCardSize === 'small' || data.shelfCardSize === 'medium' || data.shelfCardSize === 'large') {
          setShelfCardSize(data.shelfCardSize, false)
        } else {
          setShelfCardSize(legacyShelf.cardSize || 'medium', false)
          if (legacyShelf.cardSize) missingPreferences.shelfCardSize = legacyShelf.cardSize
        }
      }

      if (isTheme(data.theme)) {
        setTheme(data.theme, false)
      } else {
        missingPreferences.theme = themeStore.currentTheme
      }

      if (isLibraryViewMode(data.libraryViewMode)) {
        setLibraryViewMode(data.libraryViewMode, false)
      } else {
        missingPreferences.libraryViewMode = libraryViewMode.value
      }

      const legacyPageSize = isLibraryPageSize(data.libraryPageSize)
        ? data.libraryPageSize
        : null
      if (isLibraryPageSize(data.libraryCardPageSize)) {
        setLibraryCardPageSize(data.libraryCardPageSize, false)
      } else if (legacyPageSize) {
        setLibraryCardPageSize(legacyPageSize, false)
        missingPreferences.libraryCardPageSize = legacyPageSize
      } else {
        missingPreferences.libraryCardPageSize = libraryCardPageSize.value
      }

      if (isLibraryPageSize(data.libraryListPageSize)) {
        setLibraryListPageSize(data.libraryListPageSize, false)
      } else if (legacyPageSize) {
        setLibraryListPageSize(legacyPageSize, false)
        missingPreferences.libraryListPageSize = legacyPageSize
      } else {
        missingPreferences.libraryListPageSize = libraryListPageSize.value
      }

      if (tagPageRevision === tagManagePageSizeRevision) {
        setTagManagePageSize((TAG_MANAGE_PAGE_SIZE_OPTIONS as readonly number[]).includes(data.tagManagePageSize ?? 0)
          ? data.tagManagePageSize! : 20, false)
      }
      if (isAuthorPageSize(data.authorPageSize)) {
        setAuthorPageSize(data.authorPageSize, false)
      } else {
        missingPreferences.authorPageSize = authorPageSize.value
      }

      if (isScanThreadCount(data.scanThreadCount)) {
        setScanThreadCount(data.scanThreadCount, false)
      } else {
        missingPreferences.scanThreadCount = scanThreadCount.value
      }

      if (typeof data.crawlerFollowCurrentChapter === 'boolean') {
        setCrawlerFollowCurrentChapter(data.crawlerFollowCurrentChapter, false)
      } else {
        missingPreferences.crawlerFollowCurrentChapter = crawlerFollowCurrentChapter.value
      }

      setCrawlerStatisticsWindow(
        parseStatisticsWindow(data.crawlerStatisticsWindow) ? data.crawlerStatisticsWindow! : 'day:30',
        false,
      )
      if (!parseStatisticsWindow(data.crawlerStatisticsWindow)) {
        missingPreferences.crawlerStatisticsWindow = 'day:30'
      }

      if (isCrawlerPollingIntervalSeconds(data.crawlerPollingIntervalSeconds)) {
        setCrawlerPollingIntervalSeconds(data.crawlerPollingIntervalSeconds, false)
      } else {
        missingPreferences.crawlerPollingIntervalSeconds = crawlerPollingIntervalSeconds.value
      }

      if (isCrawlerChapterPageSize(data.crawlerChapterPageSize)) {
        setCrawlerChapterPageSize(data.crawlerChapterPageSize, false)
      } else {
        missingPreferences.crawlerChapterPageSize = crawlerChapterPageSize.value
      }

      if (isCrawlerDiscoveryViewMode(data.crawlerDiscoveryViewMode)) {
        setCrawlerDiscoveryViewMode(data.crawlerDiscoveryViewMode, false)
      } else {
        missingPreferences.crawlerDiscoveryViewMode = crawlerDiscoveryViewMode.value
      }

      setCrawlerHideBookNames(data.crawlerHideBookNames === true, false)
      if (isCrawlerBookViewMode(data.crawlerBookViewMode)) {
        setCrawlerBookViewMode(data.crawlerBookViewMode, false)
      } else {
        missingPreferences.crawlerBookViewMode = crawlerBookViewMode.value
      }

      setScraperTrialViewMode(data.scraperTrialViewMode === 'card' ? 'card' : 'table', false)

      const remoteThemeColors: Array<[ThemeId, string | null]> = [
        ['modern', data.modernThemeColor],
        ['warm', data.warmThemeColor],
        ['natural', data.naturalThemeColor],
        ['macos26', data.macos26ThemeColor],
      ]
      remoteThemeColors.forEach(([theme, color]) => {
        if (isThemeColor(color)) setThemeAccentColor(theme, color, false)
        else missingPreferences[themeColorPreferenceKey[theme]] = themeStore.accentColors[theme]
      })

      if (isBackgroundSettings(data.themeBackgrounds)) {
        THEMES.forEach(({ id }) => setThemeBackground(id, data.themeBackgrounds![id], false))
      } else {
        missingPreferences.themeBackgrounds = themeStore.backgroundSettings
      }

      if (isNumberInRange(data.dockSize, 44, 76)) setDockSize(data.dockSize, false)
      else missingPreferences.dockSize = dockSize.value

      if (isNumberInRange(data.dockOpacity, 40, 96)) setDockOpacity(data.dockOpacity, false)
      else missingPreferences.dockOpacity = dockOpacity.value

      if (isNumberInRange(data.dockMagnification, 100, 150)) setDockMagnification(data.dockMagnification, false)
      else missingPreferences.dockMagnification = dockMagnification.value

      if (isNumberInRange(data.dockBlur, 8, 40)) setDockBlur(data.dockBlur, false)
      else missingPreferences.dockBlur = dockBlur.value

      if (isDockIconStyle(data.dockIconStyle)) setDockIconStyle(data.dockIconStyle, false)
      else missingPreferences.dockIconStyle = dockIconStyle.value

      const navigation = withCuration(data.dockNavigationItems)
      if (isDockNavigationItems(navigation)) {
        setDockNavigationItems(navigation, false)
      } else {
        setDockNavigationItems(DEFAULT_DOCK_NAVIGATION_ITEMS, false)
        missingPreferences.dockNavigationItems = dockNavigationItems.value
      }

      setUiFontId(Number.isInteger(data.uiFontId) ? data.uiFontId : null, false)
      setReaderFontId(
        Number.isInteger(data.readerFontId) ? data.readerFontId : null,
        false
      )

      if (isQuickReaderWindow(data.quickReaderWindow)) {
        setQuickReaderWindow(data.quickReaderWindow, false)
      } else {
        const localWindow = readLocalQuickReaderWindow()
        if (localWindow) {
          setQuickReaderWindow(localWindow, false)
          missingPreferences.quickReaderWindow = localWindow
        } else {
          quickReaderWindow.value = null
        }
      }
      navigationMenuOrder.value = normalizeNavigationMenuOrder(data.navigationMenuOrder)
      setHideBookNames(data.hideBookNames === true, false)
      setBookDisplaySettingsTab(data.bookDisplaySettingsTab || 'name', false)
      setBookNameMaskMode(data.bookNameMaskMode === 'PREFIX' ? 'PREFIX' : 'HEAD_TAIL', false)
      setBookNamePrefixLength(normalizeBookNamePrefixLength(data.bookNamePrefixLength), false)
      setBookNameMaskCharacter(normalizeBookNameMaskCharacter(data.bookNameMaskCharacter), false)
      if (pickerPageRevision === libraryPickerPageRevision) {
        setLibraryPickerPageSize((SHELF_PAGE_SIZE_OPTIONS as readonly number[]).includes(data.libraryPickerPageSize ?? 0)
          ? data.libraryPickerPageSize! : 24, false)
      }
      if (pageSizeRevision === shelfPageSizeRevision) {
        setShelfPageSize((SHELF_PAGE_SIZE_OPTIONS as readonly number[]).includes(data.shelfPageSize ?? 0)
          ? data.shelfPageSize! : 24, false)
      }
      setCategoryPageSize([10, 20, 50, 100].includes(data.categoryPageSize ?? 0)
        ? data.categoryPageSize! : 20, false)

      if (data.readerSettings) {
        setReaderSettings(data.readerSettings, false)
      } else {
        const accountDefaults = { ...DEFAULT_READER_SETTINGS }
        setReaderSettings(accountDefaults, false)
        missingPreferences.readerSettings = accountDefaults
      }

      hydrated.value = true

      if (Object.keys(missingPreferences).length > 0) {
        void persistRemote(missingPreferences, accountToken).then(response => {
          if (response && localStorage.getItem('token') === accountToken) {
            localStorage.removeItem('shelf-settings')
          }
        })
      } else if (localStorage.getItem('token') === accountToken) {
        localStorage.removeItem('shelf-settings')
      }
    } catch (error) {
      console.error('Failed to load user preferences:', error)
    }
  }

  const resetHydration = () => {
    hydrationSequence++
    tagManagePageSizeRevision++
    tagManagePageSize.value = 20
    hideBookNames.value = false
    navigationMenuOrder.value = defaultNavigationMenuOrder()
    bookDisplaySettingsTab.value = 'name'
    bookNameMaskMode.value = 'HEAD_TAIL'
    bookNamePrefixLength.value = 2
    bookNameMaskCharacter.value = '*'
    crawlerHideBookNames.value = false
    shelfViewRevision++
    shelfSizeRevision++
    shelfPageSizeRevision++
    bookListViewRevision++
    bookListViewMode.value = 'grid'
    libraryPickerPageRevision++
    libraryPickerPageSize.value = 24
    shelfViewMode.value = 'grid'
    shelfCardSize.value = 'medium'
    shelfPageSize.value = 24
    categoryPageSize.value = 20
    crawlerStatisticsWindow.value = 'day:30'
    hydrated.value = false
    dockNavigationItems.value = DEFAULT_DOCK_NAVIGATION_ITEMS.map(item => ({ ...item }))
    if (readerSettingsSaveTimer) {
      clearTimeout(readerSettingsSaveTimer)
      readerSettingsSaveTimer = null
    }
    if (quickReaderWindowSaveTimer) {
      clearTimeout(quickReaderWindowSaveTimer)
      quickReaderWindowSaveTimer = null
    }
    readerSettings.value = readLocalReaderSettings()
    quickReaderWindow.value = localStorage.getItem('token')
      ? null
      : readLocalQuickReaderWindow()
    uiFontId.value = null
    readerFontId.value = null
    void useFontStore().applySystemFont(null)
  }

  return {
    hideBookNames,
    navigationMenuOrder,
    saveNavigationMenuOrder,
    bookDisplaySettingsTab,
    setBookDisplaySettingsTab,
    bookNameMaskMode,
    bookNamePrefixLength,
    bookNameMaskCharacter,
    setHideBookNames,
    setBookNameMaskMode,
    setBookNamePrefixLength,
    setBookNameMaskCharacter,
    libraryViewMode,
    libraryCardPageSize,
    libraryListPageSize,
    authorPageSize,
    tagManagePageSize,
    bookListViewMode,
    setBookListViewMode,
    shelfViewMode,
    shelfCardSize,
    libraryPickerPageSize,
    setLibraryPickerPageSize,
    shelfPageSize,
    categoryPageSize,
    scanThreadCount,
    crawlerStatisticsWindow,
    setCrawlerStatisticsWindow,
    crawlerPollingIntervalSeconds,
    crawlerFollowCurrentChapter,
    crawlerChapterPageSize,
    crawlerDiscoveryViewMode,
    crawlerBookViewMode,
    crawlerHideBookNames,
    setCrawlerHideBookNames,
    scraperTrialViewMode,
    dockSize,
    dockOpacity,
    dockMagnification,
    dockBlur,
    dockIconStyle,
    dockNavigationItems,
    uiFontId,
    readerFontId,
    readerSettings,
    quickReaderWindow,
    hydrated,
    setTheme,
    setLibraryViewMode,
    setLibraryCardPageSize,
    setLibraryListPageSize,
    setAuthorPageSize,
    setTagManagePageSize,
    setShelfViewMode,
    setShelfCardSize,
    setShelfPageSize,
    setCategoryPageSize,
    setScanThreadCount,
    setCrawlerPollingIntervalSeconds,
    setCrawlerFollowCurrentChapter,
    setCrawlerChapterPageSize,
    setCrawlerDiscoveryViewMode,
    setCrawlerBookViewMode,
    setScraperTrialViewMode,
    setThemeAccentColor,
    resetThemeAccentColor,
    resetAllThemeAccentColors,
    setThemeBackground,
    resetThemeBackground,
    resetAllThemeBackgrounds,
    setDockSize,
    setDockOpacity,
    setDockMagnification,
    setDockBlur,
    setDockIconStyle,
    setDockNavigationItems,
    saveDockNavigationItems,
    resetDockNavigationItems,
    resetDockAppearance,
    setUiFontId,
    setReaderFontId,
    setReaderSettings,
    flushReaderSettings,
    setQuickReaderWindow,
    flushQuickReaderWindow,
    hydrate,
    resetHydration,
  }
})
