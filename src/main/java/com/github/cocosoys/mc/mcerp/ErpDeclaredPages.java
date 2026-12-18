package com.github.cocosoys.mc.mcerp;

import com.github.cocosoys.mc.mcerp.entity.ErpMenu;
import com.github.cocosoys.mc.soyshttpovermc.orm.DATA;
import lombok.CustomLog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MCERP 可打开页面清单装配（SOYS 1.5.2 扩展声明页 {@code DeclaredPage} 的数据来源）。
 *
 * <p>MCERP 前端是 vue-router history SPA：除 {@code dist} 下的物理文件外，其余“可打开页面”
 * 都是前端路由承接的虚拟页，不会被 SOYS 的 {@code registerDirectory} 登记成 Entry，
 * 需要由宿主扩展在 {@link McErpHostExpansion#registerDeclaredPages()} 中自行申报。</p>
 *
 * <p>本类只负责把 MCERP 宿主自身的页面归整为 {@code route + description}
 * （route 为相对前端 base 的路径，由 {@code declarePage} 自动补 {@code /web/plugins/MCERP} 前缀）：</p>
 * <ul>
 *   <li>{@link #fixedPages()}：固定路由（vue-router {@code constantRoutes} 中真实可打开的页面，
 *       不含 /401、/404、/redirect 等错误页/中转路由）；</li>
 *   <li>{@link #menuPages()}：{@code erp_menu} 菜单表驱动的页面（内置 + 自定义 C 菜单），
 *       过滤口径与 {@code MenuRouteServiceImpl} 路由合成一致（隐藏 / 按钮 / 外链不出现在可打开页面中）。</li>
 * </ul>
 *
 * <p>ERP 模块页（各模块 {@code McerpExpansion} 子类的页面）由各模块插件在自己的
 * {@code registerDeclaredPages()} 中申报（owner 为模块所属插件），不在本类范围内。</p>
 *
 * <p>纯计算、无状态、不抛异常：菜单表读取失败时退化为空清单，不阻断 MCERP 注册。</p>
 */
@CustomLog
public final class ErpDeclaredPages {

    /** 菜单树最大遍历深度（防御异常数据造成的环）。 */
    private static final int MAX_DEPTH = 16;

    private ErpDeclaredPages() {
    }

    /**
     * 一条待声明的页面：route（相对前端 base，以 / 开头）+ 展示说明。
     */
    public static final class Page {

        private final String route;
        private final String description;

        public Page(String route, String description) {
            this.route = route;
            this.description = description;
        }

        /** 前端路由路径（如 {@code /index}、{@code /system/user}）。 */
        public String getRoute() {
            return route;
        }

        /** 页面说明（展示于 {@code /soyshttp pages}）。 */
        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return route + (description == null ? "" : " —— " + description);
        }
    }

    /**
     * 固定 SPA 页面（与 {@code RuoYi-Vue2-master/src/router/index.js} 的 constantRoutes 对齐）。
     * 不含 /401、/404（错误页）与 /redirect/:path(.*)（内部跳转中转）。
     */
    public static List<Page> fixedPages() {
        List<Page> out = new ArrayList<>();
        out.add(new Page("/index", "运营总览（首页）"));
        out.add(new Page("/login", "登录页"));
        out.add(new Page("/user/profile", "个人中心"));
        return out;
    }

    /**
     * 菜单表驱动的页面（{@code erp_menu}：内置 + 自定义 C 菜单）。
     *
     * <p>路由口径与 {@code MenuRouteServiceImpl.routeFromMenu} 一致：隐藏（visible=1）与按钮（F）跳过；
     * 外链（isFrame=0）与 http(s)/协议相对地址不作为站内路由声明；路径按父子链拼接
     * （顶层 path 通常为 {@code /system}，子项为相对路径 {@code user} → {@code /system/user}）。</p>
     */
    public static List<Page> menuPages() {
        List<Page> out = new ArrayList<>();
        List<ErpMenu> menus;
        try {
            menus = DATA.select(ErpMenu.class);
        } catch (Exception ex) {
            log.warnT("mcerp.log.declared-pages-menu-fail", "读取菜单表失败，跳过菜单页声明: {0}", ex.toString());
            return out;
        }
        if (menus == null || menus.isEmpty()) {
            return out;
        }
        Map<Long, ErpMenu> byId = new HashMap<>();
        for (ErpMenu m : menus) {
            if (m != null && m.getMenuId() != null) {
                byId.put(m.getMenuId(), m);
            }
        }
        Map<Long, String> fullCache = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (ErpMenu m : menus) {
            if (m == null || !isPageMenu(m.getMenuType(), m.getVisible(), m.getIsFrame())) {
                continue;
            }
            String full = fullMenuPath(m, byId, fullCache, 0);
            if (full == null || !seen.add(full)) {
                continue;
            }
            String name = m.getMenuName() == null || m.getMenuName().trim().isEmpty()
                    ? full : m.getMenuName().trim();
            out.add(new Page(full, name));
        }
        return out;
    }

    // ===== 内部：菜单表路径拼接 =====

    /**
     * 菜单是否为可打开页面（C 菜单 / 可见 / 非外链）。M 目录不是页面（自身无组件内容），单独判断。
     */
    private static boolean isPageMenu(String menuType, String visible, String isFrame) {
        String type = menuType == null ? "C" : menuType;
        if ("F".equals(type) || "M".equals(type)) {
            return false;
        }
        if ("1".equals(visible)) {
            return false;
        }
        // isFrame='0' 是外链（path 存的是完整 URL，前端新窗口打开，不是站内路由）
        return !"0".equals(isFrame);
    }

    /**
     * 递归拼菜单全路径：父链全路径 + 自身 path（顶层 path 自带前导 /；子级为相对路径）。
     * 返回 null 表示该节点不可声明（空路径 / 外链 / 含路由参数 / 成环）。
     */
    private static String fullMenuPath(ErpMenu menu, Map<Long, ErpMenu> byId,
                                       Map<Long, String> cache, int depth) {
        if (menu == null || depth > MAX_DEPTH) {
            return null;
        }
        Long id = menu.getMenuId();
        if (id != null && cache.containsKey(id)) {
            return cache.get(id);
        }
        String own = menu.getPath();
        String parentPath = "";
        Long parentId = menu.getParentId();
        if (parentId != null && parentId != 0L) {
            ErpMenu parent = byId.get(parentId);
            if (parent != null) {
                parentPath = fullMenuPath(parent, byId, cache, depth + 1);
                if (parentPath == null) {
                    // 父级路径不可用（空路径/外链/成环）→ 子级无法拼出站点路由
                    if (id != null) {
                        cache.put(id, null);
                    }
                    return null;
                }
            }
        }
        String full = joinRoute(parentPath, own);
        if (id != null) {
            cache.put(id, full);
        }
        return full;
    }

    // ===== 内部：路由路径拼接/规范化 =====

    /**
     * 拼接并规范化路由：父级路径 + 自身路径（自身以 / 开头视为绝对路径）；外链/参数化/空路径返回 null。
     */
    static String joinRoute(String parentPath, String ownPath) {
        if (ownPath == null) {
            return null;
        }
        String own = ownPath.trim();
        if (own.isEmpty() || isExternal(own) || own.indexOf('?') >= 0 || own.indexOf('#') >= 0) {
            return null;
        }
        String joined;
        if (own.startsWith("/")) {
            joined = own;
        } else {
            String base = parentPath == null || parentPath.isEmpty() ? "" : parentPath;
            joined = base + "/" + own;
        }
        String normalized = normalizeRoute(joined);
        if (normalized == null || normalized.equals("/")) {
            return null;
        }
        return normalized;
    }

    /** 站外地址判断：http(s):// 或 // 协议相对地址。 */
    private static boolean isExternal(String path) {
        return path.startsWith("http://") || path.startsWith("https://") || path.startsWith("//");
    }

    /**
     * 规范化路由：折叠重复斜杠、去尾部斜杠；含路由参数（: / *）的路径不可直接打开，返回 null。
     */
    private static String normalizeRoute(String raw) {
        if (raw == null) {
            return null;
        }
        String p = raw.trim();
        if (p.isEmpty() || p.indexOf(':') >= 0 || p.indexOf('*') >= 0) {
            return null;
        }
        if (!p.startsWith("/")) {
            p = "/" + p;
        }
        while (p.indexOf("//") >= 0) {
            p = p.replace("//", "/");
        }
        while (p.length() > 1 && p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }
}