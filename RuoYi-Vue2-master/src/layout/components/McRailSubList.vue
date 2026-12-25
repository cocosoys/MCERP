<template>
  <ul class="mc-sub" :style="wrapStyle">
    <li v-for="row in rows" :key="row.key" class="mc-sub-node">
      <!-- 菜单页（或可提升的唯一子项）：大图标居中 + 文字在下，点击跳转 -->
      <app-link
        v-if="row.leaf"
        :to="targetOf(row.node, row.leaf)"
        class="mc-sub-item"
        :class="{ active: isActive(targetOf(row.node, row.leaf)) }"
        :title="titleOf(row.node, row.leaf)"
      >
        <mc-menu-icon
          :icon="iconOf(row.node, row.leaf)"
          :title="titleOf(row.node, row.leaf)"
          :index="row.index"
          :size="iconSize"
        />
        <span class="mc-sub-label" :style="labelStyle">{{ titleOf(row.node, row.leaf) }}</span>
      </app-link>

      <!-- 目录：同样的竖排样式，点击后在自身下方再展开一级 -->
      <div v-else class="mc-sub-group">
        <div
          class="mc-sub-item is-dir"
          :class="{ open: openKey === row.key }"
          :title="titleOf(row.node, null)"
          @click.stop="toggle(row.key)"
        >
          <mc-menu-icon
            :icon="iconOf(row.node, null)"
            :title="titleOf(row.node, null)"
            :index="row.index"
            :size="iconSize"
          />
          <span class="mc-sub-label" :style="labelStyle">{{ titleOf(row.node, null) }}</span>
        </div>

        <mc-rail-sub-list
          v-if="openKey === row.key"
          :nodes="visibleChildren(row.node)"
          :base-path="resolvePath(row.node.path)"
          :depth="depth + 1"
        />
      </div>
    </li>
  </ul>
</template>

<script>
import path from 'path'
import AppLink from './Sidebar/Link'
import McMenuIcon from './McMenuIcon'

/**
 * 侧栏二级及以下菜单：递归自渲染。
 *
 * 视觉：每层都是「图标居中 + 文字在下」的竖排，尺寸按层级递减；
 * 层级靠三样东西表达 —— 缩进、图标/文字大小、左侧 2px 彩虹竖线。
 * 竖线绑在每层的容器上（border-left），因此会自然贯穿该层全部子项，
 * 与 VSCode indent-rainbow 的观感一致。
 */
const DEPTH_COLORS = ['#FAC775', '#5DCAA5', '#85B7EB', '#AFA9EC', '#F0997B', '#ED93B1']
const MAX_INDENT_DEPTH = 3

export default {
  name: 'McRailSubList',
  components: { AppLink, McMenuIcon },
  props: {
    nodes: { type: Array, default: () => [] },
    basePath: { type: String, default: '' },
    depth: { type: Number, default: 1 }
  },
  data() {
    return { openKey: '' }
  },
  computed: {
    /** 缩进：每层 6px margin + 2px 竖线 = 8px；第 4 层起封顶，把宽度留给文字 */
    wrapStyle() {
      return {
        borderLeft: '2px solid ' + this.depthColor(this.depth),
        marginLeft: (this.depth <= MAX_INDENT_DEPTH ? 6 : 0) + 'px',
        paddingLeft: '2px'
      }
    },
    /** 图标：一级 24px（主槽位的一半），二级 14px，三级起 10px 封顶 */
    iconSize() {
      if (this.depth <= 1) return 24
      if (this.depth === 2) return 14
      return 10
    },
    labelStyle() {
      return { fontSize: this.depth <= 1 ? '11px' : '10px' }
    },
    /**
     * 本层要渲染的行：每行带 node / 提升出的 leaf / key。
     * 目录（alwaysShow=true）但没有任何可见子级 → 直接隐藏，不渲染成点不动的空目录。
     */
    rows() {
      const out = []
      this.nodes.forEach((node, i) => {
        if (!node || node.hidden) return
        const leaf = this.leafOf(node)
        if (!leaf && this.visibleChildren(node).length === 0) return
        out.push({ node, leaf, key: this.keyOf(node, i), index: i })
      })
      return out
    }
  },
  methods: {
    depthColor(depth) {
      return DEPTH_COLORS[(Math.max(1, depth) - 1) % DEPTH_COLORS.length]
    },
    keyOf(node, index) {
      return `${this.depth}:${(node && node.path) || ''}:${index}`
    },
    visibleChildren(node) {
      return ((node && node.children) || []).filter(c => c && !c.hidden)
    },
    /**
     * 与 SidebarItem.hasOneShowingChild 同构的判定，返回"要跳转的菜单节点"，null 表示这是目录。
     *
     * 关键一行是 `node.alwaysShow`：后端把 menu_type='M' 映射成 alwaysShow=true
     * （MenuRouteServiceImpl 的 routeFromMenu / menuRoute 两个出口都显式这么设），
     * 这正是 RuoYi 原生 `!item.alwaysShow` 的目录保护。缺了它，只有一个子级的目录
     * 会被"唯一子项提升"吃掉整整一层，还会跳到错误地址。
     */
    leafOf(node) {
      if (!node) return null
      if (node.alwaysShow) return null
      const children = this.visibleChildren(node)
      if (children.length === 0) return node
      if (children.length === 1
        && !children[0].alwaysShow
        && this.visibleChildren(children[0]).length === 0) {
        return children[0]
      }
      return null
    },
    titleOf(node, leaf) {
      const n = leaf || node
      if (!n) return ''
      return (n.meta && n.meta.title) || n.name || ''
    },
    iconOf(node, leaf) {
      const l = leaf || node
      return (l && l.meta && l.meta.icon) || (node && node.meta && node.meta.icon) || ''
    },
    resolvePath(routePath) {
      if (!routePath) return this.basePath
      if (/^(https?:|mailto:|tel:)/.test(routePath)) return routePath
      return path.resolve(this.basePath || '/', routePath)
    },
    /**
     * 目标路由：basePath 只叠加自己那一段，与 SidebarItem 递归传 base-path 的做法一致。
     * 旧写法 path.resolve(parent.path, leaf.path) 把相对段当基准解析，得到的是绝对路径，
     * 再交给 resolvePath 时 basePath 被整体丢弃 —— /config/config 就是这么来的。
     */
    targetOf(parent, leaf) {
      const base = this.resolvePath(parent.path)
      if (leaf === parent) return base
      const leafPath = (leaf && leaf.path) || ''
      if (/^(https?:|mailto:|tel:)/.test(leafPath)) return leafPath
      return path.resolve(base, leafPath)
    },
    isActive(target) {
      const cur = this.$route.path
      const t = String(target || '').replace(/\/$/, '')
      if (!t || /^(https?:|mailto:|tel:)/.test(t)) return false
      return cur === t || cur.indexOf(t + '/') === 0
    },
    toggle(key) {
      this.openKey = this.openKey === key ? '' : key
    }
  }
}
</script>

<style lang="scss" scoped>
.mc-sub {
  list-style: none;
  margin: 0;
  padding: 0;
  box-sizing: border-box;
  animation: mc-sub-in .16s ease both;
}
@keyframes mc-sub-in {
  from { opacity: 0; }
  to { opacity: 1; }
}

.mc-sub-node {
  margin: 0;
  padding: 0;
}

/* 子项：竖排居中，尺寸由父级传入的 depth 推导 */
.mc-sub-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-start;
  width: 100%;
  box-sizing: border-box;
  margin: 0 0 2px;
  padding: 5px 2px 4px;
  text-align: center;
  text-decoration: none;
  color: #b8a68c;
  border: 1px solid transparent;
  cursor: pointer;
  transition: background .12s ease, color .12s ease, border-color .12s ease;

  &:hover {
    background: #3a2d1c;
    color: #f6d071;
    border-color: #56411f;
  }
  &.active {
    background: rgba(148, 101, 38, .36);
    color: #fff0c4;
    border-color: #8a5e16;
  }
  &.active ::v-deep .mc-menu-svg {
    color: #fff6dd;
    filter: drop-shadow(0 0 5px rgba(255, 226, 160, .40));
  }
  &.is-dir::after {
    content: '';
    position: absolute;
    top: 6px;
    right: 4px;
    width: 0;
    height: 0;
    border-left: 3px solid transparent;
    border-right: 3px solid transparent;
    border-top: 4px solid rgba(214, 184, 116, .45);
    transition: transform .16s ease;
  }
  &.is-dir.open::after {
    transform: rotate(180deg);
    border-top-color: #f4cd72;
  }
}

.mc-sub-group {
  position: relative;
}
.mc-sub-group > .mc-sub-item {
  position: relative;
}

.mc-sub-label {
  display: block;
  width: 100%;
  margin-top: 3px;
  font-weight: 800;
  letter-spacing: .2px;
  line-height: 1.15;
  color: inherit;
  text-align: center;
  text-shadow: 1px 1px 0 #000;
  overflow: hidden;
  white-space: normal;
  word-break: break-word;
  max-height: 2.3em;
}
</style>
