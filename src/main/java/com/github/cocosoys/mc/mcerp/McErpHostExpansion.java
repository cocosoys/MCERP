package com.github.cocosoys.mc.mcerp;

import com.github.cocosoys.mc.mcerp.controller.ErpAuthController;
import com.github.cocosoys.mc.mcerp.controller.ErpConfigController;
import com.github.cocosoys.mc.mcerp.controller.ErpDashboardController;
import com.github.cocosoys.mc.mcerp.controller.ErpDictController;
import com.github.cocosoys.mc.mcerp.controller.ErpLogController;
import com.github.cocosoys.mc.mcerp.controller.ErpMenuController;
import com.github.cocosoys.mc.mcerp.controller.ErpNoticeController;
import com.github.cocosoys.mc.mcerp.controller.ErpUserController;
import com.github.cocosoys.mc.mcerp.impl.AuthServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.MenuRouteServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.OperLogServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpConfigServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpDictServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpLogServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpMenuServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpNoticeServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpUserServiceImpl;
import com.github.cocosoys.mc.mcerp.impl.ErpDashboardServiceImpl;
import com.github.cocosoys.mc.mcerp.service.AuthService;
import com.github.cocosoys.mc.mcerp.service.MenuRouteService;
import com.github.cocosoys.mc.mcerp.service.OperLogService;
import com.github.cocosoys.mc.mcerp.service.ErpConfigService;
import com.github.cocosoys.mc.mcerp.service.ErpDictService;
import com.github.cocosoys.mc.mcerp.service.ErpLogService;
import com.github.cocosoys.mc.mcerp.service.ErpMenuService;
import com.github.cocosoys.mc.mcerp.service.ErpNoticeService;
import com.github.cocosoys.mc.mcerp.service.ErpUserService;
import com.github.cocosoys.mc.mcerp.service.ErpDashboardService;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysExpansion;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysHttpOverMcApi;
import com.github.cocosoys.mc.soyshttpovermc.web.WebRegistry;
import lombok.CustomLog;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCERP 宿主扩展（原 McerpExpansion 更名承接）：MCERP 自身的 {@link SoysExpansion} 门户。
 * <ul>
 *   <li>构造收 {@link MCERP} 实例，内部集中创建 Service 层与全部 Controller 实例
 *       （本类自治，MCERP 主类无需暴露 service 字段）</li>
 *   <li>{@link #buildControllers()}：记录全部 controller 实例化（批量注册/注销共用同一来源）；
 *       主插件默认 {@code registerController()} 自动遍历本来源逐例正常登记
 *       （补 /plugins/&lt;插件名&gt; 前缀 → 路由 /api/plugins/MCERP/&lt;类级前缀&gt;/*），
 *       {@code unregisterController()} 自动逐例卸载——无需重写注册/注销逻辑</li>
 *   <li>{@link #resourceRoot()} 返回 "dist"：骨架 {@code registerPages()} 自动托管前端页面
 *       （等价原 {@code registerResourceDirectory(this,"/",cl,"dist")}，额外打
 *       {@code expansion:MCERP} tag → 可精确卸载）</li>
 *   <li>{@link #getIdentifier()}="MCERP"：页面 tag / 冲突检测 / 文档展示</li>
 * </ul>
 *
 * <p>宿主不参与 ERP 模块登记：本类是 SoysExpansion 直系子类（非 {@link McerpExpansion}），
 * MCERP 的"是否 ERP 模块"判定（{@code instanceof McerpExpansion}）天然排除宿主。</p>
 *
 * <p><b>扩展声明页（SOYS 1.5.2）</b>：MCERP 前端是 vue-router history SPA，物理文件之外的
 * “可打开页面”由 {@link #registerDeclaredPages()} 申报（固定页走宿主 tag {@code expansion:MCERP}）；
 * 菜单表（{@code erp_menu}）驱动的内置/自定义菜单页走 {@link #DYNAMIC_PAGES_TAG}，
 * 由 {@link #syncDeclaredPages()} 增量同步。ERP 模块页由各模块插件自行申报，不在此处。</p>
 */
@CustomLog
public class McErpHostExpansion extends SoysExpansion {

    /**
     * 动态声明页来源 tag（菜单表驱动的菜单页）：与宿主 dist 物理页 tag（{@code expansion:MCERP}）隔离，
     * 每次同步只清理/重建本 tag 下的声明，不影响固定页与物理页；宿主反注册时一并清理。
     */
    public static final String DYNAMIC_PAGES_TAG = "mcerp:declared-pages";

    /** 全部 Controller 实例清单（集中实例化，批量注册/注销共用） */
    private final List<Object> controllers;

    public McErpHostExpansion(MCERP instance) {
        ErpRegistry registry = instance.getRegistry();
        // ===== Service 层 =====
        AuthService authService = new AuthServiceImpl(registry);
        MenuRouteService menuRouteService = new MenuRouteServiceImpl(registry, authService);
        OperLogService operLogService = new OperLogServiceImpl(authService);
        ErpUserService sysUserService = new ErpUserServiceImpl(authService, operLogService, registry);
        ErpMenuService sysMenuService = new ErpMenuServiceImpl(registry, operLogService);
        ErpDictService sysDictService = new ErpDictServiceImpl(operLogService);
        ErpConfigService sysConfigService = new ErpConfigServiceImpl(operLogService);
        ErpNoticeService sysNoticeService = new ErpNoticeServiceImpl(operLogService);
        ErpLogService sysLogService = new ErpLogServiceImpl();
        ErpDashboardService dashboardService = new ErpDashboardServiceImpl(registry);
        // ===== 记录所有 controller 实例化 =====
        List<Object> list = new ArrayList<>();
        list.add(new ErpAuthController(authService, menuRouteService));
        list.add(new ErpUserController(sysUserService));
        list.add(new ErpMenuController(sysMenuService));
        list.add(new ErpDictController(sysDictService));
        list.add(new ErpConfigController(sysConfigService));
        list.add(new ErpNoticeController(sysNoticeService));
        list.add(new ErpLogController(sysLogService));
        list.add(new ErpDashboardController(dashboardService));
        this.controllers = list;
    }

    /** 模块唯一标识（页面 tag / 冲突检测 / 文档展示） */
    @Override
    public String getIdentifier() {
        return MCERP.getInstance().getName();
    }

    /**
     * 记录所有 controller 实例化：主插件 registerController()/unregisterController()
     * 自动遍历本来源批量登记/注销（默认实现已内置，本扩展仅提供来源列表）。
     */
    @Override
    protected List<Object> buildControllers() {
        return Collections.unmodifiableList(controllers);
    }

    /** 前端页面资源根：骨架 registerPages() 自动托管 dist 目录 */
    @Override
    protected String resourceRoot() {
        return "dist";
    }

    /**
     * 页面托管：骨架完成 dist 托管后，追加登记数据文件夹下的 avatar 目录
     * （重启后已上传头像仍可被访问；目录不存在时 registerAvatarDirectory 内部静默跳过）。
     * 本扩展的实例 getApi() 作为门面引用注入，供头像静态工具缓存使用。
     */
    @Override
    protected boolean registerPages() {
        boolean ok = super.registerPages();
        ErpUserServiceImpl.registerAvatarDirectory(getApi());
        return ok;
    }

    /**
     * 扩展声明页（SOYSHTTPOverMC 1.5.2+）：申报 MCERP 宿主前端的 SPA 路由
     * （由 vue-router 静态路由/菜单动态路由承接、不是 dist 下的物理文件），
     * 供 {@code /soyshttp pages} 与 ERP「页面列表」检索展示。
     *
     * <p>固定页（运营总览/登录/个人中心）走框架 {@link #declarePage(String, String)}，自动带
     * owner=MCERP 与 {@code expansion:MCERP} tag，卸载由 {@code unregisterPages()} 按 tag 清理；
     * 菜单页（内置 + 自定义，与 getRouters 同源于 {@code erp_menu} 表）由 {@link #syncDeclaredPages()} 走
     * {@link #DYNAMIC_PAGES_TAG} 增量同步。</p>
     *
     * <p>仅作「可打开页面」声明，不参与内容伺服/缓存/权限判定（真实可打开仍取决于前端路由与 SPA 回退）。</p>
     */
    @Override
    protected void registerDeclaredPages() {
        for (ErpDeclaredPages.Page p : ErpDeclaredPages.fixedPages()) {
            declarePage(p.getRoute(), p.getDescription());
        }
        syncDeclaredPages();
    }

    /**
     * 页面反注册：骨架按宿主 tag（{@code expansion:MCERP}）卸载 dist 物理页与固定声明页后，
     * 追加清理本宿主用 {@link #DYNAMIC_PAGES_TAG} 声明的菜单页（不在骨架 tag 范围内）。
     */
    @Override
    protected void unregisterPages() {
        super.unregisterPages();
        SoysHttpOverMcApi a = getApi();
        if (a != null) {
            try {
                a.getWebPage().unregisterDeclaredPagesByTag(DYNAMIC_PAGES_TAG);
            } catch (Exception ex) {
                log.warnT("mcerp.log.declared-pages-sync-fail", "MCERP 声明页清理失败: {0}", ex.toString());
            }
        }
    }

    /**
     * 动态声明页同步（幂等增量）：按当前菜单表（{@code erp_menu}）把「MCERP 可打开的菜单页」
     * 同步到 SOYS 扩展声明页表（{@link #DYNAMIC_PAGES_TAG}）。
     *
     * <p>只声明新增/变化的路径；若存在已不存在的旧路径（菜单被删/隐藏），
     * 按 {@link #DYNAMIC_PAGES_TAG} 整组清空后重建。无变化时零操作（不刷日志）。
     * 触发点：宿主 {@link #registerDeclaredPages()}（首次）、
     * {@link MCERP#syncDeclaredPages()}（/mcerp reload、/soyshttp reload、启动后兜底扫描）。</p>
     */
    public void syncDeclaredPages() {
        SoysHttpOverMcApi a = getApi();
        Plugin o = getOwner();
        if (a == null || o == null) {
            return;
        }
        try {
            // 当前本宿主 tag 下已声明的动态页：fullPath → description
            Map<String, String> existing = new LinkedHashMap<>();
            for (WebRegistry.DeclaredPage d : a.getWebPage().listDeclaredPages(o)) {
                if (d.tags != null && d.tags.contains(DYNAMIC_PAGES_TAG)) {
                    existing.put(d.path, d.description);
                }
            }
            // 目标动态页：fullPath → Page（同 path 去重，后声明者覆盖）
            Map<String, ErpDeclaredPages.Page> desired = new LinkedHashMap<>();
            for (ErpDeclaredPages.Page p : ErpDeclaredPages.menuPages()) {
                desired.put(fullPathOf(o.getName(), p.getRoute()), p);
            }
            // 有旧路径已不在目标集合 → 整组清空重建（WebRegistry 无按 path 移除声明页的接口）
            boolean stale = false;
            for (String path : existing.keySet()) {
                if (!desired.containsKey(path)) {
                    stale = true;
                    break;
                }
            }
            if (stale) {
                a.getWebPage().unregisterDeclaredPagesByTag(DYNAMIC_PAGES_TAG);
                existing.clear();
            }
            if (desired.isEmpty()) {
                return;
            }
            for (Map.Entry<String, ErpDeclaredPages.Page> e : desired.entrySet()) {
                String path = e.getKey();
                ErpDeclaredPages.Page p = e.getValue();
                if (existing.containsKey(path) && equalDesc(existing.get(path), p.getDescription())) {
                    continue; // 已声明且说明未变：跳过（避免重复声明刷日志）
                }
                a.getWebPage().declarePage(o, p.getRoute(), p.getDescription(), DYNAMIC_PAGES_TAG);
            }
        } catch (Exception ex) {
            log.warnT("mcerp.log.declared-pages-sync-fail", "MCERP 声明页同步失败: {0}", ex.toString());
        }
    }

    /** 与 WebRegistry.declarePage 同口径的最终 path（route 已带 /web/plugins/ 前缀时原样使用，否则补 /web/plugins/&lt;owner&gt;）。 */
    private static String fullPathOf(String ownerName, String route) {
        if (route != null && route.startsWith("/web/plugins/")) {
            return route;
        }
        return "/web/plugins/" + ownerName + (route == null ? "" : route);
    }

    private static boolean equalDesc(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    @Override protected String[] dataRoots() {
        return new String[]{"data"};
    }

    @Override protected String[] sqlRoots() {
        return new String[]{"sql"};
    }
}
