package ecommerce.system.service;

import ecommerce.system.dto.AdminMenuDTO;
import ecommerce.system.vo.AdminMenuVO;
import ecommerce.system.vo.MenuVO;

import java.util.List;

/**
 * 后台菜单管理（系统管理 → 菜单管理）。
 */
public interface AdminMenuService {

    // 全部菜单树（含停用/隐藏/按钮），供管理页维护
    List<AdminMenuVO> manageTree();

    // 当前登录管理员可见的菜单树（动态路由/侧边栏）
    List<MenuVO> myMenus();

    Long create(AdminMenuDTO dto);

    void update(Long id, AdminMenuDTO dto);

    void delete(Long id);
}
