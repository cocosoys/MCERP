import { mcAsset } from './icons'

/**
 * 设计稿固定导航结构。
 *
 * 说明：稿面中的“商品 / 采购 / 财务”等是 ERP 概念占位文案，当前 MCERP
 * 后端并未提供全部同名领域模块。为保证视觉 1:1，这里固定文案、顺序、数量和图标；
 * 能映射到现有动态路由的入口填写 path/flyoutPath，未接入模块使用 pending，
 * 点击时给出提示，而不是用真实菜单名称替换稿面结构。
 */

export const DESIGN_RAIL_ITEMS = [
  {
    key: 'overview',
    title: '总览',
    icon: mcAsset('diamond.png'),
    path: '/index',
    match: ['/index']
  },
  {
    key: 'goods',
    title: '商品',
    icon: mcAsset('emerald.png'),
    flyoutPath: '/loot',
    path: '/loot/table',
    match: ['/loot']
  },
  {
    key: 'redstone',
    title: '红石',
    icon: mcAsset('redstone.png'),
    flyoutPath: '/soyshttp',
    path: '/soyshttp/proxy',
    match: ['/soyshttp']
  },
  {
    key: 'gold',
    title: '金锭',
    icon: mcAsset('gold_ingot.png'),
    path: '/giftloft',
    match: ['/giftloft']
  },
  {
    key: 'enchant',
    title: '附魔',
    icon: mcAsset('enchanted_book.png'),
    path: '/panel',
    match: ['/panel']
  },
  {
    key: 'stock',
    title: '库存',
    icon: mcAsset('barrel_side.png'),
    pending: true
  },
  {
    key: 'settings',
    title: '设置',
    icon: mcAsset('purple_shulker_box.png'),
    flyoutPath: '/system',
    path: '/system/config',
    match: ['/system']
  }
]

export const DESIGN_HOTBAR_ITEMS = [
  { key: 'home', title: '首页', icon: mcAsset('grass_block_side.png'), path: '/index', match: ['/index'] },
  { key: 'stock', title: '库存', icon: mcAsset('barrel_side.png'), path: '/loot/table', match: ['/loot/table'] },
  { key: 'production', title: '生产', icon: mcAsset('diamond_pickaxe.png'), pending: true },
  { key: 'purchase-chest', title: '采购', icon: mcAsset('barrel_side.png'), pending: true },
  { key: 'purchase-hopper', title: '采购', icon: mcAsset('hopper.png'), pending: true },
  { key: 'sales', title: '销售', icon: mcAsset('gold_ingot.png'), pending: true },
  { key: 'finance', title: '财务', icon: mcAsset('diamond.png'), path: '/giftloft', match: ['/giftloft'] },
  { key: 'customer', title: '客户', icon: mcAsset('emerald.png'), path: '/team', match: ['/team'] },
  { key: 'data-redstone', title: '数据', icon: mcAsset('comparator.png'), path: '/system/menu', match: ['/system/menu'] },
  { key: 'data-book', title: '数据', icon: mcAsset('enchanted_book.png'), path: '/loot/pool', match: ['/loot/pool'] },
  { key: 'report', title: '报表', icon: mcAsset('writable_book.png'), pending: true },
  { key: 'settings', title: '设置', icon: mcAsset('purple_shulker_box.png'), path: '/system/config', match: ['/system/config', '/system/user', '/system/menu', '/system/role', '/system/config'] }
]
