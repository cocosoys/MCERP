<template>
  <el-breadcrumb class="app-breadcrumb" separator="/">
    <el-breadcrumb-item v-for="(item, index) in levelList" :key="item.path">
      <span v-if="item.redirect === 'noRedirect' || index == levelList.length - 1" class="no-redirect">{{ item.meta.title }}</span>
      <a v-else @click.prevent="handleLink(item)">{{ item.meta.title }}</a>
    </el-breadcrumb-item>
  </el-breadcrumb>
</template>

<script>
export default {
  data() {
    return {
      levelList: null
    }
  },
  watch: {
    $route(route) {
      // if you go to the redirect page, do not update the breadcrumbs
      if (route.path.startsWith('/redirect/')) {
        return
      }
      this.getBreadcrumb()
    }
  },
  created() {
    this.getBreadcrumb()
  },
  methods: {
    getBreadcrumb() {
      // only show routes with meta.title
      let matched = []
      const router = this.$route
      const pathNum = this.findPathNum(router.path)
      // multi-level menu
      if (pathNum > 2) {
        const reg = /\/\w+/gi
        const pathList = router.path.match(reg).map((item, index) => {
          if (index !== 0) item = item.slice(1)
          return item
        })
        this.getMatched(pathList, this.$store.getters.defaultRoutes, matched)
      } else {
        matched = router.matched.filter(item => item.meta && item.meta.title)
      }
      // 统一补“主区”根面包屑（运营总览页也显示：主区 / 运营总览）
      const root = { path: "/index", meta: { title: "主区" } }
      if (this.isDashboard(matched[0])) {
        matched = [root].concat(matched)
      } else if (!matched[0] || matched[0].path !== '/index') {
        matched = [root].concat(matched)
      }
      const list = matched.filter(item => item.meta && item.meta.title && item.meta.breadcrumb !== false)
      // 单叶子目录的父级与子级可能同名（如“队伍管理 / 队伍管理”），相邻同名只保留叶子
      this.levelList = list.reduce((acc, item) => {
        const prev = acc[acc.length - 1]
        if (!prev || (prev.meta && prev.meta.title) !== item.meta.title) {
          acc.push(item)
        }
        return acc
      }, [])
    },
    findPathNum(str, char = "/") {
      let index = str.indexOf(char)
      let num = 0
      while (index !== -1) {
        num++
        index = str.indexOf(char, index + 1)
      }
      return num
    },
    getMatched(pathList, routeList, matched) {
      let data = routeList.find(item => item.path == pathList[0] || (item.name += '').toLowerCase() == pathList[0])
      if (data) {
        matched.push(data)
        if (data.children && pathList.length) {
          pathList.shift()
          this.getMatched(pathList, data.children, matched)
        }
      }
    },
    isDashboard(route) {
      const name = route && route.name
      if (!name) {
        return false
      }
      return name.trim() === 'Index'
    },
    handleLink(item) {
      const { redirect, path } = item
      if (redirect) {
        this.$router.push(redirect)
        return
      }
      this.$router.push(path)
    }
  }
}
</script>

<style lang="scss" scoped>
/* 经典主题：RuoYi 常规浅色面包屑 */
.app-breadcrumb.el-breadcrumb {
  display: inline-block;
  font-size: 14px;
  line-height: 50px;

  .no-redirect {
    color: #97a8be;
    font-weight: 600;
    cursor: text;
  }
  a {
    color: #606266;
    font-weight: 600;
  }
  ::v-deep .el-breadcrumb__separator {
    color: #c0c4cc;
    font-weight: 400;
  }
}

/* MC 岩板主题：与 62px 自定义顶栏对齐 */
body.mc-themed .app-breadcrumb.el-breadcrumb {
  font-size: 16px;
  line-height: 62px;

  .no-redirect {
    color: #ece0cc;
    font-weight: 700;
  }
  a {
    color: #a99880;
  }
  ::v-deep .el-breadcrumb__separator {
    color: #6d5d45;
    font-weight: 700;
  }
}
</style>
