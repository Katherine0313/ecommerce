import axios from './request.js'

// 当前登录管理员的菜单树（动态路由/侧边栏）
export function getMyMenus() {
  return axios.get('/api/admin/system/menus/my')
}
