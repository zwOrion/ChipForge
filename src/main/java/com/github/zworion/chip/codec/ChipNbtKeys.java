package com.github.zworion.chip.codec;

/**
 * 芯片 NBT 字段名常量。
 *
 * <p>字段名是存档兼容边界，发布后不能随意重命名。需要改名时必须通过 migration 包提供迁移逻辑。</p>
 */
public final class ChipNbtKeys {
    /**
     * 当前芯片 NBT schema 版本。
     */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * NBT 根节点中的 schema 版本字段。
     */
    public static final String SCHEMA_VERSION = "schemaVersion";

    /**
     * 芯片唯一 UUID 字段。
     */
    public static final String CHIP_ID = "chipId";

    /**
     * 芯片等级字段。
     */
    public static final String TIER = "tier";

    /**
     * 芯片生命周期状态字段。
     */
    public static final String STATUS = "status";

    /**
     * 玩家自定义芯片名称字段。
     */
    public static final String NAME = "name";

    /**
     * 全局红石阈值字段，正常芯片合法值为 1-15。
     */
    public static final String THRESHOLD = "threshold";

    /**
     * 芯片已固化次数字段。
     */
    public static final String CURE_COUNT = "cureCount";

    /**
     * 最后一次固化复杂度字段。
     */
    public static final String LAST_SEALED_COMPLEXITY = "lastSealedComplexity";

    /**
     * 六面配置字段。
     */
    public static final String FACES = "faces";

    /**
     * 芯片内部逻辑图字段。
     */
    public static final String GRAPH = "graph";

    /**
     * 熔毁芯片 metadata 字段。
     */
    public static final String METADATA = "metadata";

    /**
     * 熔毁前最后固化复杂度字段。
     */
    public static final String COMPLEXITY = "complexity";

    /**
     * 熔毁原因字段。
     */
    public static final String BURN_REASON = "burnReason";

    /**
     * 常量类不允许实例化。
     */
    private ChipNbtKeys() {
    }
}
