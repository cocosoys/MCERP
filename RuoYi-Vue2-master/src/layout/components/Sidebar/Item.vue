<template>
  <span class="menu-item-content" slot="title">
    <svg-icon v-if="icon" :icon-class="icon" />
    <span
      class="menu-marquee-wrap"
      :class="{ 'is-truncated': isTruncated }"
      @mouseenter="startMarquee"
      @mouseleave="stopMarquee"
    >
      <span ref="inner" class="menu-marquee-inner" :class="{ scrolling: scrolling }">
        {{ marqueeText }}
      </span>
    </span>
  </span>
</template>

<script>
/**
 * 菜单文字往返循环跑马灯：
 * - 默认：固定宽度，超出用 ... 截断
 * - hover 且文字被截断时：往返循环滚动——
 *   ① 从右向左滚完一整轮（完整内容展示一遍，滚到尾部进入视野）
 *   ② 尾部停留片刻（显示“尾部文字 + 几个全角空格”作视觉间隔）
 *   ③ 向右反向滚回开头（空格先滚过，露出开头文字）
 *   ④ 回到开头后无缝循环，直到鼠标移开
 * - 离开：立即停止并回到原位，下次 hover 重新开始
 */
export default {
  name: 'MenuItem',
  props: {
    icon: { type: String, default: '' },
    title: { type: String, default: '' }
  },
  data() {
    return {
      isTruncated: false,
      scrolling: false
    }
  },
  computed: {
    // 截断时在文本尾部追加 3 个全角空格，作为反向滚动前的视觉间隔
    marqueeText() {
      return this.isTruncated ? this.title + '\u3000\u3000\u3000' : this.title
    }
  },
  mounted() {
    this.$nextTick(() => this.checkTruncated())
  },
  updated() {
    this.$nextTick(() => this.checkTruncated())
  },
  methods: {
    checkTruncated() {
      const wrap = this.$el.querySelector('.menu-marquee-wrap')
      const inner = this.$refs.inner
      if (!wrap || !inner) return
      this.isTruncated = inner.scrollWidth > wrap.clientWidth
    },
    startMarquee() {
      if (!this.isTruncated) return
      const inner = this.$refs.inner
      const wrap = this.$el.querySelector('.menu-marquee-wrap')
      if (!inner || !wrap) return
      // 动态传入容器实际宽度，消除 keyframes 中硬编码 140px 的误差
      inner.style.setProperty('--marquee-wrap-w', wrap.clientWidth + 'px')
      inner.style.animation = 'none'
      void inner.offsetHeight
      inner.style.animation = 'menu-marquee 9s linear infinite'
      this.scrolling = true
    },
    stopMarquee() {
      const inner = this.$refs.inner
      if (inner) inner.style.animation = 'none'
      this.scrolling = false
    }
  }
}
</script>

<style scoped>
.menu-item-content {
  display: inline-flex;
  align-items: center;
  max-width: 100%;
}
.menu-marquee-wrap {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  vertical-align: middle;
}
.menu-marquee-inner {
  display: inline-block;
  white-space: nowrap;
}
</style>
