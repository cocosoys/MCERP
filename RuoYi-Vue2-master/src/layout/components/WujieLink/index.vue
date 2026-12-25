<template>
  <wujie-vue
    ref="wujie"
    :name="wujieName"
    :url="wujieUrl"
    :sync="false"
    :alive="true"
    :props="wujieProps"
    :plugins="wujiePlugins"
    width="100%"
    height="100%"
  />
</template>

<script>
import { bus as wujieBus } from 'wujie'

/**
 * 无界微前端子应用容器（替代 InnerLink iframe）。
 *
 * 菜单 component 形如 "wujie:/web/plugins/<id>/<path>"：
 * - name = 插件 id（保活键，同插件多菜单复用同一份子应用实例）
 * - url  = 子应用完整 URL（由后端 pageRoot 拼好）
 * - sync = false：关闭子应用路由同步到主应用 URL query，避免多插件切换时以插件名为 key 的
 *   查询参数只增不减；主应用干净 URL 已唯一标识菜单，配合 props.path 与 bus router-push
 *   即可在挂载/刷新后还原子应用页面，sync 在本架构下属于冗余能力
 * - alive = true：切换菜单不卸载子应用，保留状态
 * - props.microMode = true：告诉子应用"你在微前端里，不要渲染自身 Layout/登录页"
 * - props.path = 子应用路由路径（如 /erp/group）：子应用 mount 时 router.push(path)
 * - plugins.cssAfterLoaders：把 MCERP 自带的 MC 岩板主题（public/styles/mc-theme.css →
 *   构建产物 /web/plugins/MCERP/styles/mc-theme.css，子应用 / 独立页面通用版）追加进子应用
 *   shadowRoot，统一接管 Element UI 控件/页面底色/提示条/自定义卡片；是否生效由 <wujie-app>
 *   宿主的 mc-themed class 决定（见 syncThemeClass，随宿主 themeStyle 实时切换，不需要重载子应用）。
 *   注：wujie 1.0.23 的 plugin 不认识 `script` 键（此前用于 hook popperAppendToBody 的
 *   script 插件从未执行），popper 修复实际由各子应用 main.js 的 isWujie 分支完成，已移除。
 *
 * 关键：用全局 wujie.bus（而非 $refs.wujie.bus），因为多 WujieLink 实例各自有自己的
 * $refs.wujie.bus，但子应用只在首次挂载时注册过一次监听；全局 bus 唯一，emit 必达。
 */
export default {
  name: 'WujieLink',
  props: {
    link: { type: String, required: true }
  },
  data() {
    return {
      subPath: '',
      hostObserver: null
    }
  },
  computed: {
    wujieName() {
      const m = this.link.match(/\/web\/plugins\/([^/]+)/)
      return m ? m[1] : 'erp-subapp'
    },
    wujieUrl() {
      return this.link
    },
    wujieProps() {
      return {
        microMode: true,
        token: this.$store.getters.token || '',
        path: this.subPath
      }
    },
    themeStyle() {
      return this.$store.state.settings.themeStyle
    },
    isMc() {
      return this.themeStyle !== 'classic'
    },
    wujiePlugins() {
      // process.env.BASE_URL = vue.config.js publicPath（生产 /web/plugins/MCERP/，开发 /）
      const themeCss = (process.env.BASE_URL || '/') + 'styles/mc-theme.css'
      return [
        {
          // 子应用自身样式加载完成后，wujie 把这里的样式追加到 shadowRoot <html> 末尾；
          // 主题文件由 MCERP 前端自带（public/styles/mc-theme.css → /web/plugins/MCERP/styles/mc-theme.css），
          // 文件内所有规则以 :is(html.mc-themed, :host(.mc-themed)) 限定作用域，
          // 独立访问页面引入同一份资源时用 <html class="mc-themed"> 开关。
          cssAfterLoaders: [{ src: themeCss }]
        }
      ]
    }
  },
  watch: {
    link: {
      immediate: true,
      handler(val) {
        const m = val.match(/\/web\/plugins\/[^/]+(\/.*)$/)
        this.subPath = m ? m[1] : '/'
      }
    },
    isMc() {
      this.syncThemeClass()
    }
  },
  mounted() {
    this.observeWujieHost()
  },
  beforeDestroy() {
    if (this.hostObserver) {
      this.hostObserver.disconnect()
      this.hostObserver = null
    }
  },
  methods: {
    // 给 wujie 渲染出的 <wujie-app>（shadow host）同步 mc-themed class；
    // 主题切到 classic 时移除，子应用随之回到自身浅色样式。
    syncThemeClass() {
      const host = this.$el && this.$el.querySelector ? this.$el.querySelector('wujie-app') : null
      if (host) {
        host.classList.toggle('mc-themed', this.isMc)
      }
    },
    // <wujie-app> 由 wujie 异步插入，且切换插件子应用时会重建，用 MutationObserver 持续兜住
    observeWujieHost() {
      this.syncThemeClass()
      if (typeof MutationObserver === 'undefined' || !this.$el) {
        return
      }
      this.hostObserver = new MutationObserver(() => {
        this.syncThemeClass()
      })
      this.hostObserver.observe(this.$el, { childList: true, subtree: true })
    },
    emitRouterPush() {
      this.$nextTick(() => {
        wujieBus.$emit('router-push', this.subPath)
      })
    }
  },
  updated() {
    this.emitRouterPush()
  }
}
</script>