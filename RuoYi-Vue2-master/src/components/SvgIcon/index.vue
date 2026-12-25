<template>
  <!-- 插件图片图标：原色渲染（不走 mask 染色），加载失败回退 form -->
  <img
    v-if="isImage"
    :src="iconClass"
    :class="imageClass"
    :style="styleImageIcon"
    alt=""
    v-on="$listeners"
    @error="handleImageError"
  />
  <div v-else-if="isExternal" :style="styleExternalIcon" class="svg-external-icon svg-icon" v-on="$listeners" />
  <svg v-else :class="svgClass" aria-hidden="true" v-on="$listeners">
    <use :xlink:href="iconName" />
  </svg>
</template>

<script>
import { isExternal, isImage as isImagePath } from '@/utils/validate'
import { isManifestIcon } from '@/utils/pluginIcons'

export default {
  name: 'SvgIcon',
  props: {
    iconClass: {
      type: String,
      required: true
    },
    className: {
      type: String,
      default: ''
    }
  },
  data() {
    return {
      imageFailed: false
    }
  },
  computed: {
    isImage() {
      return !this.imageFailed && isImagePath(this.iconClass)
    },
    isExternal() {
      return isExternal(this.iconClass)
    },
    effectiveIcon() {
      // 图片加载失败、或 manifest 逻辑名未被解析时，退化为通用 form 图标，避免空白
      if (this.imageFailed || isManifestIcon(this.iconClass)) {
        return 'form'
      }
      return this.iconClass
    },
    iconName() {
      return `#icon-${this.effectiveIcon}`
    },
    svgClass() {
      if (this.className) {
        return 'svg-icon ' + this.className
      } else {
        return 'svg-icon'
      }
    },
    imageClass() {
      if (this.className) {
        return 'svg-icon svg-image-icon ' + this.className
      } else {
        return 'svg-icon svg-image-icon'
      }
    },
    styleImageIcon() {
      return {
        objectFit: 'contain'
      }
    },
    styleExternalIcon() {
      return {
        mask: `url(${this.iconClass}) no-repeat 50% 50%`,
        '-webkit-mask': `url(${this.iconClass}) no-repeat 50% 50%`
      }
    }
  },
  watch: {
    iconClass() {
      this.imageFailed = false
    }
  },
  methods: {
    handleImageError() {
      this.imageFailed = true
    }
  }
}
</script>

<style scoped>
.svg-icon {
  width: 1em;
  height: 1em;
  vertical-align: -0.15em;
  fill: currentColor;
  overflow: hidden;
}

.svg-external-icon {
  background-color: currentColor;
  mask-size: cover!important;
  display: inline-block;
}

/* 图片图标：保留原色彩；尺寸沿用 .svg-icon 的 1em，16×16 材质图用 pixelated 保清晰 */
.svg-image-icon {
  display: inline-block;
  image-rendering: -webkit-optimize-contrast;
  image-rendering: pixelated;
}
</style>
