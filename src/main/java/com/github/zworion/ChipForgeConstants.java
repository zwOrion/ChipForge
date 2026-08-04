package com.github.zworion;

/**
 * 项目级 schema 版本常量集合。
 *
 * <p>这些版本号用于跨阶段数据迁移判断，不应和模组发布版本混用。
 * 当 NBT、逻辑图、模板或运行时 SavedData 的结构发生不兼容变更时，只递增对应数据域的 schema。</p>
 */
public final class ChipForgeConstants {
    /**
     * 芯片 BlockEntity NBT 当前 schema 版本。
     */
    public static final int CHIP_SCHEMA_VERSION = 1;

    /**
     * 芯片内部逻辑图当前 schema 版本。
     */
    public static final int LOGIC_GRAPH_SCHEMA_VERSION = 1;

    /**
     * v0.2.0 模板 JSON 当前 schema 版本。
     */
    public static final int TEMPLATE_SCHEMA_VERSION = 1;

    /**
     * 全局运行时 SavedData 当前 schema 版本。
     */
    public static final int RUNTIME_DATA_SCHEMA_VERSION = 1;

    /**
     * 工具类不允许实例化。
     */
    private ChipForgeConstants() {
    }
}
