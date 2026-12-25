<template>
  <div class="navbar mc-navbar">
    <hamburger id="hamburger-container" :is-active="sidebar.opened" class="hamburger-container mc-hamburger" @toggleClick="toggleSideBar" />

    <span class="mc-crumb-arrow">→</span>
    <breadcrumb id="breadcrumb-container" class="breadcrumb-container mc-breadcrumb" />

    <div class="mc-nav-right">
      <!-- 宽搜索框：复用 HeaderSearch 的菜单模糊搜索弹窗 -->
      <div class="mc-search-fake mc-pixel-corners" @click="openSearch">
        <i class="el-icon-search"></i>
        <span class="mc-search-placeholder">搜索菜单、页面、功能...</span>
      </div>
      <search ref="headerSearch" class="mc-search-real" />

      <el-tooltip content="消息通知" effect="dark" placement="bottom">
        <header-notice id="header-notice" class="mc-icon-btn" />
      </el-tooltip>

      <el-dropdown class="avatar-container mc-avatar-dropdown" trigger="hover">
        <div class="avatar-wrapper">
          <img :src="avatarSrc" class="user-avatar mc-pixel">
          <span class="user-nickname">{{ nickName }}</span>
          <i class="el-icon-arrow-down mc-caret"></i>
        </div>
        <el-dropdown-menu slot="dropdown">
          <router-link to="/user/profile">
            <el-dropdown-item>个人中心</el-dropdown-item>
          </router-link>
          <el-dropdown-item @click.native="setLayout" v-if="setting">
            <span>布局设置</span>
          </el-dropdown-item>
          <el-dropdown-item divided @click.native="logout">
            <span>退出登录</span>
          </el-dropdown-menu>
        </el-dropdown-menu>
      </el-dropdown>
    </div>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'
import Breadcrumb from '@/components/Breadcrumb'
import Hamburger from '@/components/Hamburger'
import Search from '@/components/HeaderSearch'
import HeaderNotice from './HeaderNotice'
import { mcAsset } from '@/assets/mc/icons'

export default {
  name: 'McNavbar',
  components: {
    Breadcrumb,
    Hamburger,
    Search,
    HeaderNotice
  },
  computed: {
    ...mapGetters([
      'sidebar',
      'avatar',
      'device',
      'nickName'
    ]),
    // 后端未设置头像（RuoYi 默认 profile.jpg）时使用 MC Steve 脸
    avatarSrc() {
      const a = this.avatar || ''
      if (!a || /profile\.(jpe?g|png|gif|webp)/i.test(a)) return mcAsset('steve_face.png')
      return a
    },
    setting: {
      get() {
        return this.$store.state.settings.showSettings
      }
    }
  },
  methods: {
    toggleSideBar() {
      this.$store.dispatch('app/toggleSideBar')
    },
    openSearch() {
      const ref = this.$refs.headerSearch
      if (ref && typeof ref.click === 'function') {
        ref.click()
      }
    },
    setLayout(event) {
      this.$emit('setLayout')
    },
    logout() {
      this.$confirm('确定注销并退出系统吗？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.$store.dispatch('LogOut').then(() => {
          location.href = './index'
        })
      }).catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.mc-navbar {
  height: 68px !important;
  padding: 0 22px 0 16px;
  display: flex;
  align-items: center;
  overflow: visible;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #251f19, #1e1914) !important;
}
.mc-hamburger {
  display: none !important;
}
.mc-crumb-arrow {
  color: #9b835f;
  font-size: 20px;
  font-weight: 900;
  margin-right: 10px;
  text-shadow: 2px 2px 0 #000;
}
.mc-breadcrumb {
  flex: 0 0 auto;
  font-size: 17px;
}
.mc-nav-right {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 16px;
  height: 100%;
}
.mc-search-fake {
  width: 430px;
  height: 40px;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 15px;
  cursor: text;
  background-image: var(--mc-noise), linear-gradient(180deg, #1a1510, #211a13);
  border: 2px solid #473722;
  box-shadow:
    inset 2px 2px 0 rgba(0, 0, 0, .42),
    inset -1px -1px 0 rgba(255,235,190,.04);
  color: #8e7e68;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: .5px;
  transition: border-color .12s, box-shadow .12s, color .12s;

  .el-icon-search {
    color: #d6a64d;
    font-size: 18px;
    text-shadow: 0 0 8px rgba(231,182,76,.25);
  }
  &:hover {
    border-color: #765c38;
    color: #b3a48d;
  }
  &:active { transform: translateY(1px); }
}
.mc-search-real {
  // 仅借用其弹窗逻辑，隐藏触发图标
  width: 0;
  height: 0;
  overflow: hidden;
  opacity: 0;
  pointer-events: none;
}
.mc-icon-btn {
  width: 38px;
  height: 38px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  color: var(--mc-gold, #e7b64c) !important;
  cursor: pointer;
  border: 2px solid transparent;
  transition: border-color .12s, background .12s, transform .07s;

  &:hover {
    border-color: #6a5232;
    background: rgba(231, 182, 76, .09);
  }
  &:active { transform: translateY(2px); }

  ::v-deep .svg-icon {
    color: #e7b64c;
    font-size: 21px;
    filter: drop-shadow(1px 2px 0 rgba(0,0,0,.55));
  }
  ::v-deep .notice-badge {
    background: #d83a2e;
    border: 1px solid #7a1c14;
    animation: mc-red-dot 1.8s ease-out infinite;
  }
}
.mc-avatar-dropdown {
  cursor: pointer;
  .avatar-wrapper {
    display: flex;
    align-items: center;
    gap: 8px;
  }
  .user-avatar {
    width: 42px !important;
    height: 42px !important;
    border-radius: 0 !important;
    border: 2px solid #d6a14b;
    box-shadow:
      0 0 0 1px #120d08,
      0 0 10px rgba(231, 182, 76, .28),
      2px 3px 0 rgba(0,0,0,.45);
  }
  .user-nickname {
    position: static !important;
    font-size: 16px !important;
    font-weight: 900;
    letter-spacing: .5px;
    color: #f0e7d8;
    text-shadow: 1px 2px 0 #000;
  }
  .mc-caret {
    color: var(--mc-text-dim, #a99880);
    font-size: 12px;
  }
}

@media screen and (max-width: 1200px) {
  .mc-search-fake { width: 220px; }
}
@media screen and (max-width: 991px) {
  .mc-hamburger { display: flex !important; }
  .mc-search-fake { display: none; }
}
</style>
