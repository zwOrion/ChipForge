package com.github.zworion.config;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 服务端配置定义与加载缓存。
 *
 * <p>NeoForge 的配置值在配置卸载阶段不可读取，因此这里通过 onLoad 只在 Loading/Reloading 阶段刷新静态缓存。
 * 业务代码应读取缓存后的字段，而不是直接访问 ModConfigSpec.Value。</p>
 */
public final class Config {
    /**
     * NeoForge 配置构造器。
     *
     * <p>该对象只在类加载期用于声明配置项，构建 SPEC 后不应再被业务代码直接使用。</p>
     */
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /**
     * 运行时状态定期落盘间隔，单位为秒。
     *
     * <p>默认 30 秒，对应需求中的“脏标记 + 定期落盘”。范围限制为 1 到 3600，避免配置错误导致每 Tick 写盘或长时间不落盘。</p>
     */
    private static final ModConfigSpec.IntValue RUNTIME_SAVE_INTERVAL_SECONDS = BUILDER
            .comment("Runtime state save interval in seconds.")
            .defineInRange("runtime.save_interval_seconds", 30, 1, 3600);

    /**
     * NeoForge server.toml 配置规格。
     */
    public static final ModConfigSpec SPEC = BUILDER.build();

    /**
     * 运行时状态保存间隔缓存值，单位为秒。
     */
    public static int runtimeSaveIntervalSeconds;

    /**
     * 工具类不允许实例化。
     */
    private Config() {
    }

    /**
     * 在配置加载或重载时刷新静态缓存。
     *
     * @param event NeoForge 配置生命周期事件；只有 Loading 和 Reloading 阶段允许安全读取配置值。
     */
    public static void onLoad(final ModConfigEvent event) {
        if (!(event instanceof ModConfigEvent.Loading || event instanceof ModConfigEvent.Reloading)) {
            return;
        }
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }
        runtimeSaveIntervalSeconds = RUNTIME_SAVE_INTERVAL_SECONDS.get();
    }
}
