// ==================== 登录态 + 动态路由 + 页面权限守卫 ====================
import router, { ensureDynamicRoutes } from './index.js'
import { getToken, removeToken } from '@/utils/token'
import { getCurrentUser, hasPermi } from '@/utils/auth'
import { menuState, firstMenuPath } from '@/utils/menu'
import { message } from 'ant-design-vue'

/** 解析 JWT 的 exp（秒）；解析失败交给后续 payload 校验 */
function isTokenExpired(token) {
    try {
        const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
        // base64url 可能缺 padding，补齐后再 atob
        const padded = base64.padEnd(Math.ceil(base64.length / 4) * 4, '=')
        const payload = JSON.parse(atob(padded))
        return payload.exp ? payload.exp * 1000 <= Date.now() : false
    } catch (e) {
        return true
    }
}

/** 清掉 token 并记录原因，交给登录页展示 */
function clearLogin(reason) {
    removeToken()
    sessionStorage.setItem('loginMessage', reason)
    // 守卫里直接弹一次：被踢回登录页是同路由跳转，Login.vue 的 onMounted 不会重跑
    try { message.warning(reason) } catch (e) { /* antd 未就绪时忽略 */ }
}

/**
 * 全局守卫：
 * 1. 未登录只能访问常量路由；
 * 2. 登录后先拉菜单注册动态路由，再按路由上的 permission 校验权限；
 * 3. 权限不足时跳到该账号第一个可访问页面，避免死循环。
 */
router.beforeEach(async (to, from, next) => {
    let token = getToken()
    // token 过期后先清掉，避免刷新页面时先闪一下后台再被 401 踢走
    if (token && isTokenExpired(token)) {
        clearLogin('登录已过期，请重新登录')
        token = null
    }
    // 兼容历史 token：缺少 permissions 字段或不是管理员令牌时直接清掉
    if (token) {
        const user = getCurrentUser()
        if (!user || user.type !== 'admin' || !Array.isArray(user.permissions)) {
            clearLogin('登录状态异常，请重新登录')
            token = null
        }
    }

    // 未登录：只有常量路由里的页面可访问
    if (!token) {
        if (to.meta?.isLogin) {
            next('/front/login')
        } else {
            next()
        }
        return
    }

    // 已登录访问登录页：菜单就绪后去第一个可访问页面
    if (to.name === 'Login') {
        try {
            await ensureDynamicRoutes()
        } catch (e) {
            clearLogin(e?.message || '菜单加载失败，请重新登录')
            next()
            return
        }
        const fallback = firstMenuPath() || '/workplace'
        next(fallback)
        return
    }

    // 已登录但动态路由还没注册：拉菜单 → 重新解析当前地址
    if (!menuState.loaded) {
        try {
            await ensureDynamicRoutes()
        } catch (e) {
            clearLogin(e?.message || '菜单加载失败，请重新登录')
            next('/front/login')
            return
        }
        // 刷新深链接时此时才注册出真实路由，重新走一次匹配
        if (to.path === '/workplace') {
            const fallback = firstMenuPath()
            if (fallback) {
                next(fallback)
                return
            }
        }
        // 刷新深链接时此时才注册出真实路由，必须按 path 重新解析；
        // 不能用 next({...to})：to 已在动态路由注册前被解析成 404，会带着 404 的 name 再跳一次
        next({ path: to.fullPath, replace: true })
        return
    }

    // 页面级权限校验（权限码来自 admin_menu.perms）
    if (to.meta?.permission && !hasPermi(to.meta.permission)) {
        const fallback = firstMenuPath()
        if (fallback && fallback !== to.path) {
            next(fallback)
        } else {
            clearLogin('当前账号没有可访问的页面，请联系管理员')
            next('/front/login')
        }
        return
    }

    next()
})
