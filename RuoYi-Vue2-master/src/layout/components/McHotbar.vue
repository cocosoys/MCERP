<template>
  <div class="mc-hotbar-root" :class="{ 'is-collapsed': collapsed }">
    <!-- 中部上沿：向下收起 / 向上展开 -->
    <button
      class="mc-hotbar-toggle mc-pixel-corners"
      type="button"
      :title="collapsed ? '展开快捷栏' : '收起快捷栏'"
      @click="toggle"
    >
      <span class="mc-toggle-arrow">{{ collapsed ? '▲' : '▼' }}</span>
    </button>

    <div class="mc-hotbar" :class="{ collapsed }">
      <div class="mc-hotbar-shell">
        <div class="mc-hotbar-inner mc-pixel-corners">
          <div
            v-for="(item, i) in slots"
            :key="item.key"
            class="mc-hot-slot"
            :class="{ active: !item.empty && isActive(item), 'is-empty': item.empty }"
            :title="item.empty ? '' : item.title"
            @click="go(item)"
          >
            <div
              class="mc-hot-icon"
              :class="{ 'mc-pixel-corners is-white': !item.empty && isActive(item) }"
            >
              <mc-menu-icon
                v-if="!item.empty"
                :icon="item.icon"
                :title="item.title"
                :index="i"
                :size="44"
              />
              <span v-else class="mc-empty-slot-mark"></span>
            </div>
            <span class="mc-hot-label">{{ item.empty ? '' : item.title }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import path from 'path'
import { mapGetters } from 'vuex'
import McMenuIcon from './McMenuIcon'

const RECENT_KEY = 'mc-hotbar-recent'
const COLLAPSE_KEY = 'mc-hotbar-collapsed'
const SLOT_COUNT = 9
const RECENT_LIMIT = SLOT_COUNT - 1

/**
 * 底部快捷栏：9 格 = 1 个真实首页 + 最多 8 个最近访问 + 剩余空槽。
 *
 * - 最近访问按真实路由记录，只收录可解析到动态菜单的叶子页面；
 * - 空槽只保留格子轮廓，不写任何占位文案；
 * - 快捷栏中上部的小箭头负责收起/展开，不再响应空白点击；
 * - 折叠状态写入独立 localStorage key，不污染主题设置。
 */
export default {
  name: 'McHotbar',
  components: { McMenuIcon },
  data() {
    return {
      collapsed: false,
      recentPaths: [],
      routeIndex: []
    }
  },
  computed: {
    ...mapGetters(['sidebarRouters', 'permission_routes']),
    dynamicRoutes() {
      const list = (this.sidebarRouters && this.sidebarRouters.length)
        ? this.sidebarRouters
        : this.permission_routes
      return (list || []).filter(r => r && !r.hidden && r.path)
    },
    /** 首页图标同样取自路由 icon 字段，不再固定草方块材质 */
    homeIcon() {
      const routes = (this.$router && this.$router.options && this.$router.options.routes) || []
      let icon = ''
      const walk = nodes => {
        (nodes || []).forEach(node => {
          if (!node) return
          if (node.path === '/index' || node.path === 'index' || node.name === 'Index') {
            if (!icon && node.meta && node.meta.icon) icon = node.meta.icon
          }
          if (node.children && node.children.length) walk(node.children)
        })
      }
      walk(routes)
      return icon
    },
    slots() {
      const list = [{
        key: 'home',
        title: '首页',
        icon: this.homeIcon,
        path: '/index',
        empty: false
      }]
      this.recentPaths.forEach(p => {
        const hit = this.routeIndex.find(r => r.path === p)
        if (!hit) return
        list.push({
          key: 'recent:' + hit.path,
          title: hit.title,
          icon: hit.icon,
          path: hit.path,
          empty: false
        })
      })
      while (list.length < SLOT_COUNT) {
        list.push({ key: 'empty:' + list.length, empty: true })
      }
      return list.slice(0, SLOT_COUNT)
    }
  },
  watch: {
    '$route.path': {
      handler(val) {
        this.recordVisit(val)
      },
      immediate: true
    },
    dynamicRoutes: {
      handler() {
        this.buildRouteIndex()
      },
      immediate: true
    }
  },
  mounted() {
    this.collapsed = localStorage.getItem(COLLAPSE_KEY) === '1'
    this.loadRecent()
  },
  methods: {
    visibleChildren(node) {
      return ((node && node.children) || []).filter(c => c && !c.hidden)
    },
    resolvePath(base, routePath) {
      if (/^(https?:|mailto:|tel:)/.test(routePath || '')) return routePath
      return path.resolve(base || '/', routePath || '')
    },
    /** 展开动态菜单为「完整路径 → 叶子页面」索引 */
    buildRouteIndex() {
      const out = []
      const walk = (nodes, base) => {
        (nodes || []).forEach(node => {
          if (!node || node.hidden) return
          const full = this.resolvePath(base, node.path)
          const children = this.visibleChildren(node)
          if (children.length === 0) {
            out.push({
              path: full,
              title: (node.meta && node.meta.title) || node.name || full,
              icon: (node.meta && node.meta.icon) || ''
            })
          } else {
            walk(children, full)
          }
        })
      }
      walk(this.dynamicRoutes, '/')
      this.routeIndex = out
    },
    loadRecent() {
      try {
        const raw = JSON.parse(localStorage.getItem(RECENT_KEY) || '[]')
        this.recentPaths = Array.isArray(raw) ? raw.filter(p => typeof p === 'string') : []
      } catch (e) {
        this.recentPaths = []
      }
    },
    saveRecent() {
      localStorage.setItem(RECENT_KEY, JSON.stringify(this.recentPaths.slice(0, RECENT_LIMIT)))
    },
    recordVisit(routePath) {
      if (!routePath || routePath === '/index' || routePath === '/') return
      if (!this.routeIndex.length) this.buildRouteIndex()
      if (!this.routeIndex.some(r => r.path === routePath)) return
      const next = [routePath].concat(this.recentPaths.filter(p => p !== routePath))
      this.recentPaths = next.slice(0, RECENT_LIMIT)
      this.saveRecent()
    },
    isActive(item) {
      const cur = this.$route.path
      if (!item.path) return false
      if (item.path === '/index' || item.path === '/') return cur === '/index' || cur === '/'
      const base = item.path.replace(/\/$/, '')
      return cur === base || cur.indexOf(base + '/') === 0
    },
    routeExists(target) {
      try {
        const resolved = this.$router.resolve(target)
        return !!(resolved && resolved.resolved && resolved.resolved.matched && resolved.resolved.matched.length)
      } catch (e) {
        return false
      }
    },
    go(item) {
      if (!item || item.empty) return
      if (!this.routeExists(item.path)) {
        this.$message({
          message: `页面尚未接入：${item.path}`,
          type: 'warning',
          duration: 1600,
          customClass: 'mc-message'
        })
        return
      }
      this.$router.push(item.path).catch(() => {})
    },
    /** 空白区域不再触发收起；仅由中上部箭头切换 */
    toggle() {
      this.applyCollapsed(!this.collapsed)
    },
    applyCollapsed(value) {
      this.collapsed = value
      localStorage.setItem(COLLAPSE_KEY, value ? '1' : '0')
      // 等 CSS 过渡结束后再触发一次 resize，让 ECharts 按最终高度重算
      setTimeout(() => {
        window.dispatchEvent(new Event('resize'))
      }, 240)
    }
  }
}
</script>

<style lang="scss" scoped>
.mc-hotbar-root {
  position: relative;
  flex: 0 0 auto;
}

/* 中上部收起/展开小箭头 */
.mc-hotbar-toggle {
  position: absolute;
  left: 50%;
  top: -18px;
  z-index: 1201;
  width: 46px;
  height: 18px;
  padding: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #f0c062, #b97c21);
  border: 2px solid;
  border-color: #ffe9a8 #7d5210 #6b450d #f7d888;
  box-shadow:
    inset 0 1px 0 rgba(255, 250, 220, .45),
    inset 0 -2px 0 rgba(90, 56, 8, .30),
    0 2px 0 #120d08,
    0 4px 10px rgba(0, 0, 0, .38);
  transform: translateX(-50%);
  transition: filter .12s, transform .07s steps(2, end);

  &:hover { filter: brightness(1.08); }
  &:active { transform: translateX(-50%) translateY(1px); }
}
/* 收起后 root 高度归零，按钮改为距底部 12px，避免贴住窗口边缘被裁 */
.mc-hotbar-root.is-collapsed .mc-hotbar-toggle {
  top: auto;
  bottom: 12px;
}
.mc-toggle-arrow {
  font-size: 10px;
  font-weight: 900;
  line-height: 1;
  color: #3a2608;
  text-shadow: 0 1px 0 rgba(255, 236, 180, .45);
}

.mc-hotbar {
  flex: 0 0 auto;
  overflow: hidden;
  max-height: 150px;
  padding: 0 18px 15px;
  background: transparent;
  transition: max-height .22s ease, padding-bottom .22s ease;
}
.mc-hotbar.collapsed {
  max-height: 0;
  padding-bottom: 0;
}
.mc-hotbar-shell {
  overflow: hidden;
}
.mc-hotbar-inner {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  overflow-x: hidden;
  overflow-y: hidden;
  padding: 13px 24px 11px;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, rgba(255,235,190,.03), transparent 35%),
    linear-gradient(180deg, #2a221a, #201a13);
  border: 2px solid #4a3a28;
  box-shadow:
    inset 0 0 0 1px #140e08,
    inset 0 1px 0 rgba(235, 205, 150, .08),
    0 3px 0 #100c07,
    0 10px 24px rgba(0,0,0,.28);
  transition: transform .22s ease;
}
.mc-hotbar.collapsed .mc-hotbar-inner {
  transform: translateY(112%);
}

.mc-hot-slot {
  flex: 1 1 0;
  min-width: 0;
  max-width: 170px;
  padding: 0 2px;
  text-align: center;
  cursor: pointer;
  transition: transform .07s steps(2, end);

  &:hover { transform: translateY(-2px); }
  &:active { transform: translateY(1px); }
  &:hover .mc-hot-icon {
    border-color: rgba(214, 174, 96, .72);
    filter: brightness(1.08);
  }
}
.mc-hot-icon {
  position: relative;
  width: 68px;
  height: 64px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: center;
  background: transparent;
  border: 2px solid transparent;
  box-shadow: none;
  transition: border-color .12s, background .12s, box-shadow .12s, filter .12s;
}
.mc-hot-slot:hover .mc-hot-icon {
  background:
    radial-gradient(circle at 50% 38%, rgba(255,255,255,.055), transparent 58%),
    rgba(12, 9, 6, .24);
  box-shadow: inset 0 2px 5px rgba(0,0,0,.28);
}
.mc-hot-slot.active .mc-hot-icon {
  background:
    radial-gradient(circle at 50% 38%, rgba(255,255,255,.07), transparent 60%),
    rgba(12, 9, 6, .32);
}
.mc-hot-label {
  display: block;
  margin-top: 7px;
  font-size: 15px;
  font-weight: 900;
  letter-spacing: 1px;
  color: #c8b79b;
  text-shadow: 2px 2px 0 #000;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-height: 18px;
}
.mc-hot-slot.active .mc-hot-label { color: #fff3d4; }

/* 空槽：只保留格子轮廓，不写任何文案 */
.mc-hot-slot.is-empty {
  cursor: default;

  &:hover { transform: none; }
  &:hover .mc-hot-icon { background: none; box-shadow: none; border-color: rgba(214, 174, 96, .14); }
}
.mc-hot-slot.is-empty .mc-hot-icon {
  border: 1px dashed rgba(214, 174, 96, .16);
  box-shadow: inset 0 0 0 1px rgba(0, 0, 0, .22);
}
.mc-empty-slot-mark {
  width: 10px;
  height: 10px;
  background: rgba(0, 0, 0, .30);
  border: 1px solid rgba(214, 174, 96, .13);
  box-shadow: inset 0 0 0 1px rgba(0, 0, 0, .35);
}
</style>
