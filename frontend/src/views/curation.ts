import { getCoverThumbnailUrl } from '@/utils/cover'
import { shouldLoadBookCover } from '@/utils/imagePrivacy'

export const base = '/api/curation'

export interface Choice {
  id: number
  name: string
  owner: number
  username: string
  recent?: string
}

export interface Overview {
  total: number
  pending: number
  done: number
  today: number
  week: number
  owners: Choice[]
  members: Choice[]
  categories: Choice[]
  tags: Choice[]
  formats: string[]
  curators: string[]
  layout: string
}

export interface Row {
  id: number
  title: string
  author: string
  library: string
  format: string
  category: string
  tags: string
  coverUrl: string
  position?: number
  finished?: string
  curator?: string
  revision?: number
  resume?: boolean
}

export interface Filter {
  owner?: number
  keyword?: string
  category?: number
  tag?: number
  format?: string
  author?: string
  cover?: boolean
  description?: boolean
  status?: string
  curator?: string
}

export function cover(book: Pick<Row, 'id' | 'coverUrl'>) {
  return shouldLoadBookCover(book.id) ? getCoverThumbnailUrl(book.coverUrl) : ''
}

export function status(row: Row) {
  return row.position ? '待整理' : row.finished ? '已整理' : '未整理'
}

export function eligible(filter: Filter, useFilter: boolean, owner?: number) {
  return { ...(useFilter ? filter : {}), owner }
}

export function validAmount(value: number) {
  return Number.isInteger(value) && value > 0 && value <= 2147483647
}
