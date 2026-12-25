<template>
  <div
    :class="[classObj, isMc ? 'mc-shell' : 'classic-shell']"
    class="app-wrapper"
    :style="{'--current-color': theme, '--current-color-light': theme + '1a', '--current-color-dark-bg': theme + '33'}"
  >
    <div v-if="device==='mobile'&&sidebar.opened" class="drawer-bg" @click="handleClickOutside"/>

    <!-- ==================== MC 岩板工作台 ==================== -->
    <template v-if="isMc">
      <!-- 桌面端：MC 像素图标导航栏（品牌区 + 图标槽） -->
      <aside v-if="!sidebar.hide" class="mc-rail-col">
        <div class="mc-brand" @click="goHome">ERP 后台</div>
        <mc-rail/>
      </aside>

      <!-- 移动端：保留原递归侧边栏抽屉 -->
      <sidebar v-if="!sidebar.hide" class="mc-mobile-sidebar"/>

      <div :class="{hasTagsView:needTagsView,sidebarHide:sidebar.hide}" class="main-container mc-main">
        <div class="mc-topbar-wrap">
          <mc-navbar @setLayout="setLayout"/>
        </div>
        <tags-view v-if="needTagsView"/>
        <app-main class="mc-app-main"/>
        <mc-hotbar v-if="!sidebar.hide"/>
      </div>
    </template>

    <!-- ==================== RuoYi 经典布局 ==================== -->
    <template v-else>
      <sidebar class="sidebar-container"/>

      <div :class="{hasTagsView:needTagsView,sidebarHide:sidebar.hide}" class="main-container">
        <div :class="{'fixed-header':fixedHeader}">
          <navbar @setLayout="setLayout"/>
          <tags-view v-if="needTagsView"/>
        </div>
        <app-main/>
      </div>
    </template>

    <settings ref="settingRef"/>
  </div>
</template>

<script>
import { AppMain, Navbar, Settings, TagsView } from './components'
import McNavbar from './components/McNavbar.vue'
import Sidebar from './components/Sidebar'
import McRail from './components/McRail'
import McHotbar from './components/McHotbar'
import ResizeMixin from './mixin/ResizeHandler'
import { mapState } from 'vuex'

export default {
  name: 'Layout',
  components: {
    AppMain,
    Navbar,
    McNavbar,
    Settings,
    Sidebar,
    TagsView,
    McRail,
    McHotbar
  },
  mixins: [ResizeMixin],
  computed: {
    ...mapState({
      theme: state => state.settings.theme,
      sideTheme: state => state.settings.sideTheme,
      themeStyle: state => state.settings.themeStyle,
      sidebar: state => state.app.sidebar,
      device: state => state.app.device,
      needTagsView: state => state.settings.tagsView,
      fixedHeader: state => state.settings.fixedHeader
    }),
    isMc() {
      return this.themeStyle !== 'classic'
    },
    classObj() {
      return {
        hideSidebar: !this.sidebar.opened,
        openSidebar: this.sidebar.opened,
        withoutAnimation: this.sidebar.withoutAnimation,
        mobile: this.device === 'mobile'
      }
    }
  },
  watch: {
    isMc: {
      immediate: true,
      handler(isMc) {
        // MC 主题作用于登录后的主框架及 append-to-body 弹层（它们也是 body 子节点）
        document.body.classList.toggle('mc-themed', isMc)
      }
    }
  },
  beforeDestroy() {
    document.body.classList.remove('mc-themed')
  },
  methods: {
    handleClickOutside() {
      this.$store.dispatch('app/closeSideBar', { withoutAnimation: false })
    },
    setLayout() {
      this.$refs.settingRef.openSetting()
    },
    goHome() {
      this.$router.push('/index').catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.app-wrapper {
  position: relative;
  width: 100%;
  height: 100%;
}

.drawer-bg {
  position: fixed;
  top: 0;
  left: 0;
  z-index: 999;
  width: 100%;
  height: 100%;
  background: #000;
  opacity: .3;
}

/* ==================== MC 岩板布局 ==================== */
.mc-shell {
  display: flex;
  height: 100vh;
  width: 100%;
  overflow: hidden;
  background: transparent;
}

/* ---------- 左侧品牌 + 图标栏 ---------- */
.mc-rail-col {
  flex: 0 0 156px;
  width: 156px;
  /* 重置 RuoYi 全局 aside 样式（padding:8px 24px / margin-bottom:20px），否则内容宽度被压到 105px */
  padding: 0;
  margin: 0;
  border-radius: 0;
  box-sizing: border-box;
  font-family: inherit;
  font-size: 14px;
  line-height: 1.4;
  background-color: #19130e;
  display: flex;
  flex-direction: column;
  height: 100vh;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, rgba(255,235,190,.025), transparent 22%),
    linear-gradient(180deg, #241d16 0%, #19130e 100%);
  border-right: 3px solid #0d0906;
  box-shadow:
    inset -1px 0 0 #463724,
    4px 0 18px rgba(0,0,0,.22);
  z-index: 1001;
}
.mc-brand {
  position: relative;
  flex: 0 0 68px;
  display: flex;
  align-items: center;
  justify-content: center;
  white-space: nowrap;
  font-size: 25px;
  font-weight: 900;
  letter-spacing: 1.5px;
  color: #fff1cf;
  text-shadow: 2px 2px 0 #000, 0 0 14px rgba(231, 182, 76, .28);
  border-bottom: 2px solid #0d0906;
  box-shadow: inset 0 -1px 0 #463724;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #2d2318, #1c150e);
  cursor: pointer;
  user-select: none;

  &::after {
    content: "";
    position: absolute;
    left: 18px;
    right: 18px;
    bottom: -2px;
    height: 2px;
    background: linear-gradient(90deg, transparent, rgba(231,182,76,.55), transparent);
  }
  &:active { transform: translateY(1px); }
}

/* ---------- 右侧主列 ---------- */
.mc-main {
  flex: 1 1 auto;
  min-width: 0;
  margin-left: 0 !important;
  height: 100vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: transparent;
}
.mc-topbar-wrap {
  flex: 0 0 auto;
  position: relative;
  z-index: 1000;
}
.mc-app-main {
  flex: 1 1 auto;
  min-height: 0 !important;
  height: auto !important;
  margin-top: 0 !important;
  overflow-y: auto !important;
  overflow-x: hidden;
  padding: 16px 18px 10px;
  box-sizing: border-box;
}

/* 旧移动端抽屉：桌面隐藏 */
.mc-mobile-sidebar {
  display: none;
}

/* ---------- 响应式：窄屏回退到原抽屉菜单 ---------- */
@media screen and (max-width: 991px) {
  .mc-rail-col,
  .mc-hotbar {
    display: none !important;
  }
  .mc-mobile-sidebar {
    display: block;
  }
  .mc-app-main {
    padding: 10px;
  }
}

/* ==================== 经典 RuoYi 布局 ==================== */
.classic-shell {
  background: #f0f2f5;

  .main-container {
    min-height: 100%;
  }

  .fixed-header {
    position: fixed;
    top: 0;
    right: 0;
    z-index: 9;
    width: calc(100% - 200px);
    transition: width .28s;
  }

  &.hideSidebar .fixed-header {
    width: calc(100% - 54px);
  }

  &.mobile .fixed-header {
    width: 100%;
  }
}
</style>

<style lang="scss">
/* 移动端原侧边栏在 MC 主题下的定位修正（非 scoped，覆盖 sidebar.scss） */
body.mc-themed.mobile .sidebar-container {
  display: block;
  transform: translate3d(-210px, 0, 0);
  transition: transform .28s;
}
body.mc-themed.mobile.openSidebar .sidebar-container {
  transform: translate3d(0, 0, 0);
}
body.mc-themed .mc-app-main::-webkit-scrollbar {
  width: 10px;
}
</style>
