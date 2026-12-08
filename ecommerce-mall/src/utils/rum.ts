import type { App } from 'vue'
import type { Router } from 'vue-router'
import { onCLS, onFCP, onINP, onLCP, onTTFB } from 'web-vitals'

/**
 * 轻量前端 RUM 上报：Web Vitals / JS 错误 / 慢接口。
 * 只上报后端约定字段，不带用户标识、token、请求体、URL query。
 */
const ENDPOINT = '/api/monitor/rum'
const MAX_BODY_BYTES = 2048

export type RumPage =
  | 'mall-home'
  | 'mall-category'
  | 'mall-detail'
  | 'mall-search'
  | 'mall-cart'
  | 'mall-order'
  | 'mall-pay'
  | 'mall-user'
  | 'mall-other'
  | 'other'

let currentPage: RumPage = 'other'

function normalizePath(path: string): string {
  const pure = (path || '/').split('?')[0].split('#')[0]
  if (pure.length > 1 && pure.endsWith('/')) return pure.slice(0, -1)
  return pure || '/'
}

/** 按 location.pathname / 路由 path 前缀映射到后端白名单页面 */
export function resolveRumPage(path: string): RumPage {
  const p = normalizePath(path)
  if (p === '/') return 'mall-home'
  if (p === '/products-list' || p.startsWith('/category')) return 'mall-category'
  if (p === '/product' || p.startsWith('/product/')) return 'mall-detail'
  if (p === '/search' || p.startsWith('/search/')) return 'mall-search'
  if (p === '/cart' || p.startsWith('/cart/')) return 'mall-cart'
  if (p === '/checkout' || p.startsWith('/checkout/') || p.startsWith('/aftersales')) {
    return 'mall-order'
  }
  if (p === '/pay' || p.startsWith('/pay/')) return 'mall-pay'
  if (p === '/user' || p.startsWith('/user/')) return 'mall-user'
  if (
    p === '/login' ||
    p === '/ai-chat' ||
    p.startsWith('/article') ||
    p.startsWith('/coupons') ||
    p.startsWith('/coupon/')
  ) {
    return 'mall-other'
  }
  return 'other'
}

/** 路由切换后更新当前页面名，避免 SPA 页面名滞后 */
export function setRumPage(path: string) {
  currentPage = resolveRumPage(path)
}

function send(payload: Record<string, unknown>) {
  try {
    const body = JSON.stringify(payload)
    if (!body || body.length > MAX_BODY_BYTES) return

    if (typeof navigator !== 'undefined' && typeof navigator.sendBeacon === 'function') {
      const blob = new Blob([body], { type: 'application/json' })
      if (navigator.sendBeacon(ENDPOINT, blob)) return
    }

    if (typeof fetch === 'function') {
      fetch(ENDPOINT, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body,
        keepalive: true,
      }).catch(() => {})
    }
  } catch (e) {
    // 上报失败静默忽略，不影响业务
  }
}

const ERROR_WINDOW_MS = 60_000
const ERROR_MAX_PER_WINDOW = 2
const errorBuckets = new Map<string, { count: number; startedAt: number }>()

/** 同一页面同一 message 60 秒内最多 2 条（message 只用于本地去重，不上报） */
function shouldReportError(message: string): boolean {
  const key = `${currentPage}:${message.slice(0, 160)}`
  const now = Date.now()
  // 长时间不刷新页面时避免 Map 无限增长
  if (errorBuckets.size > 100) errorBuckets.clear()
  const bucket = errorBuckets.get(key)
  if (!bucket || now - bucket.startedAt >= ERROR_WINDOW_MS) {
    errorBuckets.set(key, { count: 1, startedAt: now })
    return true
  }
  if (bucket.count >= ERROR_MAX_PER_WINDOW) return false
  bucket.count += 1
  return true
}

function reportError(kind: 'error' | 'rejection', message: unknown) {
  if (!shouldReportError(String(message || 'unknown'))) return
  send({ type: 'error', kind, page: currentPage })
}

/** Web Vitals 采样 10%，CLS 无单位，其余为毫秒 */
function initVitals() {
  if (Math.random() >= 0.1) return

  const report = (metric: { name: string; value: number }) => {
    const value =
      metric.name === 'CLS'
        ? Math.round(metric.value * 1000) / 1000
        : Math.round(metric.value)
    send({ type: 'vital', name: metric.name, value, page: currentPage })
  }

  onCLS(report)
  onFCP(report)
  onINP(report)
  onLCP(report)
  onTTFB(report)
}

export interface RumRequestConfig {
  url?: string
  baseURL?: string
  metadata?: { start?: number }
}

/** 请求拦截器里调用，记录请求开始时间 */
export function markRumRequestStart(config: RumRequestConfig) {
  config.metadata = { start: Date.now() }
}

/** 取原始请求路径；本项目 axios baseURL 为 /api，需补回 /api 前缀 */
function resolveApiPath(config?: RumRequestConfig): string {
  const raw = config?.url
  if (!raw) return ''

  let path = raw
  if (/^https?:\/\//i.test(path)) {
    try {
      path = new URL(path).pathname
    } catch (e) {
      path = path.replace(/^https?:\/\/[^/]+/i, '')
    }
  }
  if (!path.startsWith('/api/') && /\/api\/?$/.test(config?.baseURL || '')) {
    path = `/api${path.startsWith('/') ? path : `/${path}`}`
  }
  return path.split('?')[0].split('#')[0]
}

/** 响应/异常里调用：只上报 status >= 500 或耗时 > 1000ms 的接口 */
export function reportRumApi(config: RumRequestConfig | undefined, status?: number) {
  const startedAt = config?.metadata?.start
  if (!startedAt) return

  const ms = Date.now() - startedAt
  const code = typeof status === 'number' ? status : 0
  if (code < 500 && ms <= 1000) return

  const api = resolveApiPath(config)
  // 避免监控接口自身产生上报循环
  if (!api || api.includes('/monitor/rum')) return

  send({ type: 'api', page: currentPage, api, status: code, ms: Math.round(ms) })
}

export interface InitRumOptions {
  app: App
  router?: Router
  vitals?: boolean
}

let initialized = false

/**
 * 初始化 RUM。放在 app 创建后、mount 前调用。
 * vitals 传 false 可只上报错误与慢接口（后台管理）。
 */
export function initRum(options: InitRumOptions) {
  if (initialized) return
  initialized = true

  if (typeof window !== 'undefined') {
    setRumPage(window.location.pathname)
  }

  if (options.router) {
    options.router.afterEach((to) => {
      setRumPage(to.path)
    })
  }

  if (typeof window !== 'undefined') {
    window.addEventListener('error', (event) => {
      reportError('error', event.message)
    })
    window.addEventListener('unhandledrejection', (event) => {
      const reason = event.reason
      reportError('rejection', reason && reason.message ? reason.message : reason)
    })
  }

  // 链式保留项目已有的 errorHandler，不覆盖
  const previousErrorHandler = options.app.config.errorHandler
  options.app.config.errorHandler = (err, instance, info) => {
    const message = err instanceof Error ? err.message : String(err)
    reportError('error', message)
    if (typeof previousErrorHandler === 'function') {
      previousErrorHandler(err, instance, info)
    }
  }

  if (options.vitals !== false) initVitals()
}
