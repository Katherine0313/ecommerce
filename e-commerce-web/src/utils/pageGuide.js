// ==================== 页面操作指引（漫游引导）状态单例 ====================
// 轻量响应式单例，与 utils/shop.js 同风格，不引入额外 store。
// 顶栏「？」入口 / 页面内「操作指引」按钮 / 首次进入自动弹 都通过这里驱动。
// localStorage 记忆：null=从未看过（首次会自动弹）；seen=已看过（不再自动弹，手动可启动）；dismissed=不再提示。
// 记忆按账号隔离：pageGuide:<adminId>:<路由 name>，同一浏览器切换账号后，各账号首次进入仍会各自弹一次。
import { ref } from 'vue'
import { guides } from '@/components/page-guide/guides'
import { getCurrentUser } from '@/utils/auth'

const STORAGE_PREFIX = 'pageGuide:'
const SEEN = 'seen'
const DISMISSED = 'dismissed'

// 当前账号标识：优先 JWT 里的 id，旧 token 没有 id 时退回 username
function guideScope() {
  const user = getCurrentUser()
  if (!user) return 'guest'
  return user.id != null ? String(user.id) : (user.username || 'guest')
}

function storageKey(key) {
  return `${STORAGE_PREFIX}${guideScope()}:${key}`
}

// 是否显示引导层
export const guideVisible = ref(false)
// 当前步骤索引
export const guideCurrent = ref(0)
// 当前页面的步骤列表
export const guideSteps = ref([])
// 当前页面标识（= 路由 name）
export const guidePageKey = ref('')

function readState(key) {
  try { return localStorage.getItem(storageKey(key)) } catch { return null }
}
function writeState(key, val) {
  try { localStorage.setItem(storageKey(key), val) } catch { /* 隐私模式可能不可用 */ }
}

// 该页面是否配置了指引
export function hasGuide(key) {
  const list = guides[key]
  return Array.isArray(list) && list.length > 0
}

// 是否被标记「不再提示」
export function isGuideDismissed(key) {
  return readState(key) === DISMISSED
}

// 是否已看过（看过或不再提示都算）
export function isGuideSeen(key) {
  const s = readState(key)
  return s === SEEN || s === DISMISSED
}

/**
 * 启动某页面的指引（手动入口调用，无视是否看过）
 * @returns {boolean} true=已启动；false=该页面无指引配置
 */
export function startGuide(key) {
  if (!hasGuide(key)) return false
  guidePageKey.value = key
  guideSteps.value = guides[key]
  guideCurrent.value = 0
  guideVisible.value = true
  // 手动看过也记为已看过，之后进入该页不再自动弹
  writeState(key, SEEN)
  return true
}

/**
 * 首次进入自动弹：仅当该账号从未看过且未「不再提示」时才启动
 */
export function autoStartGuide(key) {
  if (readState(key)) return false // 已有任何记录都不自动弹
  return startGuide(key)
}

export function nextGuide() {
  if (guideCurrent.value < guideSteps.value.length - 1) {
    guideCurrent.value++
  } else {
    closeGuide()
  }
}

export function prevGuide() {
  if (guideCurrent.value > 0) guideCurrent.value--
}

export function closeGuide() {
  guideVisible.value = false
  guideSteps.value = []
  guideCurrent.value = 0
}

// 勾选「不再提示」后关闭：记录 dismissed，该页永不自动弹（手动入口仍可启动）
export function dismissGuideForever() {
  if (guidePageKey.value) writeState(guidePageKey.value, DISMISSED)
  closeGuide()
}
