<template>
  <div class="app-container dashboard">
    <el-card class="welcome-card" shadow="never">
      <div class="welcome-inner">
        <div class="welcome-text">
          <h2>MCERP 管理台</h2>
          <p>Spigot 1.12.2 · 插件化 ERP 后台</p>
        </div>
      </div>
    </el-card>

    <el-row class="stat-row" :gutter="16">
      <el-col v-for="card in statCards" :key="card.label" :xs="12" :sm="6">
        <el-card class="stat-card" shadow="never">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-sub">{{ card.sub }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="module-card" shadow="never">
      <div slot="header" class="clearfix">
        <span>已注册模块</span>
        <el-tag style="margin-left: 8px" size="mini" type="info">
          共 {{ stats.totalModules || 0 }} 个
        </el-tag>
      </div>
      <el-table :data="stats.moduleList" size="small" stripe>
        <el-table-column prop="name" label="模块名称" />
        <el-table-column label="类型" width="100">
          <template slot-scope="scope">
            <el-tag :type="scope.row.type === 'main' ? 'success' : 'primary'" size="mini">
              {{ scope.row.type === 'main' ? '主模块' : '附属' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="id" label="标识" width="200" />
        <el-table-column prop="menus" label="菜单数" width="80" align="center" />
      </el-table>
    </el-card>
  </div>
</template>

<script>
import request from '@/utils/request'

export default {
  name: 'ClassicDashboard',
  data() {
    return {
      stats: {
        mainModules: 0,
        addonModules: 0,
        totalModules: 0,
        dirs: 0,
        menus: 0,
        perms: 0,
        moduleList: []
      }
    }
  },
  computed: {
    statCards() {
      return [
        {
          label: '模块总数',
          value: this.stats.totalModules,
          sub: `主 ${this.stats.mainModules} · 附属 ${this.stats.addonModules}`
        },
        {
          label: '菜单目录',
          value: this.stats.dirs,
          sub: `${this.stats.menus} 菜单 / ${this.stats.perms} 按钮`
        },
        {
          label: '菜单',
          value: this.stats.menus,
          sub: '可访问页面'
        },
        {
          label: '按钮',
          value: this.stats.perms,
          sub: '权限节点'
        }
      ]
    }
  },
  created() {
    this.loadStats()
  },
  methods: {
    loadStats() {
      request({
        url: '/dashboard/stats',
        method: 'get'
      }).then(response => {
        if (response.code === 200 && response.data) {
          this.stats = response.data
        }
      }).catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.dashboard .welcome-card {
  margin-bottom: 16px;
}

.dashboard .welcome-card .welcome-inner {
  display: flex;
  align-items: center;
}

.dashboard .welcome-card h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 600;
}

.dashboard .welcome-card p {
  margin: 4px 0 0;
  color: #909399;
  font-size: 13px;
}

.dashboard .stat-row {
  margin-bottom: 16px;
}

.dashboard .stat-card {
  text-align: center;
}

.dashboard .stat-card .stat-value {
  font-size: 28px;
  font-weight: 700;
  color: #303133;
  line-height: 1.2;
}

.dashboard .stat-card .stat-label {
  font-size: 13px;
  color: #606266;
  margin-top: 4px;
}

.dashboard .stat-card .stat-sub {
  font-size: 11px;
  color: #909399;
  margin-top: 2px;
}

.dashboard .module-card {
  margin-bottom: 16px;
}

@media screen and (max-width: 768px) {
  .dashboard .stat-row .el-col {
    margin-bottom: 12px;
  }
}
</style>
