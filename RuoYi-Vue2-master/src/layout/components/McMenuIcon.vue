<template>
  <!-- emoji（模块 icon 允许 emoji）：原样渲染 -->
  <span
    v-if="emoji"
    class="mc-menu-emoji"
    :style="{ fontSize: size * 0.9 + 'px' }"
  >{{ icon }}</span>

  <!-- 图片：后端/插件下发的 URL 或已解析的 manifest 图标 -->
  <img
    v-else-if="imageSrc"
    :src="imageSrc"
    :alt="title || ''"
    class="mc-pixel mc-menu-icon-img"
    :style="{ width: size + 'px', height: size + 'px' }"
    @error="onError"
  >

  <!-- 宿主 SVG 图标：严格按 icon 字段的图标名渲染 -->
  <svg-icon
    v-else-if="svgName"
    :icon-class="svgName"
    class="mc-menu-svg"
    :style="{ fontSize: size * 0.92 + 'px' }"
  />

  <!-- 真正无可用 icon 时的材质兜底，保证不出现空白 -->
  <img
    v-else
    :src="fallbackSrc"
    :alt="title || ''"
    class="mc-pixel mc-menu-icon-img"
    :style="{ width: size + 'px', height: size + 'px' }"
  >
</template>

<script>
import { resolveMcIcon, isImageUrl, isSvgIconName, isEmojiIcon, mcAsset } from '@/assets/mc/icons'

export default {
  name: 'McMenuIcon',
  props: {
    icon: { type: String, default: '' },
    title: { type: String, default: '' },
    index: { type: Number, default: 0 },
    size: { type: Number, default: 40 }
  },
  data() {
    return { failed: false }
  },
  computed: {
    isImgKey() {
      return typeof this.icon === 'string' && this.icon.indexOf('img:') === 0
    },
    emoji() {
      return isEmojiIcon(this.icon)
    },
    /** 仅图片场景返回 src；svg/emoji 返回空串，交给对应分支 */
    imageSrc() {
      if (this.failed) return ''
      if (isImageUrl(this.icon)) return this.icon
      if (this.isImgKey || this.emoji || isSvgIconName(this.icon)) return ''
      return resolveMcIcon({ icon: this.icon, title: this.title, index: this.index })
    },
    svgName() {
      if (this.imageSrc || this.emoji) return ''
      if (!this.icon) return ''
      if (isSvgIconName(this.icon)) return this.icon
      // 未解析的 manifest 逻辑名交给宿主 SvgIcon（其内部会退化为 form，不裂图）
      return this.isImgKey ? this.icon : ''
    },
    fallbackSrc() {
      return mcAsset('barrel_side.png')
    }
  },
  watch: {
    icon() { this.failed = false }
  },
  methods: {
    onError() {
      // 图片 404 / 跨域失败时回退到本地贴图，避免裂图
      if (!this.failed) this.failed = true
    }
  }
}
</script>

<style scoped>
.mc-menu-icon-img {
  display: block;
  margin: 0 auto;
  filter: drop-shadow(2px 3px 0 rgba(0, 0, 0, .45));
}
.mc-menu-svg {
  display: block;
  margin: 0 auto;
  color: var(--mc-gold-bright, #f6d071);
  filter: drop-shadow(1px 2px 0 rgba(0, 0, 0, .5));
}
.mc-menu-emoji {
  display: block;
  margin: 0 auto;
  line-height: 1;
  text-align: center;
  filter: drop-shadow(2px 3px 0 rgba(0, 0, 0, .45));
}
</style>
