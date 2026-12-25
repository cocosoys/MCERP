package com.github.cocosoys.mc.mcerp.i18n;

import com.github.cocosoys.mc.soyshttpovermc.i18n.I18n;
import com.github.cocosoys.mc.soyshttpovermc.spi.Platforms;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * MCERP 国际化门面：桥接主插件 SOYSHTTPOverMC 的 {@link I18n} 机制。
 *
 * <p><b>注册</b>：{@link #register(JavaPlugin)} 在 {@code onEnable} 时调用——
 * 把 {@code resources/language/zh_cn.yml} 与 {@code resources/language/en_us.yml}
 * 释放到 {@code plugins/MCERP/language/}（已存在不覆盖），再经主插件
 * {@link I18n#registerLanguageSource} 以<b>语言模板模式</b>（{@code language=""}，
 * {@code source=<语言目录>/{0}.yml}）注册为单个模板源，加载时由 SOYS 把 {@code {0}}
 * 替换为当前语言代码读取对应文件并合并进默认作用域。这样避免同一 name 登记两次产生
 * 重复源记录与重复注册日志。实际生效语言由主插件配置 {@code soys.i18n.language}
 * 决定，未配置时默认 zh_cn。</p>
 *
 * <p><b>取值</b>：{@link #t(String, String, Object...)} 直接委托 {@link I18n#t}，
 * key 统一 {@code mcerp.} 前缀避免与主插件默认作用域键冲突；未命中 key 时回退
 * fallback（即内联中文原文），天然兜底。</p>
 */
public final class McerpI18n {

    /** 语言源名称（/soyshttp lang sources 展示用） */
    private static final String SOURCE_NAME = "mcerp";
    /** 语言源描述 */
    private static final String SOURCE_DESC = "MCERP 消息";
    /** 简体中文语言代码 */
    private static final String LANGUAGE_ZH_CN = "zh_cn";
    /** 英文语言代码 */
    private static final String LANGUAGE_EN_US = "en_us";

    private McerpI18n() {
    }

    /**
     * 注册 MCERP 语言包到主插件语言资源包：语言包按单模板源注册一次，
     * 覆盖 zh_cn 与 en_us（后续新增 {@code language/<code>.yml} 也无需再改代码）。
     *
     * @param plugin MCERP 主类（用于释放语言资源 + 定位语言文件夹）
     */
    public static void register(JavaPlugin plugin) {
        if (plugin == null) {
            return;
        }
        // 1. 释放 jar 内语言资源 → plugins/MCERP/language/<语言>.yml（已存在则不覆盖，保留用户修改）
        saveResourceQuietly(plugin, "language/" + LANGUAGE_ZH_CN + ".yml");
        saveResourceQuietly(plugin, "language/" + LANGUAGE_EN_US + ".yml");
        // 2. 注册单个语言模板源：source 含 {0} 占位符且 language 为空，
        //    SOYS LanguageSource.resolveLocal 替换 {0} 后按绝对文件路径读取 <dir>/<语言>.yml
        File folder = new File(plugin.getDataFolder(), "language");
        String pattern = new File(folder, "{0}.yml").getAbsolutePath();
        I18n.registerLanguageSource(Platforms.getOrNull(), SOURCE_NAME, SOURCE_DESC, "", pattern);
    }

    /**
     * 释放 jar 内语言资源：目标文件已存在时直接跳过（避免 Bukkit saveResource 打
     * "already exists" WARN 日志）；jar 中不存在该资源时静默跳过，不阻断启用流程。
     *
     * @param plugin   主类
     * @param resource jar 内资源路径（如 {@code language/en_us.yml}）
     */
    private static void saveResourceQuietly(JavaPlugin plugin, String resource) {
        if (new File(plugin.getDataFolder(), resource).isFile()) {
            return;
        }
        try {
            plugin.saveResource(resource, false);
        } catch (IllegalArgumentException e) {
            // jar 内无该资源（异常情况）：跳过释放，后续注册仍可用已存在的文件
        }
    }

    /**
     * 取翻译文本（默认作用域，key 须带 mcerp. 前缀）；未命中回退 fallback。
     *
     * @param key      i18n 键（如 {@code mcerp.user.not-found}）
     * @param fallback 回退文本（内联中文原文，未命中/语言包未加载时使用）
     * @param args     {@code {0} {1}...} 占位符参数
     */
    public static String t(String key, String fallback, Object... args) {
        return I18n.t(key, fallback, args);
    }
}
