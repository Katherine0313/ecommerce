<template>
  <Teleport to="body">
    <div v-if="guideVisible" class="page-guide-root">
      <!-- 镂空遮罩：4 块围住目标，中间高亮区保持透明 -->
      <div
          v-if="rect"
          class="guide-mask guide-mask-top"
          :style="{ height: rect.top + 'px' }"
          @click="onMaskClick"
      ></div>
      <div
          v-if="rect"
          class="guide-mask guide-mask-bottom"
          :style="{ top: rect.top + rect.height + 'px' }"
          @click="onMaskClick"
      ></div>
      <div
          v-if="rect"
          class="guide-mask guide-mask-left"
          :style="{ top: rect.top + 'px', width: rect.left + 'px', height: rect.height + 'px' }"
          @click="onMaskClick"
      ></div>
      <div
          v-if="rect"
          class="guide-mask guide-mask-right"
          :style="{ top: rect.top + 'px', left: rect.left + rect.width + 'px', height: rect.height + 'px' }"
          @click="onMaskClick"
      ></div>
      <!-- 高亮边框 -->
      <div
          v-if="rect"
          class="guide-highlight"
          :style="{
            top: rect.top + 'px',
            left: rect.left + 'px',
            width: rect.width + 'px',
            height: rect.height + 'px',
          }"
      ></div>

      <!-- 气泡卡片 -->
      <div
          v-if="rect && currentStep"
          ref="popoverRef"
          class="guide-popover"
          :style="popoverStyle"
      >
        <div class="guide-pop-head">
          <span class="guide-step-dot">{{ guideCurrent + 1 }}</span>
          <span class="guide-step-title">{{ currentStep.title }}</span>
          <span class="guide-step-count">{{ guideCurrent + 1 }} / {{ guideSteps.length }}</span>
        </div>
        <div class="guide-pop-desc">{{ currentStep.description }}</div>
        <div class="guide-pop-foot">
          <a-checkbox v-model:checked="notShowAgain">不再提示</a-checkbox>
          <div class="guide-pop-actions">
            <a-button size="small" @click="handleSkip">跳过</a-button>
            <a-button size="small" :disabled="guideCurrent === 0" @click="prevGuide">上一步</a-button>
            <a-button size="small" type="primary" @click="nextGuide">
              {{ isLast ? '完成' : '下一步' }}
            </a-button>
          </div>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  guideVisible,
  guideSteps,
  guideCurrent,
  nextGuide,
  prevGuide,
  closeGuide,
  dismissGuideForever,
} from '@/utils/pageGuide'

const rect = ref(null)
const popoverStyle = ref({})
const popoverRef = ref(null)
const notShowAgain = ref(false)
let rafId = 0
// 定位令牌：快速连点下一步时，旧步骤的异步定位不再覆盖新步骤
let locateToken = 0

const currentStep = computed(() => guideSteps.value[guideCurrent.value] || null)
const isLast = computed(() => guideCurrent.value >= guideSteps.value.length - 1)

// 解析目标元素
function resolveTarget(target) {
  if (!target) return null
  if (typeof target === 'function') {
    try { return target() } catch { return null }
  }
  try { return document.querySelector(target) } catch { return null }
}

const waitRaf = () => new Promise((resolve) => requestAnimationFrame(() => setTimeout(resolve, 16)))

// 滚动/缩放重算位置
function remeasure() {
  if (!guideVisible.value) return
  const step = currentStep.value
  if (!step) return
  const el = resolveTarget(step.target)
  if (el) applyRect(el)
}

function onScrollOrResize() {
  if (rafId) return
  rafId = requestAnimationFrame(() => {
    rafId = 0
    remeasure()
  })
}

// 应用目标矩形到高亮与气泡
function applyRect(el) {
  const r = el.getBoundingClientRect()
  // 目标在视口外时滚动到可见区域
  if (r.top < 0 || r.bottom > window.innerHeight || r.left < 0 || r.right > window.innerWidth) {
    el.scrollIntoView({ block: 'nearest', inline: 'nearest' })
  }
  const nr = el.getBoundingClientRect()
  rect.value = { top: nr.top, left: nr.left, width: nr.width, height: nr.height }
  nextTick(() => positionPopover(nr, currentStep.value?.placement || 'bottom'))
}

// 计算气泡位置（含边界 clamp 与自动翻转）
function positionPopover(r, placement) {
  const vw = window.innerWidth
  const vh = window.innerHeight
  const pop = popoverRef.value
  const pw = Math.min(320, vw - 16)
  const ph = pop ? pop.offsetHeight : 160
  const gap = 14
  let top = 0
  let left = 0

  const centerLeft = r.left + r.width / 2 - pw / 2

  switch (placement) {
    case 'top':
      top = r.top - gap - ph
      left = centerLeft
      if (top < 8) { top = r.bottom + gap; placement = 'bottom' } // 放不下翻到底部
      break
    case 'left':
      top = r.top + r.height / 2 - ph / 2
      left = r.left - gap - pw
      if (left < 8) { left = r.right + gap; placement = 'right' }
      break
    case 'right':
      top = r.top + r.height / 2 - ph / 2
      left = r.right + gap
      if (left + pw > vw - 8) { left = r.left - gap - pw; placement = 'left' }
      break
    case 'bottom':
    default:
      top = r.bottom + gap
      left = centerLeft
      if (top + ph > vh - 8) { top = r.top - gap - ph; placement = 'top' }
      break
  }

  // 边界 clamp，防止超出视口
  left = Math.max(8, Math.min(left, vw - pw - 8))
  top = Math.max(8, Math.min(top, vh - ph - 8))

  popoverStyle.value = { top: top + 'px', left: left + 'px', width: pw + 'px' }
}

// 定位当前步骤：执行 before → 等待目标渲染 → 应用位置；找不到则跳过
async function locate() {
  if (!guideVisible.value) return
  const step = currentStep.value
  if (!step) return
  const token = ++locateToken
  rect.value = null
  try {
    if (typeof step.before === 'function') {
      await step.before()
    }
    await nextTick()
    // 重试等待目标出现（before 切步骤后 DOM 需要渲染时间）
    let el = null
    for (let i = 0; i < 40; i++) {
      if (token !== locateToken) return // 已被更新的步骤取代
      el = resolveTarget(step.target)
      if (el && el.getBoundingClientRect().width > 0) break
      await waitRaf()
    }
    if (token !== locateToken) return
    if (!el) {
      // 该步目标不存在（条件渲染未触发），自动跳过，不卡住
      nextGuide()
      return
    }
    applyRect(el)
  } catch (e) {
    console.warn('page guide locate error', e)
  }
}

function onMaskClick() {
  // 点遮罩不关闭，防误触；只能用气泡按钮操作
}

function handleSkip() {
  if (notShowAgain.value) {
    dismissGuideForever()
  } else {
    closeGuide()
  }
}

// 关闭时清理「不再提示」勾选状态
watch(guideVisible, (v) => {
  if (!v) notShowAgain.value = false
})

watch([guideVisible, guideCurrent], locate)

function onKeydown(e) {
  if (e.key === 'Escape' && guideVisible.value) closeGuide()
}

onMounted(() => {
  window.addEventListener('resize', onScrollOrResize)
  window.addEventListener('scroll', onScrollOrResize, true)
  window.addEventListener('keydown', onKeydown)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onScrollOrResize)
  window.removeEventListener('scroll', onScrollOrResize, true)
  window.removeEventListener('keydown', onKeydown)
  if (rafId) cancelAnimationFrame(rafId)
})
</script>

<style scoped>
.page-guide-root {
  position: fixed;
  inset: 0;
  z-index: 2000;
  pointer-events: none;
}

/* 遮罩块：拦截点击，形成镂空 */
.guide-mask {
  position: fixed;
  background: rgba(0, 0, 0, 0.45);
  pointer-events: auto;
}
.guide-mask-top { left: 0; top: 0; right: 0; }
.guide-mask-bottom { left: 0; right: 0; bottom: 0; }
.guide-mask-left { left: 0; }
.guide-mask-right { right: 0; }

/* 高亮边框 */
.guide-highlight {
  position: fixed;
  border: 2px solid #1677ff;
  border-radius: 6px;
  box-shadow: 0 0 0 4px rgba(22, 119, 255, 0.25);
  pointer-events: none;
  z-index: 2001;
  transition: all 0.2s ease;
}

/* 气泡卡片 */
.guide-popover {
  position: fixed;
  z-index: 2002;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 6px 24px rgba(0, 0, 0, 0.2);
  padding: 14px 16px;
  pointer-events: auto;
  font-size: 13px;
}
.guide-pop-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.guide-step-dot {
  flex: none;
  width: 22px;
  height: 22px;
  line-height: 22px;
  text-align: center;
  border-radius: 50%;
  background: #1677ff;
  color: #fff;
  font-size: 12px;
  font-weight: 600;
}
.guide-step-title {
  flex: 1;
  font-weight: 600;
  color: #262626;
  min-width: 0;
}
.guide-step-count {
  flex: none;
  color: #8c8c8c;
  font-size: 12px;
}
.guide-pop-desc {
  color: #595959;
  line-height: 1.6;
  margin-bottom: 12px;
}
.guide-pop-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.guide-pop-actions {
  display: flex;
  gap: 8px;
}

@media (max-width: 767px) {
  .guide-popover {
    padding: 12px;
  }
  .guide-pop-foot {
    flex-direction: column;
    align-items: flex-start;
  }
  .guide-pop-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
