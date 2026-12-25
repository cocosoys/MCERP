/**
 * 插件自带图标解析（icons/manifest.json 契约）。
 *
 * <p>契约：插件在自己的静态根（/web/plugins/&lt;pluginId&gt;/）发布 icons/manifest.json：
 * <pre>{ "version": 1, "icons": { "pack": "icons/light_blue_bundle.png" } }</pre>
 * 菜单 icon 写 "img:pack" 表示取本插件 manifest 中的 pack；也可直接写同源图片绝对路径。
 * 解析失败或超时一律保留原值，由 SvgIcon 退化为 form 图标，不阻断登录与菜单渲染。</p>
 *
 * @author cocosoys
 */

const IMAGE_ICON_PREFIX = 'img:'
const MANIFEST_TIMEOUT = 3000
const MANIFEST_DIR = 'icons/manifest.json'

/** pluginId 缓存：Promise&lt;icons|null&gt; */
const manifestCache = new Map()
/** 已解析完成的 manifest：pluginId -> icons|null */
const resolvedManifests = new Map()

/**
 * 从 wujie:/iframe: 组件地址中提取插件 id。
 * @param {String} url 组件地址（如 wujie:/web/plugins/SOYSGiftLoft/soysgiftlofterp/pack）
 * @returns {String} 插件 id，未命中返回空串
 */
export function pluginIdFromUrl(url) {
  const m = String(url || '').match(/\/web\/plugins\/([^/]+)/)
  return m ? m[1] : ''
}

/**
 * 是否为 manifest 逻辑图标（img:key）。
 * @param {String} icon 菜单 icon 原值
 * @returns {Boolean}
 */
export function isManifestIcon(icon) {
  return typeof icon === 'string' && icon.indexOf(IMAGE_ICON_PREFIX) === 0
}

function sanitizeRelative(path) {
  const p = String(path || '').trim().replace(/\\/g, '/').replace(/^\.?\//, '')
  if (!p || p.indexOf('..') !== -1) {
    return ''
  }
  return p
}

function normalizeIconUrl(pluginId, value) {
  const p = String(value || '').trim()
  if (!p) {
    return ''
  }
  if (p.charAt(0) === '/') {
    return p.indexOf('/web/plugins/') === 0 ? p : ''
  }
  const rel = sanitizeRelative(p)
  return rel ? `/web/plugins/${pluginId}/${rel}` : ''
}

function fetchManifest(pluginId) {
  if (manifestCache.has(pluginId)) {
    return manifestCache.get(pluginId)
  }
  const url = `/web/plugins/${pluginId}/${MANIFEST_DIR}`
  const promise = new Promise(resolve => {
    if (typeof fetch !== 'function') {
      resolve(null)
      return
    }
    let timer = null
    let controller = null
    try {
      if (typeof AbortController === 'function') {
        controller = new AbortController()
      }
      timer = setTimeout(() => {
        if (controller) {
          controller.abort()
        }
      }, MANIFEST_TIMEOUT)
      fetch(url, {
        credentials: 'same-origin',
        cache: 'force-cache',
        signal: controller ? controller.signal : undefined
      })
        .then(res => (res.ok ? res.json() : null))
        .then(json => {
          const icons = json && json.icons
          resolve(icons && typeof icons === 'object' ? icons : null)
        })
        .catch(() => resolve(null))
        .then(() => {
          if (timer) {
            clearTimeout(timer)
          }
        })
    } catch (e) {
      if (timer) {
        clearTimeout(timer)
      }
      resolve(null)
    }
  })
  manifestCache.set(pluginId, promise)
  return promise
}

async function ensureManifest(pluginId) {
  if (resolvedManifests.has(pluginId)) {
    return resolvedManifests.get(pluginId)
  }
  const icons = await fetchManifest(pluginId)
  resolvedManifests.set(pluginId, icons || null)
  return resolvedManifests.get(pluginId)
}

function hasManifestIcon(node) {
  if (!node) {
    return false
  }
  if (node.meta && isManifestIcon(node.meta.icon)) {
    return true
  }
  return (node.children || []).some(hasManifestIcon)
}

function collectPluginIds(routes, out) {
  (routes || []).forEach(node => {
    if (!node) {
      return
    }
    // 只为真正使用 img: 图标的子树拉取 manifest，避免每次登录向所有插件发请求
    if (hasManifestIcon(node)) {
      const owner = pluginIdFromUrl(node.component) ||
        pluginIdFromUrl(node.meta && node.meta.link) ||
        subtreeOwner(node)
      if (owner && out.indexOf(owner) === -1) {
        out.push(owner)
      }
    }
    collectPluginIds(node.children, out)
  })
  return out
}

/**
 * 计算节点所属插件：优先自身 wujie/iframe 组件，其次子树内唯一插件。
 * @param {Object} node 路由节点
 * @returns {String} 插件 id
 */
function subtreeOwner(node) {
  const own = pluginIdFromUrl(node && node.component) || pluginIdFromUrl(node && node.meta && node.meta.link)
  if (own) {
    return own
  }
  const owners = []
  ;((node && node.children) || []).forEach(child => {
    const o = subtreeOwner(child)
    if (o && owners.indexOf(o) === -1) {
      owners.push(o)
    }
  })
  return owners.length === 1 ? owners[0] : ''
}

/**
 * 解析单个节点或节点数组（就地改写 meta.icon）。
 * @param {Object|Array} nodeOrList 路由节点或节点数组
 * @param {String} inheritedOwner 继承的插件 id
 */
function resolveNode(nodeOrList, inheritedOwner) {
  if (Array.isArray(nodeOrList)) {
    nodeOrList.forEach(item => resolveNode(item, inheritedOwner))
    return
  }
  const node = nodeOrList
  if (!node) {
    return
  }
  const own = pluginIdFromUrl(node.component) || pluginIdFromUrl(node.meta && node.meta.link)
  const owner = own || inheritedOwner || subtreeOwner(node)
  const meta = node.meta
  if (meta && isManifestIcon(meta.icon) && owner) {
    const key = meta.icon.slice(IMAGE_ICON_PREFIX.length).trim()
    const icons = resolvedManifests.get(owner)
    const url = icons && key ? normalizeIconUrl(owner, icons[key]) : ''
    if (url) {
      meta.icon = url
    }
  }
  resolveNode(node.children, owner)
}

/**
 * 登录后解析菜单里的 img: 图标（就地改写 meta.icon）。
 * @param {Array} routes getRouters 返回的原始路由数组
 * @returns {Promise<Array>} 原数组（失败时原样返回）
 */
export async function resolveMenuIcons(routes) {
  try {
    if (!routes || !routes.length) {
      return routes
    }
    const ids = collectPluginIds(routes, [])
    await Promise.all(ids.map(id => ensureManifest(id).catch(() => null)))
    resolveNode(routes, null)
  } catch (e) {
    // 图标解析失败不影响登录与菜单渲染
  }
  return routes
}
