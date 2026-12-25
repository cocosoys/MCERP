/**
 * MC 图标统一解析。
 *
 * 优先级（严格尊重后端下发的 icon 字段）：
 * 1. 图片地址 / img:manifest 逻辑名：交给图片或宿主 SvgIcon 处理；
 * 2. emoji：原样渲染；
 * 3. 宿主已注册的 SVG 图标名：原样渲染 svg-icon；
 * 4. icon 为空或确实无法识别时，才按标题语义回退 MC 材质，避免空白。
 *
 * 所有兜底贴图来自 Minecraft 资源包 textures/item 与 textures/block，
 * 经 webpack 打包，不依赖运行时外部路径。
 */

const cache = {}

/** 加载 assets/mc/items 下的贴图（webpack 会把该目录纳入上下文） */
export function mcAsset(name) {
  if (!name) return ''
  if (cache[name]) return cache[name]
  try {
    // eslint-disable-next-line global-require
    cache[name] = require('@/assets/mc/items/' + name)
  } catch (e) {
    cache[name] = ''
  }
  return cache[name]
}

/** 是否为可直接渲染的图片地址 */
export function isImageUrl(icon) {
  if (!icon || typeof icon !== 'string') return false
  if (icon.indexOf('img:') === 0) return false
  return /^(https?:)?\/\//.test(icon) ||
    icon.indexOf('/web/plugins/') === 0 ||
    icon.indexOf('data:image/') === 0 ||
    /\.(png|jpe?g|gif|svg|webp)(\?.*)?$/i.test(icon)
}

/** 宿主 assets/icons/svg 中真实存在的图标名集合 */
let svgNameSet = null
function svgNames() {
  if (svgNameSet) return svgNameSet
  svgNameSet = {}
  try {
    const ctx = require.context('../icons/svg', false, /\.svg$/)
    ctx.keys().forEach(key => {
      const name = key.replace(/^\.\//, '').replace(/\.svg$/, '')
      svgNameSet[name] = true
    })
  } catch (e) {
    svgNameSet = {}
  }
  return svgNameSet
}

/** 是否为宿主已注册的 SVG 图标名（菜单 icon 字段最常见的形式） */
export function isSvgIconName(icon) {
  if (!icon || typeof icon !== 'string') return false
  if (icon.indexOf('img:') === 0) return false
  return !!svgNames()[icon]
}

/** 是否为单个 emoji（模块 icon 允许 emoji） */
export function isEmojiIcon(icon) {
  if (!icon || typeof icon !== 'string') return false
  if (icon.indexOf('img:') === 0 || isImageUrl(icon) || isSvgIconName(icon)) return false
  const cp = icon.codePointAt(0)
  if (!cp) return false
  return (cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF)
}

/** 标题关键词 → 物品贴图（顺序即优先级） */
const TITLE_RULES = [
  { re: /(首页|总览|工作台|仪表盘|dashboard|index|home)/i, icon: 'diamond.png' },
  { re: /(用户|玩家|会员|客户|队伍|团队|team|user|member|customer)/i, icon: 'emerald.png' },
  { re: /(角色|权限|菜单|role|permission|menu)/i, icon: 'writable_book.png' },
  { re: /(商品|物品|订单|商店|商城|礼品|礼物|月卡|支付|充值|销售|售卖|订单|loft|gift|pay|shop|order|mall|product)/i, icon: 'gold_ingot.png' },
  { re: /(财务|营收|账单|退款|发票|finance|bill|refund)/i, icon: 'gold_block.png' },
  { re: /(战利品|掉落|库存|背包|仓库|loot|item|inventory|store|warehouse)/i, icon: 'barrel_side.png' },
  { re: /(生产|合成|制作|craft|produce)/i, icon: 'crafting_table_front.png' },
  { re: /(采购|进货|漏斗|purchase|procure)/i, icon: 'hopper.png' },
  { re: /(数据|统计|报表|图表|分析|chart|report|stat|analytic)/i, icon: 'map.png' },
  { re: /(日志|记录|审计|log|record|audit)/i, icon: 'book.png' },
  { re: /(监控|在线|服务器|性能|monitor|server|tps)/i, icon: 'observer_front.png' },
  { re: /(告警|异常|红石|风险|alert|alarm|risk)/i, icon: 'redstone_block.png' },
  { re: /(公告|消息|通知|新闻|notice|message|news)/i, icon: 'paper.png' },
  { re: /(附魔|配置|设置|系统|参数|config|setting|system)/i, icon: 'command_block_front.png' },
  { re: /(经验|等级|升级|exp|level)/i, icon: 'experience_bottle.png' },
  { re: /(链接|代理|隧道|http|proxy|wujie|link)/i, icon: 'map.png' },
  { re: /(剑|武器|战斗)/i, icon: 'diamond_sword.png' },
  { re: /(弓|射击)/i, icon: 'bow.png' }
]

/** RuoYi 内置 svg 图标名兜底 */
const ICON_NAME_RULES = [
  { re: /^(system|tool|skill|build|guide)$/i, icon: 'command_block_front.png' },
  { re: /^(user|peoples|people)$/i, icon: 'emerald.png' },
  { re: /^(log|documentation|form|list)$/i, icon: 'book.png' },
  { re: /^(monitor|server|cpu|chart)$/i, icon: 'observer_front.png' },
  { re: /^(money|gold|pay|shopping|money)$/i, icon: 'gold_ingot.png' },
  { re: /^(tree|tree-table|nested)$/i, icon: 'bookshelf.png' },
  { re: /^(edit|edit-form|documentation)$/i, icon: 'writable_book.png' },
  { re: /^(message|notice|bell)$/i, icon: 'paper.png' },
  { re: /^(dashboard|home|index)$/i, icon: 'diamond.png' }
]

/** 无命中时的循环兜底池 */
const FALLBACK_POOL = [
  'diamond.png', 'emerald.png', 'redstone_block.png', 'gold_ingot.png',
  'enchanted_book.png', 'barrel_side.png', 'crafting_table_front.png',
  'experience_bottle.png', 'map.png', 'observer_front.png'
]

/** 菜单短名规则：把真实模块名压缩成设计稿中的 2~4 字槽位标签（顺序即优先级） */
const SHORT_RULES = [
  // 专用业务名需排在 home/index 等通用词之前（iHomePages 含 Home 子串）
  [/ihome|homepages?|主页/i, '主页'],
  [/soyshttp|代理|隧道|proxy|tunnel|http|wujie/i, '代理'],
  [/首页|总览|工作台|仪表盘|dashboard|home|index/i, '总览'],
  [/队伍|团队|team|member/i, '队伍'],
  [/战利品|掉落|loot/i, '战利品'],
  [/月卡|礼品|礼物|gift|loft|card/i, '月卡'],
  [/自定义面板|面板|panel/i, '面板'],
  [/用户|玩家|会员|客户|customer|user/i, '用户'],
  [/角色|role/i, '角色'],
  [/权限|permission/i, '权限'],
  [/菜单|menu/i, '菜单'],
  [/商品|物品|产品|goods|product|item/i, '商品'],
  [/订单|商店|商城|销售|售卖|order|shop|mall|pay|支付|充值/i, '订单'],
  [/财务|营收|账单|退款|发票|finance|bill|refund/i, '财务'],
  [/库存|仓库|背包|仓储|inventory|store|warehouse/i, '库存'],
  [/生产|合成|制作|craft|produce/i, '生产'],
  [/采购|进货|漏斗|purchase|procure/i, '采购'],
  [/数据|统计|报表|图表|分析|chart|report|stat|analytic/i, '数据'],
  [/日志|记录|审计|log|record|audit/i, '日志'],
  [/监控|在线|服务器|性能|monitor|server|tps/i, '监控'],
  [/告警|异常|风险|alert|alarm|risk/i, '告警'],
  [/公告|消息|通知|新闻|notice|message|news/i, '消息'],
  [/附魔|配置|设置|系统|参数|config|setting|system/i, '设置'],
  [/经验|等级|升级|exp|level/i, '等级'],
  [/剑|武器|战斗|sword/i, '武器'],
  [/弓|射击|bow/i, '弓']
]

/**
 * 生成图标槽短标签：优先业务关键词（2~3 字），否则去“管理/配置”等后缀后截断；
 * 英文驼峰名取首个词。保证长模块名（如 SOYSHTTPOverMC）不会撑破槽位。
 */
export function shortMenuTitle(title, icon) {
  const titleText = String(title || '')
  // 第一轮只看标题：避免 dashboard/home 等通用图标名把 iHomePages 这类
  // 已有明确业务含义的模块误判成“总览/首页”。
  for (const [re, name] of SHORT_RULES) {
    if (re.test(titleText)) return name
  }
  // 第二轮再用图标名兜底（标题为无意义英文/编号时）
  const iconText = String(icon || '')
  if (iconText) {
    for (const [re, name] of SHORT_RULES) {
      if (re.test(iconText)) return name
    }
  }
  let s = titleText
    .replace(/ERP$/i, '')
    .replace(/(管理系统|管理|配置|设置|列表|中心|模块|系统)$/, '')
    .trim()
  if (/[一-龥]/.test(s)) {
    return s.length > 4 ? s.slice(0, 4) : (s || String(title || '').slice(0, 4))
  }
  const words = s.replace(/([a-z0-9])([A-Z])/g, '$1 $2').split(/[\s_\-/]+/).filter(Boolean)
  if (words.length) return words[0].slice(0, 6)
  return s.slice(0, 6)
}

/**
 * 解析菜单/快捷入口的 MC 材质回退图标。
 * 仅在 icon 不是图片、不是 emoji、也不是宿主 SVG 图标时调用；
 * 有效 icon 一律返回空串，由调用方用 svg-icon / emoji / img 原样渲染。
 *
 * @param {Object} opts
 * @param {String} opts.icon 路由 meta.icon（可能是 svg 名、图片 URL、img:key、emoji）
 * @param {String} opts.title 路由标题
 * @param {Number} [opts.index] 同级序号，用于兜底轮转
 * @returns {String} 可直接用于 <img :src> 的地址；空串表示交给 svg/emoji
 */
export function resolveMcIcon({ icon, title, index = 0 } = {}) {
  if (isImageUrl(icon) || isEmojiIcon(icon) || isSvgIconName(icon)) {
    return ''
  }
  const text = `${title || ''} ${icon || ''}`
  for (const rule of TITLE_RULES) {
    if (rule.re.test(text)) return mcAsset(rule.icon)
  }
  if (icon && typeof icon === 'string' && icon.indexOf('img:') !== 0) {
    for (const rule of ICON_NAME_RULES) {
      if (rule.re.test(icon)) return mcAsset(rule.icon)
    }
  }
  return mcAsset(FALLBACK_POOL[Math.abs(index) % FALLBACK_POOL.length])
}
