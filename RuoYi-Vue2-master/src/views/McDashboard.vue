<template>
  <div class="mc-overview">
    <div v-if="error" class="mc-alert mc-pixel-corners">
      <span class="mc-alert-mark">!</span>
      统计数据读取失败：{{ error }}
    </div>

    <!-- ============ KPI：附属模块真实规模 ============ -->
    <section class="mc-kpi-row">
      <div v-for="kpi in kpis" :key="kpi.label" class="mc-kpi mc-bevel-panel mc-pixel-corners">
        <img :src="kpi.icon" class="mc-pixel mc-kpi-icon" :alt="kpi.label">
        <div class="mc-kpi-body">
          <div class="mc-kpi-value">{{ loading ? '—' : kpi.value }}</div>
          <div class="mc-kpi-label">{{ kpi.label }}</div>
          <div class="mc-kpi-sub">{{ kpi.sub }}</div>
        </div>
      </div>
    </section>

    <!-- ============ 模块规模 + 资源构成 ============ -->
    <section ref="midRow" class="mc-mid-row">
      <div class="mc-panel mc-trend mc-pixel-corners">
        <header class="mc-panel-head">
          <span class="mc-panel-title">附属模块规模</span>
          <i class="mc-info" title="按已注册附属模块统计目录、菜单页与按钮权限数量">i</i>
          <div class="mc-inline-legend">
            <span><i class="sw-dir"></i>目录</span>
            <span><i class="sw-menu"></i>菜单</span>
            <span><i class="sw-perm"></i>按钮</span>
          </div>
        </header>
        <div ref="trendChart" class="mc-trend-chart"></div>
      </div>

      <div class="mc-panel mc-goal mc-pixel-corners">
        <header class="mc-panel-head">
          <span class="mc-panel-title">资源构成</span>
          <i class="mc-info" title="附属模块内目录、菜单页、按钮权限的合计占比">i</i>
        </header>
        <div class="mc-goal-body">
          <div class="mc-donut-wrap">
            <div ref="goalChart" class="mc-donut-chart"></div>
            <div class="mc-donut-center">
              <b>{{ loading ? '—' : donutTotal }}</b>
              <span>资源项合计</span>
            </div>
          </div>
          <ul class="mc-legend">
            <li v-for="row in legend" :key="row.name">
              <span v-if="row.swatch !== false" class="mc-swatch" :style="{ background: row.color }"></span>
              <span v-else class="mc-swatch-gap"></span>
              <span class="mc-legend-name">{{ row.name }}</span>
              <span class="mc-legend-value" :class="{ green: row.green }">{{ loading ? '—' : row.value }}</span>
            </li>
          </ul>
        </div>
      </div>
    </section>

    <!-- ============ 附属模块明细 ============ -->
    <section class="mc-panel mc-orders mc-pixel-corners">
      <header class="mc-panel-head">
        <span class="mc-title-mark"></span>
        <span class="mc-panel-title">附属模块明细</span>
        <span class="mc-table-count">共 {{ addons.length }} 个</span>
      </header>
      <div class="mc-table-scroll">
        <table class="mc-table">
          <thead>
            <tr>
              <th
                v-for="col in columns"
                :key="col.key"
                :class="{ sortable: col.sortable, num: col.num }"
                @click="col.sortable && toggleSort(col.key)"
              >
                {{ col.label }}
                <span v-if="col.sortable" class="mc-sort">
                  <i :class="{ on: sortKey === col.key && sortOrder === 'asc' }">▲</i>
                  <i :class="{ on: sortKey === col.key && sortOrder === 'desc' }">▼</i>
                </span>
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(row, i) in sortedModules" :key="row.id">
              <td>
                <span class="mc-product-cell">
                  <mc-menu-icon :icon="row.icon" :title="row.name" :index="i" :size="30" />
                  <span class="mc-mod-name">{{ row.name }}</span>
                  <span class="mc-mod-id">{{ row.id }}</span>
                </span>
              </td>
              <td class="num">{{ row.dirs }}</td>
              <td class="num">{{ row.menus }}</td>
              <td class="num">{{ row.perms }}</td>
              <td>
                <span class="mc-status" :class="renderClass(row.componentMode)">
                  {{ renderLabel(row.componentMode) }}
                </span>
              </td>
            </tr>
            <tr v-if="!loading && sortedModules.length === 0">
              <td colspan="5" class="mc-empty-row">暂无附属模块</td>
            </tr>
            <tr v-if="loading">
              <td colspan="5" class="mc-empty-row">正在读取模块统计…</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </div>
</template>

<script>
import * as echarts from 'echarts'
import request from '@/utils/request'
import { mcAsset, shortMenuTitle } from '@/assets/mc/icons'
import McMenuIcon from '@/layout/components/McMenuIcon'

/**
 * 运营总览（真实数据版）。
 *
 * 数据源唯一：GET /dashboard/stats（ErpDashboardServiceImpl 按已注册模块统计
 * 目录 M / 菜单 C / 按钮 F）。页面不再保留任何演示用的订单、销售额、目标常量。
 * 口径：KPI、图表、环形图、明细表均只统计 type=addon 的附属模块；
 * 主模块数量单独在 KPI 副文本中说明。
 */
const EMPTY_STATS = {
  mainModules: 0,
  addonModules: 0,
  totalModules: 0,
  dirs: 0,
  menus: 0,
  perms: 0,
  moduleList: []
}

export default {
  name: 'McDashboard',
  components: { McMenuIcon },
  data() {
    return {
      stats: { ...EMPTY_STATS },
      loading: true,
      error: '',
      columns: [
        { key: 'name', label: '模块名称', sortable: true },
        { key: 'dirs', label: '目录', sortable: true, num: true },
        { key: 'menus', label: '菜单', sortable: true, num: true },
        { key: 'perms', label: '按钮', sortable: true, num: true },
        { key: 'componentMode', label: '渲染模式', sortable: true }
      ],
      sortKey: '',
      sortOrder: 'asc',
      trendChart: null,
      goalChart: null,
      observer: null
    }
  },
  computed: {
    addons() {
      return (this.stats.moduleList || []).filter(m => m && m.type === 'addon')
    },
    addonDirs() {
      return this.addons.reduce((sum, m) => sum + Number(m.dirs || 0), 0)
    },
    addonMenus() {
      return this.addons.reduce((sum, m) => sum + Number(m.menus || 0), 0)
    },
    addonPerms() {
      return this.addons.reduce((sum, m) => sum + Number(m.perms || 0), 0)
    },
    donutTotal() {
      return this.addonDirs + this.addonMenus + this.addonPerms
    },
    kpis() {
      return [
        {
          icon: mcAsset('grass_block_side.png'),
          value: this.addons.length,
          label: '附属模块',
          sub: `主模块 ${this.stats.mainModules || 0} 个 · 合计 ${this.stats.totalModules || 0}`
        },
        {
          icon: mcAsset('bookshelf.png'),
          value: this.addonDirs,
          label: '目录',
          sub: '附属模块内 M 级目录'
        },
        {
          icon: mcAsset('writable_book.png'),
          value: this.addonMenus,
          label: '菜单页',
          sub: '可访问的 C 级页面'
        },
        {
          icon: mcAsset('name_tag.png'),
          value: this.addonPerms,
          label: '权限按钮',
          sub: 'F 级功能权限点'
        }
      ]
    },
    legend() {
      return [
        { name: '目录', value: this.addonDirs, color: '#e9b64d' },
        { name: '菜单', value: this.addonMenus, color: '#65c95c' },
        { name: '按钮', value: this.addonPerms, color: '#b3443a' },
        { name: '合计', value: this.donutTotal, color: '#5aa9d6', green: true, swatch: false }
      ]
    },
    sortedModules() {
      if (!this.sortKey) return this.addons
      const key = this.sortKey
      const dir = this.sortOrder === 'asc' ? 1 : -1
      return this.addons.slice().sort((a, b) => {
        const va = a[key]
        const vb = b[key]
        if (typeof va === 'number' && typeof vb === 'number') return (va - vb) * dir
        return String(va == null ? '' : va).localeCompare(String(vb == null ? '' : vb), 'zh-CN') * dir
      })
    }
  },
  mounted() {
    this.$nextTick(() => {
      this.initCharts()
      this.loadStats()
      window.addEventListener('resize', this.handleResize)
      this.bindObserver()
    })
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.handleResize)
    if (this.observer) this.observer.disconnect()
    if (this.trendChart) this.trendChart.dispose()
    if (this.goalChart) this.goalChart.dispose()
  },
  methods: {
    loadStats() {
      this.loading = true
      this.error = ''
      request({
        url: '/dashboard/stats',
        method: 'get'
      }).then(response => {
        if (response && response.code === 200 && response.data) {
          this.stats = Object.assign({}, EMPTY_STATS, response.data)
          this.stats.moduleList = response.data.moduleList || []
        } else {
          this.error = (response && response.msg) || '返回数据异常'
        }
      }).catch(err => {
        this.error = (err && err.message) || '网络请求失败'
      }).finally(() => {
        this.loading = false
        this.$nextTick(() => {
          this.updateTrend()
          this.updateGoal()
          this.handleResize()
        })
      })
    },
    bindObserver() {
      if (typeof ResizeObserver === 'undefined' || !this.$refs.midRow) return
      this.observer = new ResizeObserver(() => this.handleResize())
      this.observer.observe(this.$refs.midRow)
    },
    handleResize() {
      if (this.trendChart) this.trendChart.resize()
      if (this.goalChart) this.goalChart.resize()
    },
    shortName(row) {
      const t = String((row && row.name) || '')
      if (/[\u4e00-\u9fa5]/.test(t)) {
        return t.length > 6 ? t.slice(0, 6) + '…' : t
      }
      return shortMenuTitle(t, '')
    },
    renderLabel(mode) {
      if (!mode) return '默认'
      return String(mode).toUpperCase()
    },
    renderClass(mode) {
      const m = String(mode || '').toUpperCase()
      if (m === 'IFRAME') return 'st-doing'
      if (m === 'WUJIE') return 'st-shipped'
      return 'st-cancel'
    },
    toggleSort(key) {
      if (this.sortKey !== key) {
        this.sortKey = key
        this.sortOrder = 'asc'
      } else if (this.sortOrder === 'asc') {
        this.sortOrder = 'desc'
      } else {
        this.sortKey = ''
        this.sortOrder = 'asc'
      }
    },
    axisStyle() {
      return {
        axisLine: { lineStyle: { color: '#51402c', width: 2 } },
        axisTick: { show: false },
        axisLabel: {
          color: '#a99a83',
          fontSize: 12,
          fontWeight: 600,
          fontFamily: 'Bahnschrift, Consolas, sans-serif'
        },
        splitLine: { lineStyle: { color: 'rgba(255,255,255,.055)', type: 'dashed' } }
      }
    },
    tooltipStyle() {
      return {
        backgroundColor: 'rgba(27, 22, 17, .96)',
        borderColor: '#8a6a2c',
        borderWidth: 2,
        padding: [8, 12],
        textStyle: { color: '#f0e7d8', fontWeight: 700 },
        extraCssText: 'box-shadow: 0 6px 18px rgba(0,0,0,.55); border-radius:0;'
      }
    },
    initCharts() {
      if (this.$refs.trendChart && !this.trendChart) {
        this.trendChart = echarts.init(this.$refs.trendChart)
      }
      if (this.$refs.goalChart && !this.goalChart) {
        this.goalChart = echarts.init(this.$refs.goalChart)
      }
      this.updateTrend()
      this.updateGoal()
    },
    updateTrend() {
      if (!this.trendChart) return
      const rows = this.addons
      const names = rows.map(r => this.shortName(r))
      const fullNames = rows.map(r => r.name)
      this.trendChart.setOption({
        animation: false,
        grid: { left: 52, right: 18, top: 26, bottom: rows.length > 6 ? 52 : 34 },
        tooltip: {
          ...this.tooltipStyle(),
          trigger: 'axis',
          axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(231,182,76,.06)' } },
          formatter: params => {
            const idx = params[0].dataIndex
            const lines = params.map(p => `${p.marker}${p.seriesName}：<b>${p.value}</b>`)
            return `<b>${fullNames[idx] || ''}</b><br>${lines.join('<br>')}`
          }
        },
        legend: { show: false },
        xAxis: {
          type: 'category',
          data: names,
          ...this.axisStyle(),
          splitLine: { show: false },
          axisLabel: {
            ...this.axisStyle().axisLabel,
            interval: 0,
            rotate: rows.length > 6 ? 18 : 0,
            margin: 10
          }
        },
        yAxis: { type: 'value', minInterval: 1, ...this.axisStyle() },
        series: [
          {
            name: '目录',
            type: 'bar',
            barMaxWidth: 18,
            barGap: '18%',
            data: rows.map(r => Number(r.dirs || 0)),
            itemStyle: { color: '#e9b64d', borderColor: '#3a2608', borderWidth: 2 },
            emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(231,182,76,.32)' } }
          },
          {
            name: '菜单',
            type: 'bar',
            barMaxWidth: 18,
            data: rows.map(r => Number(r.menus || 0)),
            itemStyle: { color: '#65c95c', borderColor: '#1f3a1a', borderWidth: 2 },
            emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(101,201,92,.30)' } }
          },
          {
            name: '按钮',
            type: 'bar',
            barMaxWidth: 18,
            data: rows.map(r => Number(r.perms || 0)),
            itemStyle: { color: '#b3443a', borderColor: '#3a1512', borderWidth: 2 },
            emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(179,68,58,.30)' } }
          }
        ]
      }, true)
    },
    updateGoal() {
      if (!this.goalChart) return
      const hasData = this.donutTotal > 0
      const data = hasData
        ? [
            { value: this.addonDirs, name: '目录', itemStyle: { color: '#e9b64d' } },
            { value: this.addonMenus, name: '菜单', itemStyle: { color: '#65c95c' } },
            { value: this.addonPerms, name: '按钮', itemStyle: { color: '#b3443a' } }
          ]
        : [{ value: 1, name: '暂无数据', itemStyle: { color: '#3a3128' } }]
      this.goalChart.setOption({
        animation: false,
        tooltip: {
          ...this.tooltipStyle(),
          trigger: 'item',
          formatter: p => `${p.marker}${p.name}：<b>${hasData ? p.value : 0}</b>（${hasData ? p.percent : 0}%）`
        },
        series: [{
          type: 'pie',
          radius: ['68%', '88%'],
          center: ['50%', '50%'],
          avoidLabelOverlap: false,
          label: { show: false },
          labelLine: { show: false },
          padAngle: 3,
          itemStyle: {
            borderColor: '#1d1711',
            borderWidth: 3,
            borderRadius: 2
          },
          emphasis: {
            scale: true,
            scaleSize: 5,
            itemStyle: { shadowBlur: 14, shadowColor: 'rgba(231,182,76,.28)' }
          },
          data
        }]
      }, true)
    }
  }
}
</script>

<style lang="scss" scoped>
.mc-overview {
  --gold: #e7b64c;
  --gold-bright: #f8d87e;
  --text: #f0e7d8;
  --dim: #b3a48d;
  --faint: #81715c;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

/* 统计接口异常提示 */
.mc-alert {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  font-size: 14px;
  font-weight: 800;
  color: #f6c9c3;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #4a231e, #351713);
  border: 2px solid #8f3d33;
  box-shadow: inset 0 1px 0 rgba(255, 190, 180, .12), 0 2px 0 #120d08;
}
.mc-alert-mark {
  width: 18px;
  height: 18px;
  line-height: 16px;
  text-align: center;
  font-weight: 900;
  color: #ffd9d2;
  background: #7d2a22;
  border: 1px solid #b05246;
}

/* 岩板噪点 + 双层硬边 + 像素包角 */
.mc-bevel-panel,
.mc-panel {
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, rgba(255, 235, 190, .035), rgba(0, 0, 0, .075)),
    linear-gradient(180deg, #30271e, #271f18);
  border: 2px solid #463827;
  border-radius: 0;
  box-shadow:
    inset 0 0 0 1px #14100a,
    inset 0 1px 0 rgba(235, 205, 150, .09),
    0 3px 0 #100c07,
    0 10px 22px rgba(0, 0, 0, .18);
}

/* ---------- KPI ---------- */
.mc-kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}
.mc-kpi {
  position: relative;
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 14px 26px;
  min-height: 132px;
  box-sizing: border-box;
  transition: transform .12s steps(2, end), border-color .12s ease, filter .12s ease;
}
.mc-kpi:hover {
  transform: translateY(-2px);
  border-color: #7a603d;
  filter: brightness(1.05);
}
.mc-kpi:hover .mc-kpi-icon { animation: mc-icon-bob .55s steps(3, end) infinite; }
.mc-kpi:active { transform: translateY(1px); }
.mc-kpi-icon {
  width: 82px;
  height: 82px;
  flex: 0 0 82px;
  filter: drop-shadow(4px 5px 0 rgba(0, 0, 0, .48));
}
.mc-kpi-body { min-width: 0; }
.mc-kpi-value {
  font-size: 52px;
  font-weight: 900;
  line-height: 1.02;
  letter-spacing: .5px;
  color: var(--gold-bright);
  font-family: var(--mc-font-num);
  text-shadow:
    2px 2px 0 #3a2408,
    3px 3px 0 rgba(0, 0, 0, .58),
    0 0 14px rgba(231, 182, 76, .12);
  font-variant-numeric: tabular-nums;
}
.mc-kpi-label {
  margin-top: 5px;
  font-size: 18px;
  color: #c7b79d;
  font-weight: 800;
  letter-spacing: 1px;
  text-shadow: 1px 2px 0 rgba(0, 0, 0, .62);
}
.mc-kpi-sub {
  margin-top: 5px;
  font-size: 12px;
  color: var(--faint);
  font-weight: 700;
  text-shadow: 1px 1px 0 #000;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ---------- 面板头 ---------- */
.mc-panel-head {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 20px 6px;
}
.mc-panel-title {
  font-size: 20px;
  font-weight: 900;
  color: #f3eadb;
  letter-spacing: 1.5px;
  text-shadow: 2px 2px 0 rgba(0, 0, 0, .72);
}
.mc-info {
  width: 17px;
  height: 17px;
  line-height: 15px;
  text-align: center;
  font-style: normal;
  font-size: 11px;
  font-weight: 900;
  color: var(--gold-bright);
  background: #4a3717;
  border: 1px solid #8a6a24;
  box-shadow: 0 1px 0 #120d08, inset 0 1px 0 rgba(255,255,255,.12);
  border-radius: 0;
  cursor: help;
}
.mc-title-mark {
  width: 20px;
  height: 20px;
  background:
    linear-gradient(180deg, rgba(255,244,205,.35), transparent 45%),
    linear-gradient(180deg, #f2c45d, #bd8124);
  border: 2px solid #765016;
  box-shadow:
    inset 0 0 0 1px rgba(255, 240, 200, .32),
    0 2px 0 #120d08;
  position: relative;
  &::after {
    content: "";
    position: absolute;
    inset: 3px;
    border: 2px solid #3a2606;
  }
}

/* 图表右上角内嵌图例 */
.mc-inline-legend {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 12px;
  font-weight: 800;
  color: #c8b89e;
  letter-spacing: .5px;
  i {
    display: inline-block;
    width: 11px;
    height: 11px;
    margin-right: 6px;
    vertical-align: -1px;
    border: 1px solid rgba(0, 0, 0, .6);
    box-shadow: inset 0 1px 0 rgba(255,255,255,.2);
  }
  .sw-dir { background: #e9b64d; }
  .sw-menu { background: #65c95c; }
  .sw-perm { background: #b3443a; }
}
.mc-table-count {
  margin-left: auto;
  font-size: 12px;
  font-weight: 800;
  color: #a99a83;
  letter-spacing: .5px;
}

/* ---------- 中部 ---------- */
.mc-mid-row {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(380px, 1fr);
  gap: 14px;
}
.mc-trend-chart {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 300px;
}
.mc-goal-body {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 8px 22px 18px;
}
.mc-donut-wrap {
  position: relative;
  width: 226px;
  height: 226px;
  flex: 0 0 226px;
  filter: drop-shadow(0 5px 8px rgba(0, 0, 0, .32));
}
.mc-donut-chart { width: 100%; height: 100%; }
.mc-donut-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
  b {
    font-size: 48px;
    font-weight: 900;
    color: #fff2d2;
    line-height: 1;
    font-family: var(--mc-font-num);
    text-shadow: 3px 3px 0 #000, 0 0 14px rgba(231,182,76,.14);
  }
  span {
    margin-top: 9px;
    font-size: 13px;
    color: var(--dim);
    font-family: var(--mc-font-num);
  }
}
.mc-legend {
  list-style: none;
  margin: 0;
  padding: 0;
  flex: 1;
  li {
    display: flex;
    align-items: center;
    gap: 11px;
    padding: 10px 4px;
    font-size: 15px;
    border-bottom: 1px solid rgba(255,255,255,.035);
  }
  .mc-swatch {
    width: 16px;
    height: 16px;
    flex: 0 0 16px;
    border: 2px solid rgba(0, 0, 0, .55);
    box-shadow: inset 0 1px 0 rgba(255, 255, 255, .22), 0 1px 0 rgba(0,0,0,.5);
  }
  .mc-swatch-gap {
    width: 16px;
    height: 16px;
    flex: 0 0 16px;
    border-left: 2px solid rgba(214, 174, 96, .22);
  }
  .mc-legend-name { color: #c8b89e; font-weight: 700; }
  .mc-legend-value {
    margin-left: auto;
    color: #f0e4cf;
    font-weight: 900;
    font-family: var(--mc-font-num);
    font-size: 17px;
    font-variant-numeric: tabular-nums;
    &.green { color: #8bdd78; }
  }
}

/* ---------- 模块明细表 ---------- */
.mc-table-scroll {
  position: relative;
  z-index: 1;
  padding: 5px 18px 14px;
  overflow-x: auto;
}
.mc-table {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
  font-size: 14px;
  border: 2px solid #17110b;
  box-shadow: inset 0 0 0 1px rgba(122, 96, 61, .28);
}
.mc-table th {
  text-align: left;
  height: 44px;
  padding: 0 14px;
  color: #ead8b4;
  font-size: 14px;
  font-weight: 900;
  letter-spacing: .5px;
  background-image:
    var(--mc-noise),
    linear-gradient(180deg, #51402c, #3d2f20);
  border-bottom: 2px solid #6a5232;
  border-right: 1px solid rgba(0, 0, 0, .32);
  box-shadow: inset 0 1px 0 rgba(240, 211, 158, .10);
  white-space: nowrap;

  &:last-child { border-right: none; }
  &.num { text-align: right; }
}
.mc-table td {
  height: 44px;
  padding: 0 14px;
  color: #e0d2ba;
  border-bottom: 1px solid #34291d;
  border-right: 1px solid rgba(0, 0, 0, .16);
  white-space: nowrap;
}
.mc-table td:last-child { border-right: none; }
.mc-table tbody tr:last-child td { border-bottom: none; }
.mc-table tbody tr:nth-child(odd) { background: rgba(30, 24, 18, .92); }
.mc-table tbody tr:nth-child(even) { background: rgba(37, 30, 23, .92); }
.mc-table tbody tr { transition: background-color .08s steps(2, end); }
.mc-table tbody tr:hover { background: #3d2f1e; }
.mc-table .num {
  text-align: right;
  font-family: var(--mc-font-num);
  font-size: 15px;
  font-variant-numeric: tabular-nums;
}
.mc-empty-row {
  text-align: center !important;
  color: #8d7d66 !important;
  font-weight: 700;
  letter-spacing: 1px;
  height: 64px !important;
}
.mc-product-cell {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  color: #ecdcc0;
  font-weight: 800;
  text-shadow: 1px 1px 0 rgba(0,0,0,.55);
}
.mc-product-cell ::v-deep .mc-menu-icon-img {
  margin: 0;
  width: 30px;
  height: 30px;
  padding: 2px;
  background: rgba(0,0,0,.22);
  border: 1px solid rgba(122, 96, 61, .35);
  filter: drop-shadow(2px 2px 0 rgba(0,0,0,.5));
}
.mc-mod-name { max-width: 220px; overflow: hidden; text-overflow: ellipsis; }
.mc-mod-id {
  font-size: 11px;
  font-weight: 700;
  color: #8d7d66;
  letter-spacing: .3px;
  text-shadow: none;
}
.mc-sort {
  display: inline-flex;
  flex-direction: column;
  margin-left: 7px;
  line-height: 1;
  i {
    font-style: normal;
    font-size: 8px;
    color: #7d6d57;
    &.on { color: var(--gold); text-shadow: 0 0 6px rgba(231,182,76,.5); }
  }
}
.mc-status {
  display: inline-block;
  min-width: 62px;
  text-align: center;
  padding: 4px 12px;
  font-size: 12.5px;
  font-weight: 900;
  letter-spacing: .5px;
  border-radius: 0;
  border: 1px solid;
  text-shadow: 1px 1px 0 rgba(0,0,0,.5);
  box-shadow: inset 0 1px 0 rgba(255,255,255,.08), 0 1px 0 rgba(0,0,0,.35);
}
.st-paid { color: #a6e897; background: linear-gradient(180deg, #2b4d24, #20391b); border-color: #4a8740; }
.st-doing { color: #f3d184; background: linear-gradient(180deg, #5a4018, #432e10); border-color: #9a7128; }
.st-shipped { color: #a6d7ee; background: linear-gradient(180deg, #28465a, #1e3444); border-color: #46718b; }
.st-cancel { color: #8d8071; background: linear-gradient(180deg, #3a332b, #2a241d); border-color: #5a5147; }

/* ---------- 响应式 ---------- */
@media screen and (max-width: 1500px) {
  .mc-mid-row { grid-template-columns: minmax(0, 1.5fr) minmax(340px, 1fr); }
  .mc-donut-wrap { width: 190px; height: 190px; flex-basis: 190px; }
}
@media screen and (max-width: 1200px) {
  .mc-kpi-row { grid-template-columns: repeat(2, 1fr); }
  .mc-mid-row { grid-template-columns: 1fr; }
}
</style>
