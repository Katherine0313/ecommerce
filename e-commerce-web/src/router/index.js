// ==================== 路由实例（常量路由 + 后端菜单动态路由） ====================
import { createRouter, createWebHistory, RouterView } from 'vue-router'
import { h } from 'vue'
import { getMyMenus } from '@/api/menu'
import { menuState, setMenus } from '@/utils/menu'
import { getToken } from '@/utils/token'

/**
 * 常量路由：不依赖权限、任何账号都可访问的页面。
 * 后台业务页面全部由登录后拉取的菜单树（admin_menu.component）动态注册。
 */
const constantRoutes = [
    {
        path: '/',
        // 已登录进工作台，未登录进登录页
        redirect: () => (getToken() ? '/workplace' : '/front/login'),
        meta: {
            renderMenu: false,
        },
    },
    {
        // 登录页独立成整屏路由（view: blank 时 stepin 不渲染后台布局）
        path: '/front/login',
        name: 'Login',
        meta: {
            icon: 'LoginOutlined',
            view: 'blank',
            target: '_blank',
            cacheable: false,
            renderMenu: false,
        },
        component: () => import('@/pages/login'),
    },
    {
        path: '/front',
        name: '前端',
        meta: {
            renderMenu: false,
        },
        component: () => import('@/components/layout/FrontView.vue'),
        children: [
            {
                path: 'home',
                name: 'Home',
                meta: {
                    view: 'blank',
                },
                component: () => import('@/pages/home'),
            },
        ],
    },
    {
        // 个人中心只从顶栏头像进入，不在侧边菜单展示
        path: '/profile',
        name: 'Profile',
        meta: {
            isLogin: true,
            title: '个人中心',
            renderMenu: false,
        },
        component: () => import('@/pages/profile/Profile.vue'),
    },
    {
        path: '/:pathMatch(.*)*',
        name: 'NotFound',
        meta: {
            renderMenu: false,
        },
        component: () => import('@/pages/Exp404.vue'),
    },
]

const router = createRouter({
    history: createWebHistory(import.meta.env.BASE_URL),
    routes: constantRoutes,
})

// src/pages 下所有页面，供 admin_menu.component 映射成懒加载组件
const pageModules = import.meta.glob('/src/pages/**/*.vue')
// 保留原静态路由的 name：操作指引、页签缓存都按 route.name 匹配
const routeNames = {
    '/workplace': 'Workplace',
    '/goods/list': 'List',
    '/goods/add-goods': 'addGoods',
    '/goods/specs': 'Specs',
    '/goods/categories': 'Categories',
    '/goods/tag': 'Tag',
    '/orders/order-list': 'OrderList',
    '/orders/review': 'Review',
    '/delivery/list': 'DeliveryList',
    '/delivery/express': 'ExpressList',
    '/after-sales/after-sale-list': 'AfterSaleList',
    '/stock/dashboard': 'StockDashboard',
    '/stock/stock-list': 'SkuStockList',
    '/stock/transactions': 'StockTransactions',
    '/stock/receipts': 'StockReceipts',
    '/stock/shipments': 'StockShipments',
    '/stock/adjustments': 'StockAdjustments',
    '/business/promotion': 'Promotion',
    '/business/banner': 'Banner',
    '/business/article': 'Article',
    '/business/coupon': 'Coupon',
    '/business/member': 'Member',
    '/finance/dashboard': 'FinanceDashboard',
    '/finance/receipt-list': 'FinanceReceiptList',
    '/finance/account-list': 'FinanceAccountList',
    '/system/users': 'SystemUsers',
    '/system/roles': 'SystemRoles',
    '/system/menus': 'SystemMenus',
    '/system/logs': 'SystemLogs',
    '/system/logs/login': 'SystemLoginLogs',
    '/system/database': 'SystemDatabase',
    '/system/api': 'SystemApiDocs',
    '/monitor/server': 'MonitorServer',
    '/monitor/cache': 'MonitorCache',
    '/monitor/database': 'MonitorDatabase',
    '/monitor/task': 'MonitorTask',
    '/monitor/online': 'MonitorOnline',
    '/ai/chat': 'AiChat',
    '/ai/copy': 'AiCopy',
    '/ai/human': 'AiHumanService',
    '/ai/kb': 'AiKbManage',
}
const dynamicRouteNames = new Set()
let dynamicReady = false

/** admin_menu.component（如 goods/list/List）→ 页面组件 */
function resolveComponent(component) {
    if (!component) return null
    const clean = String(component).replace(/^\/+/, '').replace(/\.vue$/, '')
    return pageModules[`/src/pages/${clean}.vue`]
        || pageModules[`/src/pages/${clean}/index.vue`]
        || null
}

/** 分组菜单没有 path 时用的唯一路径，和侧边栏 key 保持一致 */
function groupPath(node) {
    return node.path || `/menu-${node.id}`
}

/** 目录分组的占位组件：自己不渲染页面，只把子路由交给 router-view */
const MenuGroup = { name: 'MenuGroup', render: () => h(RouterView) }

/**
 * 按菜单树注册嵌套路由。
 * C 页面挂在所属 M 分组下，这样 route.matched 能带上父级 path，
 * stepin 侧边栏才会自动展开当前页面所在分组、并高亮正确的菜单项。
 */
function buildMenuRoutes(nodes) {
    const routes = []
    ;(nodes || []).forEach((node) => {
        if (node.type === 'C' && node.path) {
            const component = resolveComponent(node.component)
            if (component) {
                routes.push({
                    path: node.path,
                    name: routeNames[node.path] || `menu-${node.id}`,
                    meta: {
                        isLogin: true,
                        title: node.name,
                        icon: node.icon,
                        permission: node.perms,
                        renderMenu: true,
                    },
                    component,
                })
            }
            return
        }
        if (node.type === 'M') {
            const children = buildMenuRoutes(node.children)
            if (!children.length) return
            routes.push({
                path: groupPath(node),
                name: `menu-group-${node.id}`,
                meta: {
                    isLogin: true,
                    title: node.name,
                    icon: node.icon,
                },
                component: MenuGroup,
                redirect: children[0].path,
                children,
            })
        }
    })
    return routes
}

/**
 * 登录后拉取当前账号菜单并注册动态路由。
 * 每个页面生命周期只拉一次；刷新页面会重新拉取，保证角色权限变更立即生效。
 */
export async function ensureDynamicRoutes() {
    if (dynamicReady) return
    const res = await getMyMenus()
    const result = res.data || {}
    if (result.success === false) {
        throw new Error(result.message || '菜单加载失败')
    }
    const menus = Array.isArray(result.data) ? result.data : []
    setMenus(menus)
    buildMenuRoutes(menus).forEach((route) => {
        router.addRoute(route)
        dynamicRouteNames.add(route.name)
    })
    dynamicReady = true
}

/** 退出登录/切换账号时清掉上一个账号注册的动态路由 */
export function resetDynamicRoutes() {
    dynamicRouteNames.forEach((name) => {
        if (router.hasRoute(name)) router.removeRoute(name)
    })
    dynamicRouteNames.clear()
    dynamicReady = false
    menuState.list = []
    menuState.loaded = false
}

export default router
