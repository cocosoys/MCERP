package com.github.cocosoys.mc.mcerp.impl;

import static com.github.cocosoys.mc.mcerp.i18n.McerpI18n.t;

import com.github.cocosoys.mc.mcerp.ErpRegistry;
import com.github.cocosoys.mc.mcerp.entity.ErpMenu;
import com.github.cocosoys.mc.mcerp.entity.ErpUser;
import com.github.cocosoys.mc.mcerp.entity.vo.ErpMenuVO;
import com.github.cocosoys.mc.mcerp.entity.vo.ErpModuleVO;
import com.github.cocosoys.mc.mcerp.entity.vo.UserInfoVO;
import com.github.cocosoys.mc.mcerp.service.AuthService;
import com.github.cocosoys.mc.soyshttpovermc.HttpOverMcPlugin;
import com.github.cocosoys.mc.soyshttpovermc.orm.DATA;
import com.github.cocosoys.mc.soyshttpovermc.permission.local.LocalPermissionStore;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.gateway.policy.auth.issuer.CredentialPresentation;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户信息实现：登录会话完全交给 SOYS 主插件 auth（/api/auth/* + soys-auth.js），
 * 本实现只做：
 * <ul>
 *   <li>currentPlayer：经 SOYS CombinedPermissionService.subjectOf 解析 Bearer/Cookie 凭证主体；</li>
 *   <li>hasPermission / isOp / permissionsOf：SOYS 组合权限判定（OP 全放行）；</li>
 *   <li>getInfo：若依契约 {user, roles, permissions}。</li>
 * </ul>
 */
public class AuthServiceImpl implements AuthService {

    private final ErpRegistry registry;

    public AuthServiceImpl(ErpRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String currentPlayer(CredentialPresentation credential) {
        String player = playerOf(credential);
        if (player != null && !player.isEmpty()) {
            ensureUserRegistered(player);
        }
        return player;
    }

    /** 首次进入 ERP 自动登记到 erp_user（便于用户管理页做按钮权限分配）。 */
    private final Set<String> registeredUsers = new HashSet<>();

    private void ensureUserRegistered(String player) {
        // 与 SOYS 身份键一致：玩家名按精确拼写区分（Admin 与 admin 是不同身份）
        if (!registeredUsers.add(player)) {
            return; // 本进程已登记过
        }
        for (ErpUser u : DATA.select(ErpUser.class)) {
            if (player.equals(u.getUserName())) {
                return; // 已存在
            }
        }
        ErpUser u = new ErpUser();
        u.setUserName(player);
        u.setNickName(player);
        u.setEmail("");
        u.setPhonenumber("");
        u.setSex("0");
        u.setStatus("0");
        u.setRemark(t("mcerp.user.auto-register-remark", "首次进入 ERP 自动登记"));
        u.setCreateTime(AuthService.now());
        DATA.insert(u);
    }

    @Override
    public boolean hasPermission(CredentialPresentation credential, String permission) {
        if (permission == null || permission.isEmpty()) {
            return true;
        }
        HttpOverMcPlugin soys = HttpOverMcPlugin.getInstance();
        if (soys == null || soys.getCombinedPermissionService() == null) {
            return true; // SOYS 未就绪时不阻断
        }
        // OP 全放行：isOp 按 Bukkit 离线模式精确 UUID 判定（名字大小写敏感，"Admin" 与 "admin" 是不同身份），
        // 与 SOYS 网关 PlayerPermissionService 口径一致，不做名字大小写归一。
        if (isOp(playerOf(credential))) {
            return true;
        }
        return soys.getCombinedPermissionService().hasPermission(credential, permission);
    }

    /** 取凭证主体名（不做自动登记，避免权限判定路径写库）。 */
    private String playerOf(CredentialPresentation credential) {
        if (credential == null || !credential.hasAnyCredential()) {
            return null;
        }
        HttpOverMcPlugin soys = HttpOverMcPlugin.getInstance();
        if (soys == null || soys.getCombinedPermissionService() == null) {
            return null;
        }
        return soys.getCombinedPermissionService().subjectOf(credential);
    }

    @Override
    public AjaxResult getInfo(CredentialPresentation credential) {
        String player = currentPlayer(credential);
        if (player == null) {
            return AjaxResult.error(t("mcerp.common.not-logged-in", "未登录"));
        }
        // RuoYi 契约：user/roles/permissions 放顶层，前端 store/modules/user.js 直接读 res.user/res.roles/res.permissions
        AjaxResult ok = AjaxResult.success();
        ok.put("user", userInfo(player));
        List<String> roles = new ArrayList<>();
        roles.add(isOp(player) ? "admin" : "common");
        ok.put("roles", roles);
        ok.put("permissions", permissionsOf(credential));
        return ok;
    }

    private UserInfoVO userInfo(String player) {
        ErpUser u = findUser(player);
        UserInfoVO user = new UserInfoVO();
        user.setUserId(player);
        user.setUserName(player);
        user.setNickName(u != null && u.getNickName() != null && !u.getNickName().isEmpty() ? u.getNickName() : player);
        user.setAvatar("");
        user.setSex(u == null ? "0" : u.getSex());
        user.setEmail(u == null ? "" : u.getEmail());
        user.setPhonenumber(u == null ? "" : u.getPhonenumber());
        user.setStatus(u == null ? "0" : u.getStatus());
        user.setCreateTime(u == null ? null : u.getCreateTime());
        return user;
    }

    @Override
    public ErpUser findUser(String userName) {
        // 精确拼写匹配：与 SOYS identity_key（UUID 派生，大小写敏感）语义一致
        for (ErpUser u : DATA.select(ErpUser.class)) {
            if (userName != null && userName.equals(u.getUserName())) {
                return u;
            }
        }
        return null;
    }

    @Override
    @SuppressWarnings("deprecation") // getOfflinePlayer(String) 已过时（推荐 UUID 重载），
                                     // 但按名派生与 SOYS IdentityKeys.uuidOfName 同源，有意保留
    public boolean isOp(String player) {
        if (player == null || player.isEmpty()) {
            return false;
        }
        // 与 SOYS core 对齐：统一走 Bukkit 原生派生（getOfflinePlayer(name).getUniqueId()）。
        // 离线模式 UUID 参与名字哈希、大小写敏感，Admin 与 ops.json 中的 admin 是不同 UUID，
        // 因此不再把非权威拼写视为 OP——判定口径与网关 PlayerPermissionService 保持一致。
        OfflinePlayer op = Bukkit.getOfflinePlayer(player);
        return op != null && op.isOp();
    }

    @Override
    public LocalPermissionStore getPermissionStore() {
        HttpOverMcPlugin soys = HttpOverMcPlugin.getInstance();
        if (soys == null || soys.getCombinedPermissionService() == null) {
            return null;
        }
        return soys.getCombinedPermissionService().getLocalStore();
    }

    @Override
    public List<String> permissionsOf(CredentialPresentation credential) {
        List<String> result = new ArrayList<>();
        // 内置 + 自定义菜单权限（erp_menu 表驱动，含初始化数据中的按钮 F 权限标识）
        for (ErpMenu m : DATA.select(ErpMenu.class)) {
            String perm = m.getPerms();
            if (perm != null && !perm.isEmpty() && !result.contains(perm) && hasPermission(credential, perm)) {
                result.add(perm);
            }
        }
        for (ErpModuleVO m : registry.getModules()) {
            collectPerms(m.getPermission(), credential, result);
            collectMenuPerms(m.getChildren(), credential, result);
        }
        return result;
    }

    private void collectPerms(String perm, CredentialPresentation credential, List<String> out) {
        if (perm != null && !perm.isEmpty() && !out.contains(perm) && hasPermission(credential, perm)) {
            out.add(perm);
        }
    }

    private void collectMenuPerms(List<ErpMenuVO> menus,
                                  CredentialPresentation credential, List<String> out) {
        for (ErpMenuVO m : menus) {
            collectPerms(m.getPerms(), credential, out);
            collectMenuPerms(m.getChildren(), credential, out);
        }
    }
}
