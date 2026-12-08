<template>
  <stepin-view
      :class="{ 'is-mobile': isMobile, 'mobile-drawer-open': drawerOpen }"
      system-name="杰米多多"
      logo-src="@/assets/vite.svg"
      :user="user"
      :menuList="menuList"
      :nav-mode="navMode"
      :collapsed="effectiveCollapsed"
      :themeList="themeList"
      v-model:show-setting="showSetting"
      @themeSelect="configTheme"
      @update:collapsed="onCollapsedChange"
  >
    <template #headerActions>
      <HeaderActions @showSetting="showSetting = true" />
    </template>
    <template #footer>
      <PageFooter />
    </template>
    <template #themeEditorTab>
      <a-tab-pane tab="其它" key="other">
        <Setting />
      </a-tab-pane>
    </template>
  </stepin-view>
  <!-- 手机抽屉遮罩：放在 stepin-view 外，避免被布局的 overflow 裁掉 -->
  <div
    v-if="isMobile && drawerOpen"
    class="mobile-drawer-mask"
    @click="closeDrawer"
  ></div>
  <login-modal :unless="['/login']" />
  <!-- 全局页面操作指引（漫游引导），内部 Teleport 到 body，全屏不被布局 overflow 裁掉 -->
  <PageGuide />
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, reactive, ref, watch} from 'vue';
import {useRoute, useRouter} from 'vue-router';
import defaultAvatar from '@/assets/avatar/zongjie.webp';
import {HeaderActions, PageFooter} from '@/components/layout';
import Setting from './components/setting';
import {LoginModal} from '@/pages/login';
import PageGuide from '@/components/page-guide/PageGuide.vue';
import { autoStartGuide, closeGuide, hasGuide } from '@/utils/pageGuide';
import {configTheme, themeList} from '@/theme';
import {getToken, removeToken} from '@/utils/token';
import {logout} from '@/api/auth.js';
import {getCurrentUser} from '@/utils/auth';
import {menuState} from '@/utils/menu';
import {resetDynamicRoutes} from '@/router/index';
import {connectOrderNotify, disconnectOrderNotify} from '@/utils/orderNotify';
import {shop} from '@/utils/shop';
import {useIsMobile} from '@/composables/useMediaQuery';
import {StepinView} from "stepin";

// sessionStorage key：个人中心改头像后直接写这里，顶栏头像响应式更新
const AVATAR_KEY = 'admin_profile_avatar';

/**
 * 读取个人中心保存的头像 URL（刷新页面后仍生效）
 */
function readSessionAvatar() {
  try {
    return sessionStorage.getItem(AVATAR_KEY) || '';
  } catch { /* 隐私模式下 sessionStorage 可能不可用 */ }
  return '';
}

// 头像覆盖值：个人中心改头像后写入
const avatarOverride = ref(readSessionAvatar());

const navMode = ref('side');
// const useTabs = ref(false);
const showSetting = ref(false);
const router = useRouter();
const route = useRoute();
// 手机断点（≤767px）
const isMobile = useIsMobile();
// 桌面侧栏折叠状态；stepin 只有 64px 图标态，没有隐藏态
const collapsed = ref(false);
// 手机抽屉状态：与 collapsed 分开管理，抽屉里要显示完整菜单
const drawerOpen = ref(false);
const effectiveCollapsed = computed(() =>
    isMobile.value ? false : collapsed.value
);

// 顶栏 trigger 点击：手机开关抽屉，桌面走原有折叠
const onCollapsedChange = (val) => {
  if (isMobile.value) {
    drawerOpen.value = !drawerOpen.value;
    return;
  }
  collapsed.value = val;
};
const closeDrawer = () => {
  drawerOpen.value = false;
};

// 路由切换、放大回桌面时自动收起抽屉
watch(() => route.fullPath, closeDrawer);
watch(isMobile, (mobile) => {
  if (!mobile) closeDrawer();
});

// ESC 关闭抽屉
const onKeydown = (e) => {
  if (e.key === 'Escape') closeDrawer();
};
onMounted(() => window.addEventListener('keydown', onKeydown));
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown));

// 个人中心保存事件：带新头像 URL → 顶栏立即更新
function onProfileUpdated(e) {
  const newAvatar = e?.detail?.adminAvatar || '';
  avatarOverride.value = newAvatar;
  try { sessionStorage.setItem(AVATAR_KEY, newAvatar) } catch {}
}
onMounted(() => window.addEventListener('admin-profile-updated', onProfileUpdated));
onBeforeUnmount(() => window.removeEventListener('admin-profile-updated', onProfileUpdated));

// 已登录（刷新页面）则自动建连来单提醒
onMounted(() => {
  if (getToken()) {
    connectOrderNotify()
  }
});

// 当前登录信息（token 存在 sessionStorage，路由切换后重新解析，驱动菜单刷新）
const currentUser = ref(getCurrentUser());
watch(() => route.fullPath, () => {
  currentUser.value = getCurrentUser();
}, { immediate: true });

// 登录成功事件：登录页写入 token 后广播，顶栏账号名/头像立即更新，不用刷新页面
function onLoginSuccess() {
  const prevId = currentUser.value?.id;
  currentUser.value = getCurrentUser();
  // 切换账号时关掉上个账号可能还开着的指引，避免串账号
  if (prevId !== currentUser.value?.id) closeGuide();
}
onMounted(() => window.addEventListener('admin-login-success', onLoginSuccess));
onBeforeUnmount(() => window.removeEventListener('admin-login-success', onLoginSuccess));

// 每个账号在每个页面首次进入自动弹一次操作指引。
// 页面自身的 onMounted 也会触发；这里兜底 keep-alive 缓存页面（再次进入只走 onActivated，不会重新 mounted）。
let guideTimer = 0;
watch(
    () => [route.name, currentUser.value?.id],
    () => {
      clearTimeout(guideTimer);
      if (!currentUser.value?.id || !hasGuide(route.name)) return;
      guideTimer = setTimeout(() => autoStartGuide(route.name), 1000);
    },
    {immediate: true}
);
onBeforeUnmount(() => clearTimeout(guideTimer));

// 账号文案（单店模式，没有店铺有效期）
// 从 currentUser 派生：登录后不刷新页面也能同步显示账号名
const accountTitle = computed(() => currentUser.value?.username || '未登录');

// 侧边栏：直接由后端菜单树生成（后端已按角色过滤，页面级权限无需再判断）
// 只有一级菜单渲染 icon：二级项带 icon 会把文字往右顶，看起来像错位/多了一层缩进
function toStepinMenu(nodes, depth = 0) {
  return (nodes || []).map((node) => {
    const children = toStepinMenu(node.children, depth + 1);
    const meta = depth === 0 ? {icon: node.icon} : {};
    if (node.type === 'M') {
      if (!children.length) return null;
      // 大部分一级分组在库里没有 path，必须生成唯一 key，
      // 否则多个分组共用空串会被 stepin 拼成同一个 '/'，导致展开/选中互相串
      const groupKey = node.path || `/menu-${node.id}`;
      return {
        path: groupKey,
        title: node.name,
        key: groupKey,
        meta,
        children,
      };
    }
    if (!node.path) return null;
    return {
      path: node.path,
      title: node.name,
      key: node.path,
      meta,
      children,
    };
  }).filter(Boolean);
}

const menuList = computed(() => toStepinMenu(menuState.list));

// 头像三级回退：个人中心保存的头像 → JWT 里的 adminAvatar → 默认静态头像
const userAvatar = computed(() =>
    avatarOverride.value || currentUser.value?.adminAvatar || defaultAvatar
);

// 顶栏显示店铺名；头像来自上面的 computed
const user = computed(() => ({
  name: shop.value?.name || accountTitle.value,
  avatar: userAvatar.value,
  menuList: [
    {
      title: accountTitle.value,
      key: 'account',
      icon: 'UserOutlined',
      onClick: () => {},
    },
    {type: 'divider'},
    {
      title: '个人中心',
      key: 'personal',
      icon: 'UserOutlined',
      onClick: () => router.push('/profile'),
    },
    {
      title: '设置',
      key: 'setting',
      icon: 'SettingOutlined',
      onClick: () => (showSetting.value = true),
    },
    {type: 'divider'},
    {
      title: '退出登录',
      key: 'logout',
      icon: 'LogoutOutlined',
      onClick: () => {
        logout()
            .catch(() => {
            })
            .finally(() => {
              removeToken()
              disconnectOrderNotify()
              // 清空登录态与上一个账号注册的动态路由/菜单
              currentUser.value = null
              avatarOverride.value = ''
              resetDynamicRoutes()
              router.push('/front/login')
            })
      },
    },
  ],
}));
</script>

<style lang="less">
.stepin-view {
  ::-webkit-scrollbar {
    width: 4px;
    border-radius: 4px;
    background-color: theme('colors.primary.500');
  }

  ::-webkit-scrollbar-thumb {
    border-radius: 4px;
    background-color: theme('colors.primary.400');

    &:hover {
      background-color: theme('colors.primary.500');
    }
  }

  ::-webkit-scrollbar-track {
    box-shadow: inset 0 0 1px rgba(0, 0, 0, 0);
    border-radius: 4px;
    background: theme('backgroundColor.layout');
  }
}

html {
  height: 100vh;
  overflow-y: hidden;
}

body {
  margin: 0;
  height: 100vh;
  overflow-y: hidden;
}

.stepin-img-checkbox {
@apply transition-transform;

  &:hover {
  @apply scale-105 ~ "-translate-y-[2px]";
  }

  img {
  @apply shadow-low rounded-md transition-transform;
  }
}
</style>
