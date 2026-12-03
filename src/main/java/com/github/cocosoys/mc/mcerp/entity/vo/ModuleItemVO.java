package com.github.cocosoys.mc.mcerp.entity.vo;

import lombok.Data;

/**
 * 模块列表项 VO：单个已注册模块的真实规模统计。
 */
@Data
public class ModuleItemVO {

    /** 模块标识 */
    private String id;

    /** 模块名称 */
    private String name;

    /** 模块图标（原始 icon 字段：svg 名 / 图片 / emoji / img:key） */
    private String icon;

    /** 类型：main / addon */
    private String type;

    /** 目录数（M） */
    private int dirs;

    /** 菜单数（C） */
    private int menus;

    /** 按钮权限数（F） */
    private int perms;

    /** 渲染模式：WUJIE / IFRAME */
    private String componentMode;

    /** 排序号 */
    private int sortOrder;
}
