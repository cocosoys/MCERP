<template>
  <transition-group name="fade-transform" mode="out-in">
    <!-- iframe 模式：旧 InnerLink，v-show 多实例保活 -->
    <inner-link
      v-for="(item, index) in iframeViews"
      v-show="$route.path === item.path"
      :key="'iframe-' + item.path"
      :iframeId="'iframe' + index"
      :src="iframeUrl(item.meta.link, item.query)"
    ></inner-link>
    <!-- wujie 微前端模式：单个 WujieLink 容器，link 绑当前路由 meta.link。
         不用 v-for 多实例——wujie alive 子应用实例全局唯一，多容器会导致 DOM 不随 v-show 迁移。
         切换菜单只改 link prop，WujieLink watch 后通过全局 bus 通知子应用 router.push。 -->
    <wujie-link
      v-if="currentWujieLink"
      :key="'wujie-single'"
      :link="currentWujieLink"
    ></wujie-link>
  </transition-group>
</template>

<script>
import InnerLink from "../InnerLink/index"
import WujieLink from "../WujieLink/index"

export default {
  components: { InnerLink, WujieLink },
  computed: {
    iframeViews() {
      return this.$store.state.tagsView.iframeViews.filter(i => (i.meta && i.meta.mode === 'iframe') || !i.meta)
    },
    // 当前激活的 wujie 菜单的 meta.link（只渲染一个 WujieLink）
    currentWujieLink() {
      const active = this.$store.state.tagsView.iframeViews.find(i =>
        i.meta && i.meta.mode === 'wujie' && this.$route.path === i.path
      )
      return active ? active.meta.link : ''
    }
  },
  methods: {
    iframeUrl(url, query) {
      if (query && Object.keys(query).length > 0) {
        let params = Object.keys(query).map((key) => key + "=" + query[key]).join("&")
        return url + "?" + params
      }
      return url
    }
  }
}
</script>
