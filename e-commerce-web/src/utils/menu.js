// ==================== 后台菜单状态（后端菜单树驱动侧边栏） ====================
import { reactive } from 'vue'

export const menuState = reactive({
    list: [],
    loaded: false,
})

export function setMenus(list) {
    menuState.list = Array.isArray(list) ? list : []
    menuState.loaded = true
}

/** 菜单树里第一个可访问的页面路径，用于权限不足时的兜底跳转 */
export function firstMenuPath(nodes = menuState.list) {
    for (const node of nodes) {
        if (node.type === 'C' && node.path) return node.path
        if (node.children && node.children.length) {
            const child = firstMenuPath(node.children)
            if (child) return child
        }
    }
    return null
}
