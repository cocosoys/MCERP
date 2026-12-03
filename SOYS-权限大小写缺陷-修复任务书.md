# 缺陷单：离线模式下玩家名大小写导致 `@ApiPermission` 端点误判 403

> 交付对象：SOYSHTTPOverMC 仓库维护者 / 负责修复的 AI
> 出具方：MCERP 侧排查（Spigot 1.12.2 实机复现）
> 归属结论：**缺陷位于 SOYSHTTPOverMC core（身份归一 + 判权）**，MCERP 不是责任方

---

## 0. 结论（先看这段）

同一个玩家以不同大小写登录（`admin` / `Admin` / `ADMIN`），在 MCERP 中：

- 菜单、路由、按钮权限**完全正常**（11 个顶级模块、`roles=admin`、`permissions=180`）；
- 任何业务数据接口**全部 403**（`无权访问: 用户列表（需要 mcerp:system:user:list）`）。

根因是 SOYS 的两处行为叠加，与 MCERP 无关：

1. **签发令牌时不做身份归一**：`sub` 原样写入用户输入的大小写。
2. **判权时按精确大小写识别玩家**：在线用 `Bukkit.getPlayerExact`（精确匹配），离线用 `Bukkit.getOfflinePlayer(name).isOp()`。而 1.12.2 的离线 UUID 是 `MD5("OfflinePlayer:" + name)`，**名字参与哈希、大小写敏感**，于是同一个人被拆成多个 UUID，OP 名单里只认其中一个。

MCERP 侧唯一的“异常”是我们此前给菜单链路加的一处 OP 大小写短路（见 §10），它让**菜单**看起来正常，从而把 SOYS 的判权缺陷暴露得更明显——这是掩蔽，不是成因。

---

## 1. 环境与版本

| 项 | 值 |
| --- | --- |
| 服务端 | Spigot 1.12.2（`Spigot-1.12.2-build1573k.jar`） |
| 网关 | `plugins/SOYSHTTPOverMC-1_12-1.4.1.jar`（源码：`SOYSHTTPOverMC/core`） |
| 业务插件 | `plugins/MCERP-1.4.1.jar` |
| 登录插件 | AuthMe（网页登录校验大小写不敏感，`Admin` + 正确密码可通过） |
| `server.properties` | `online-mode=false`、`white-list=false` |
| `ops.json` | 唯一 OP：`{"uuid":"36881d51-7477-3eb6-91a1-dfc11065590d","name":"admin","level":4}` |
| 存储后端 | YAML（`sqlite.enabled: false`、`mysql.enabled: false`） |

---

## 2. 症状

1. 网页以 `Admin` 登录成功；
2. 侧边栏显示全部目录与菜单（与 `admin` 一致）；
3. 点开任意列表、执行任意写操作，提示“当前操作没有权限”；
4. 服务端返回体实际是 `{"msg":"无权访问: 用户列表（需要 mcerp:system:user:list）","code":403}`。

---

## 3. 最小复现

```bash
BASE=https://127.0.0.1:25565

# 1) 登录（注意：该端点只接受 form-urlencoded，JSON body 会返回 400 缺少必填参数）
curl -k -s -X POST "$BASE/api/auth/login" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  --data "username=Admin&password=<正确密码>"
# → {"code":200,"data":{"player":"Admin","token":"st_...","mode":"offline"}}

# 2) 菜单接口：放行
curl -k -s "$BASE/api/plugins/MCERP/auth/getRouters" -H "Authorization: Bearer <token>"
# → 11 个顶级模块

# 3) 数据接口：403
curl -k -s -o /dev/null -w "%{http_code}\n" \
  "$BASE/api/plugins/MCERP/system/user/list?pageNum=1&pageSize=5" \
  -H "Authorization: Bearer <token>"
# → {"msg":"无权访问: 用户列表（需要 mcerp:system:user:list）","code":403}
```

实测对照（同一密码、仅改大小写）：

| 登录名 | JWT `sub` | `getInfo` | `getRouters` | `system/user/list` |
| --- | --- | --- | --- | --- |
| `admin` | `admin` | roles=admin, perms=180 | 11 模块 | **200**（3 条数据） |
| `Admin` | `Admin` | roles=admin, perms=180 | 11 模块 | **403** |
| `ADMIN` | `ADMIN` | roles=admin, perms=180 | 11 模块 | **403** |

---

## 4. 证据链

### 4.1 拒绝动作发生在 SOYS 网关，不在业务插件

`ApiRegistry`（网关分发）对声明了 `@ApiPermission` 的端点执行：

```
permissionService.hasPermission(credential, endpoint.permission)
    → false
    → AjaxResult.forbiddenT("ajax.registry.no-permission",
                            "无权访问: {0}（需要 {1}）", apiName, permission)
```

反编译该 jar 可见常量池中的 `ajax.registry.no-permission` 与 `无权访问: {0}（需要 {1}）`，以及硬编码 `sipush 403`。业务侧返回的 403 文案与此完全一致。

### 4.2 令牌的 `sub` 就是用户输入的原样大小写

- `AuthLoginBridge.login(username, password)` → `verifyPassword(username, ...)`（AuthMe 大小写不敏感，故能通过）→ `issueByUsername0(username)`；
- `issueByUsername0` 直接 `issueToken(name, mode)` → `SessionTokenIssuer.issueToken(player, mode)`；
- `SessionTokenIssuer.issue(subject, ...)` 把 `subject` 原样写进 JWT；
- `subjectOf(credential)` 只是 `return payload.subject`，**全链路没有任何归一**。

位置：`core/.../bridge/AuthLoginBridge.java:311-314、337-344、356-360、889-897`；`core/.../issuer/SessionTokenIssuer.java:109-125、275-279`。

### 4.3 判权实现按精确大小写识别玩家

`core/.../permission/PlayerPermissionService.java:34-48`：

```java
String player = issuer.subjectOf(credential);
Player online = Bukkit.getPlayerExact(player);          // 精确匹配
if (online != null) return online.hasPermission(permission);
return Bukkit.getOfflinePlayer(player).isOp();          // 离线 UUID 大小写敏感
```

- 在线且真名就是 `Admin` 时可能通过（OP 对未注册节点按默认 `op` 级放行）；
- **离线（只登录网页、未进游戏）时必然走到 `isOp()`**，而 `Admin` 的离线 UUID 不等于 ops.json 里 `admin` 的 UUID → `false`；
- 之后 `CombinedPermissionService` 继续查 provider / `LocalPermissionStore`，而该库主键同样由 `UuidUtil.keyOf(name)` → `Bukkit.getOfflinePlayer(name)` 派生（`LocalPermissionStore.java:62-64`、`UuidUtil.java:29-34、80-87`），键仍然对不上 → 最终 `false`。

### 4.4 UUID 实证（本机计算，算法与 1.12.2 一致）

| 名字 | `MD5("OfflinePlayer:" + name)` 派生 UUID | 是否等于 ops.json |
| --- | --- | --- |
| `admin` | `36881d51-7477-3eb6-91a1-dfc11065590d` | **是** |
| `Admin` | `40c73079-eb42-3445-9f3c-c31a5964a44a` | 否 |
| `ADMIN` | `f462eb29-aa29-3588-8da2-a2565774ca02` | 否 |

### 4.5 排除法：MCERP 侧没有任何判权代码

- MCERP 的 controller 包内只有 `@ApiPermission("...")` 这类**声明**，全仓搜索 `hasPermission` 仅命中 `AuthServiceImpl`（菜单链路）与 `MenuRouteServiceImpl`，controller 内一次都没有调用；
- 因此数据接口的放行/拒绝 100% 由网关决定。

### 4.6 责任矩阵

| 现象 | 产生方 | 位置 |
| --- | --- | --- |
| 登录接受非权威大小写，但把原样名字写进 token | SOYS | `AuthLoginBridge` / `SessionTokenIssuer` |
| OP 离线判定失败（UUID 大小写敏感） | SOYS | `PlayerPermissionService.hasPermission` |
| 权限组/用户键与权威身份错位（影响非 OP） | SOYS | `LocalPermissionStore.userKey` / `UuidUtil.keyOf` |
| 菜单侧“看起来全有权限” | MCERP（临时绕过） | `AuthServiceImpl.hasPermission`，见 §10 |

---

## 5. 根因定义（三个缺陷，同一族）

- **D1（身份不归一）**：登录成功即签发，但 `sub` 保留用户输入大小写；Minecraft 的玩家名语义是大小写不敏感，令牌却把它当成唯一身份。
- **D2（判权大小写敏感）**：在线用 `getPlayerExact`、离线用“名字派生 UUID 再 `isOp()`”，两者都不做大小写归一，导致 OP 与组权限在非权威拼写下全部失效。
- **D3（存储键大小写敏感）**：权限库主键由 `UuidUtil.keyOf(name)` 派生；同一玩家不同拼写 = 不同主键，组/用户权限查不到。

影响面不止 OP：任何非 OP 玩家以非注册拼写登录，同样会遇到权限组失效、设备绑定/SSO 票据/IP 免登录认不出（这些旁路数据结构也按原始名字做 key）。

---

## 6. 修复验收标准（必须逐条验证）

1. `admin` / `Admin` / `ADMIN` 三种拼写登录后，JWT `sub` 完全一致（权威拼写），`getInfo` 返回同一身份。
2. 三种拼写都能以 **OP** 身份访问任意 `@ApiPermission` 端点：离线（未进游戏）与在线两种情况都要通过。
3. 非 OP 玩家 `Steve` 以 `steve` 登录，看到的组与权限和 `Steve` 完全一致；写操作同样放行。
4. 同一玩家在权限库中只有一份身份数据；既有数据**不因本次修复而失配**（升级后原有组权限仍然生效）。
5. 修复前签发的旧令牌**无需强制重登**即可正常判权（建议在判权入口做归一，而不是只改签发）。
6. 不存在的玩家名仍然被拒绝（401/403），**不得**退化成“任何名字都放行”。
7. `X-API-Key`（`ak_`）/ 服主 adm 令牌路径行为不变。
8. 性能：判权链路上不出现每请求 `getOfflinePlayers()` 全量扫描；名字归一必须走缓存（建议 O(1) 命中）。
9. 所有依赖 `@ApiPermission` 的插件（本服 8 个 ERP 插件 + 主插件自身管理端点）回归通过。

---

## 7. 建议实现方案（供修复 AI 参考，可等价替换）

### 7.1 新增统一的“权威名”解析器

位置建议：`core/.../util/PlayerNames.java`（或 `permission` 包内），对外只暴露两个方法：

```java
/** 权威名解析：解析不到返回 null（调用方按拒绝处理），绝不原样返回未识别输入 */
public static String canonical(String raw);

/** 权威名 → 主键（复用现有 UuidUtil，但入参必须是 canonical 结果） */
public static String keyOf(String raw);
```

`canonical(raw)` 解析优先级（命中即返回）：

1. 输入是 UUID → `Bukkit.getOfflinePlayer(uuid).getName()`；
2. 在线玩家：遍历 `Bukkit.getOnlinePlayers()` 用 `equalsIgnoreCase`，返回 `player.getName()`；
3. OP 名单：遍历 `Bukkit.getOperators()`，`getName().equalsIgnoreCase(raw)` → 返回 OP 记住的名字；
4. 已知玩家索引：由 `usercache.json` / 首次 `getOfflinePlayers()` 构建一次 `lowercase → 权威名` 映射，登录/进出服增量更新（**禁止每请求全量扫描**）；
5. 权限库已登记用户（`SoysPermUser` 的玩家名字段）`equalsIgnoreCase` 命中；
6. AuthMe 注册名（若 provider 能给出）作为最后来源；
7. 全部未命中 → `null`。

> 关键点：`canonical` 必须能覆盖“离线且从未进过服、只在网页注册过”的玩家，否则 D1 之外还会引入新的误拒。AuthMe 名单优先于“未识别即拒绝”。

### 7.2 四个接入点

| 接入点 | 改动 | 目的 |
| --- | --- | --- |
| `AuthLoginBridge.issueByUsername0` / `issueToken` | 签发前 `canonical`；解析失败 → 登录失败；`jsonWithCookie` 返回权威名 | 从源头统一身份（D1） |
| `PlayerPermissionService.hasPermission` | 先 `canonical`，再 `getPlayerExact` / OP 判定；并补一次 `Bukkit.getOperators()` 的 `equalsIgnoreCase` 兜底 | 修 D2，且兼容旧 token |
| `CombinedPermissionService` / `LocalPermissionStore` 查询入口 | 查库前 `canonical`；`userKey` 用权威名派生 | 修 D3 |
| `AuthLoginBridge` 的旁路 Map（`playerTokens`、`webLoginIps`、`gameLoginIps`、设备绑定 `SoysDeviceBinding.player`、SSO 票据 `subject`） | 统一以权威名（或小写归一键）为 key，读写都用归一键 | 避免“绑定了但认不出” |

### 7.3 兼容旧数据与旧令牌

- **旧令牌**：只在判权入口归一（§7.2 第二行），不要求重登；归一是幂等的。
- **旧库键**：读取时先按 `canonical` 派生的新键查，未命中再按原始输入键查一次（只读兼容），写入统一用新键；可选提供一次性迁移命令，但**不要**在启动时静默批量重写。
- **审计日志**：建议记录“权威名 + 原始输入”两个字段，便于事后追溯谁用了哪种拼写。

### 7.4 禁止项（很容易踩）

1. 不要把 `PlayerPermissionService.hasPermission` 改成“解析不到就 `return true`”——这会把全服 API 变成开放。
2. 不要只按 UUID 判断 OP（离线 UUID 本身就是大小写敏感的产物，必须按名字忽略大小写比对）。
3. 不要修改 `UuidUtil.keyOf` 的底层算法（会一次性打断所有历史数据），只在调用入口归一。
4. 不要把修复推到业务插件（让每个插件自行判权）——默认拒绝语义必须留在网关。
5. 不要用 `String.toLowerCase()` 直接当主键后就不再保留权威名：小写只用于匹配，展示与审计仍应用权威拼写。

---

## 8. 回归清单（修复方自测）

- [ ] 三种拼写 × 离线登录 × `list/add/edit/remove` 各一个端点
- [ ] 三种拼写 × 在线登录（游戏内在线、网页登录同名不同大小写）
- [ ] 非 OP 用户组权限：`Steve` / `steve` 各一遍
- [ ] `ak_` API-Key 与 adm 令牌：行为不变
- [ ] 修复前签发的 token：直接可用，不弹重登
- [ ] 权限库既有数据：升级后组权限仍生效
- [ ] 未注册玩家名：仍被拒绝
- [ ] 设备绑定 / 记住我 / IP 免登录 / SSO 票据：大小写变体可识别
- [ ] 并发与性能：100 次判权请求无全量玩家扫描（可加日志或计时断言）
- [ ] 其他 8 个 `@ApiPermission` 插件：随机端点抽测

---

## 9. 交付要求

1. 版本：`1.4.2`（或团队约定版本），`build` 产物可直接替换 `plugins/SOYSHTTPOverMC-1_12-1.4.1.jar`。
2. 提交信息中文，说明“玩家名大小写归一 + OP 离线判定修复”。
3. 变更说明中列出：受影响的类、是否有配置项、是否需要重登、是否改动数据结构。
4. 若采用了“旧键只读兼容”，在文档中写明迁移路径与回滚方式。

---

## 10. 附：MCERP 侧现状（请勿误判为责任方）

- MCERP 只在 controller 上声明 `@ApiPermission`（55 处），**不做判权**；
- 我们此前为修“菜单整片消失”加了一处临时绕过：

```java
// AuthServiceImpl.hasPermission
if (isOp(playerOf(credential))) return true;   // 大小写不敏感地比对 Bukkit.getOperators()
```

  它只影响 MCERP 自己的菜单/权限列表计算，**无法影响网关**；SOYS 修复后这段可保留（无害）或简化。
- 因此：**不要**通过放宽 MCERP 的 `@ApiPermission` 声明、或把端点改成 `@ApiPublic` 来“绕过”本缺陷——那会把默认拒绝语义破坏在业务侧。

---

## 11. 附带发现（低优先级，供参考）

1. `POST /api/auth/login` 只接受 `application/x-www-form-urlencoded`，JSON body 返回 `400 缺少必填参数: username`；若有文档/前端按 JSON 调用需同步修正。
2. 前端（MCERP）把 `errorCode[403]` 优先于后端 `msg` 展示，导致“无权访问: xxx（需要 yyy）”被覆盖成“当前操作没有权限”，排障成本高；建议前端改为“后端 msg 优先”。此条属 MCERP，不在本单修复范围。
