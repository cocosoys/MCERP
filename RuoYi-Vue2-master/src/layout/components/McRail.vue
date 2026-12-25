<template>
  <nav class="mc-rail">
    <div v-for="group in groups" :key="group.key" class="mc-rail-group-wrap">
      <div
        v-for="item in group.slots"
        :key="item.key"
        class="mc-rail-entry"
        :class="{ active: isActive(item), open: openKey === item.key }"
      >
        <!-- 槽位主体：48px 大图标 + 文字，点击目录时展开/收起 -->
        <div
          class="mc-rail-cap mc-pixel-corners"
          :class="{ 'is-gold': isActive(item) }"
          @click.stop="onClick(item)"
        >
          <mc-menu-icon
            :icon="item.icon"
            :title="item.title"
            :index="item.index"
            :size="48"
          />
          <span class="mc-rail-label" :title="item.title">{{ railLabel(item.title) }}</span>
        </div>

        <!-- 目录：在槽位正下方内联展开，层级用彩虹缩进递归表达 -->
        <div
          v-if="item.isDir && item.children.length && openKey === item.key"
          class="mc-rail-children"
        >
          <mc-rail-sub-list :nodes="item.children" :base-path="item.basePath" :depth="1" />
        </div>
      </div>
    </div>
  </nav>
</template>

<script>
import path from 'path'
import { mapGetters } from 'vuex'
import McMenuIcon from './McMenuIcon'
import McRailSubList from './McRailSubList'

/**
 * MC 左侧导航：直接消费真实动态路由。
 *
 * 结构规则（与 ERP 菜单层级一致）：
 * 1. 模块下存在带子级的 M 目录 → 每个目录占一个槽位，模块名作为不可点击的分组标题；
 * 2. 模块下只有叶子菜单 → 模块自身作为一级目录槽位，叶子在槽位下方内联展开；
 * 3. 模块只有一个叶子 → 槽位直接跳该叶子，不展开。
 * 任何演示用的固定文案/图标都不再参与渲染。
 *
 * 交互：点击目录 → 槽位下方展开二级列表（手风琴，同时只展开一个）；
 * 再次点击收起。不再有右侧飞出面板。
 */
export default {
  name: 'McRail',
  components: { McMenuIcon, McRailSubList },
  data() {
    return { openKey: '' }
  },
  computed: {
    ...mapGetters(['sidebarRouters', 'permission_routes']),
    dynamicRoutes() {
      const list = (this.sidebarRouters && this.sidebarRouters.length)
        ? this.sidebarRouters
        : this.permission_routes
      return (list || []).filter(r => r && !r.hidden && r.path)
    },
    groups() {
      return this.dynamicRoutes
        .map((m, mi) => this.buildGroup(m, mi))
        .filter(g => g && g.slots.length)
    }
  },
  watch: {
    $route() {
      this.syncOpenWithRoute()
    }
  },
  mounted() {
    this.syncOpenWithRoute()
  },
  methods: {
    visibleChildren(node) {
      return ((node && node.children) || []).filter(c => c && !c.hidden)
    },
    resolvePath(base, routePath) {
      if (/^(https?:|mailto:|tel:)/.test(routePath || '')) return routePath
      return path.resolve(base || '/', routePath || '')
    },
    titleOf(node, fallback) {
      return (node && node.meta && node.meta.title) || (node && node.name) || fallback || ''
    },
    /**
     * 生成一个模块分组：模块自身就是一级槽位，全部可见子级在下方递归展开。
     *
     * 历史坑：旧实现只要模块下存在「任意一个」带子级的子级，就整块走「按目录拆槽位」分支，
     * 同级的叶子菜单会被整体丢弃（系统管理只剩日志管理就是这么来的）。
     * 现在统一成「模块 = 槽位」，叶子与 M 目录平权，层级与 RuoYi 原生一致。
     */
    buildGroup(module, mi) {
      if (!module) return null
      const modulePath = this.resolvePath('/', module.path)
      const moduleTitle = this.titleOf(module, module.path)
      const moduleIcon = (module.meta && module.meta.icon) || ''
      const children = this.visibleChildren(module)

      // 模块只有一个子级、且该子级本身是菜单页（alwaysShow=false）→ 槽位直接跳转
      const onlyChild = children.length === 1 ? children[0] : null
      const onlyLeaf = onlyChild
        && !onlyChild.alwaysShow
        && this.visibleChildren(onlyChild).length === 0
        ? onlyChild
        : null

      return {
        key: `group:${modulePath}:${mi}`,
        moduleTitle: '',
        slots: [{
          key: `module:${modulePath}:${mi}`,
          index: mi,
          title: moduleTitle,
          icon: moduleIcon,
          basePath: modulePath,
          children,
          isDir: children.length > 0 && !onlyLeaf,
          directPath: onlyLeaf ? this.resolvePath(modulePath, onlyLeaf.path) : ''
        }]
      }
    },
    /** 槽位标签：使用真实菜单标题；过长由样式按两行裁切，不再硬截 6 字 */
    railLabel(title) {
      return String(title || '').trim()
    },
    routeExists(target) {
      try {
        const resolved = this.$router.resolve(target)
        return !!(resolved && resolved.resolved && resolved.resolved.matched && resolved.resolved.matched.length)
      } catch (e) {
        return false
      }
    },
    goPath(target) {
      if (!target) return
      if (/^https?:/.test(target)) {
        window.open(target, '_blank')
        return
      }
      if (!this.routeExists(target)) {
        this.$message({
          message: `页面尚未接入：${target}`,
          type: 'warning',
          duration: 1800,
          customClass: 'mc-message'
        })
        return
      }
      this.$router.push(target).catch(() => {})
    },
    isActive(item) {
      const cur = this.$route.path
      const base = String(item.basePath || '').replace(/\/$/, '')
      if (!base) return false
      if (base === '/') return cur === '/'
      return cur === base || cur.indexOf(base + '/') === 0
    },
    /** 首屏或路由变化时，自动展开当前路由所属目录（仅在无展开项时生效，不打断用户手动操作） */
    syncOpenWithRoute() {
      if (this.openKey) return
      const slots = []
      this.groups.forEach(g => g.slots.forEach(s => slots.push(s)))
      const hit = slots.filter(s => s.isDir && s.children.length && this.isActive(s))[0]
      if (hit) this.openKey = hit.key
    },
    onClick(item) {
      // 目录：优先展开/收起（手风琴）
      if (item.isDir && item.children.length) {
        this.openKey = this.openKey === item.key ? '' : item.key
        return
      }
      if (item.directPath) {
        this.goPath(item.directPath)
        return
      }
      this.goPath(item.basePath)
    }
  }
}
</script>

<style lang="scss" scoped>
.mc-rail {
  display: block;
  width: 100%;
  box-sizing: border-box;
  align-self: stretch;
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 12px 10px 14px;
  /* 左栏保持纯净：隐藏竖向滚动条（避免占用宽度挤压槽位），滚轮/触控板仍可滚动 */
  scrollbar-width: none;
  -ms-overflow-style: none;

  &::-webkit-scrollbar {
    width: 0;
    height: 0;
    display: none;
  }
}

/* 模块分组容器：模块名直接作为槽位标签，不再有独立的分组标题 */
.mc-rail-group-wrap {
  margin-bottom: 2px;
}

/* 槽位容器：只负责纵向排布「主体 + 内联子列表」 */
.mc-rail-entry {
  position: relative;
  width: 100%;
  box-sizing: border-box;
  margin: 0 auto 12px;
}

/* 槽位主体：保留原岩板按钮外观 */
.mc-rail-cap {
  position: relative;
  width: 100%;
  box-sizing: border-box;
  padding: 11px 2px 9px;
  text-align: center;
  cursor: pointer;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #382d21, #281f17);
  border: 2px solid;
  border-color: #665137 #171009 #100b06 #665137;
  box-shadow:
    inset 0 1px 0 rgba(255, 226, 170, .10),
    inset 0 -3px 0 rgba(0, 0, 0, .18),
    0 2px 0 rgba(0, 0, 0, .45);
  transition: transform .07s steps(2, end), border-color .12s ease, filter .12s ease, box-shadow .12s ease;

  &:hover {
    border-color: #9a7838;
    filter: brightness(1.08);
    transform: translateY(-1px);

    ::v-deep img { animation: mc-icon-bob .55s steps(3, end) infinite; }
  }
  &:active { transform: translateY(2px); }
}

.mc-rail-entry.active > .mc-rail-cap {
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #946526, #5d3d13);
  border-color: #f4cd72 #8a5e16 #6e4710 #f4cd72;
  box-shadow:
    inset 0 1px 0 rgba(255, 235, 174, .34),
    inset 0 -4px 0 rgba(74, 43, 7, .34),
    inset 0 0 0 1px rgba(255, 220, 140, .18),
    0 0 13px rgba(231, 182, 76, .28),
    0 3px 0 rgba(0, 0, 0, .5);
}
.mc-rail-entry.open > .mc-rail-cap {
  border-color: #b58c40 #6a4a13 #523808 #b58c40;
}

.mc-rail-label {
  display: block;
  margin-top: 7px;
  min-height: 28px;
  max-height: 28px;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: .3px;
  color: #d9c9ad;
  line-height: 1.15;
  text-shadow: 2px 2px 0 #000;
  overflow: hidden;
  white-space: normal;
  word-break: break-word;
}
.mc-rail-entry.active .mc-rail-label { color: #fff0c4; }
.mc-rail-entry.active > .mc-rail-cap ::v-deep .mc-menu-svg {
  color: #fff6dd;
  filter: drop-shadow(0 0 7px rgba(255, 226, 160, .45));
}
.mc-rail-entry.active > .mc-rail-cap ::v-deep .mc-menu-emoji {
  filter: drop-shadow(0 0 6px rgba(255, 226, 160, .40));
}

/* 内联展开区：紧贴槽位下方，展开时快速淡入下移 */
.mc-rail-children {
  margin: 5px 0 0;
  padding: 4px 0 2px;
  border-top: 2px solid #43341f;
  background-image: linear-gradient(180deg, rgba(0, 0, 0, .22), rgba(0, 0, 0, .06));
  animation: mc-children-in .16s ease both;
}
@keyframes mc-children-in {
  from { opacity: 0; transform: translateY(-4px); }
  to { opacity: 1; transform: none; }
}
</style>
