package com.github.zworion.chip.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * 芯片等级定义。
 *
 * <p>等级同时决定编辑复杂度上限、输入信号脉冲承载能力和安全固化次数。
 * 这些值属于玩法平衡与存档兼容核心数据，调整时必须同步需求文档、迁移策略和测试用例。</p>
 */
public enum ChipTier {
    /**
     * 初级芯片：适合最小规模组合逻辑，频率上限为 20 次输入脉冲/秒。
     */
    BASIC("basic", "初级芯片", 20, 20, 3),

    /**
     * 中级芯片：承载中等复杂度逻辑，频率上限为 80 次输入脉冲/秒。
     */
    ADVANCED("advanced", "中级芯片", 50, 80, 5),

    /**
     * 高级芯片：承载高复杂度逻辑，频率上限为 200 次输入脉冲/秒。
     */
    ELITE("elite", "高级芯片", 120, 200, 8);

    /**
     * 稳定持久化名称。
     *
     * <p>NBT 和 JSON 中优先写入该值，避免枚举名重构直接破坏历史数据读取。</p>
     */
    private final String serializedName;

    /**
     * 中文展示名称，用于 GUI、日志和调试信息。
     */
    private final String displayName;

    /**
     * 该等级允许固化的最大逻辑复杂度。
     */
    private final int complexityLimit;

    /**
     * 该等级每秒最多可处理的独立输入信号脉冲数。
     */
    private final int pulsePerSecondLimit;

    /**
     * 该等级每 Tick 平均输入脉冲上限。
     *
     * <p>按需求统一由“频率上限 ÷ 20”向下取整得到，超频判断使用窗口平均值大于该上限。</p>
     */
    private final int pulsePerTickLimit;

    /**
     * 不触发生命概率判定的安全固化次数。
     */
    private final int safeCureCount;

    /**
     * 构造芯片等级定义。
     *
     * @param serializedName 稳定持久化名称。
     * @param displayName 中文展示名称。
     * @param complexityLimit 复杂度上限。
     * @param pulsePerSecondLimit 每秒输入信号脉冲上限。
     * @param safeCureCount 安全固化次数。
     */
    ChipTier(String serializedName, String displayName, int complexityLimit, int pulsePerSecondLimit, int safeCureCount) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.complexityLimit = complexityLimit;
        this.pulsePerSecondLimit = pulsePerSecondLimit;
        this.pulsePerTickLimit = Math.floorDiv(pulsePerSecondLimit, 20);
        this.safeCureCount = safeCureCount;
    }

    /**
     * 获取稳定持久化名称。
     *
     * @return 用于 NBT/JSON 的小写稳定名称。
     */
    public String serializedName() {
        return serializedName;
    }

    /**
     * 获取中文展示名称。
     *
     * @return 面向玩家和日志的中文名称。
     */
    public String displayName() {
        return displayName;
    }

    /**
     * 获取复杂度上限。
     *
     * @return 该等级允许固化的最大复杂度。
     */
    public int complexityLimit() {
        return complexityLimit;
    }

    /**
     * 获取每秒输入脉冲上限。
     *
     * @return 每秒最多可处理的独立输入信号脉冲数。
     */
    public int pulsePerSecondLimit() {
        return pulsePerSecondLimit;
    }

    /**
     * 获取每 Tick 平均输入脉冲上限。
     *
     * @return 超频窗口平均值的比较上限。
     */
    public int pulsePerTickLimit() {
        return pulsePerTickLimit;
    }

    /**
     * 获取安全固化次数。
     *
     * @return 不触发生命概率判定的固化次数上限。
     */
    public int safeCureCount() {
        return safeCureCount;
    }

    /**
     * 从持久化字符串恢复芯片等级。
     *
     * @param value NBT/JSON 中读取到的等级字符串，兼容稳定名称和历史枚举名。
     * @return 匹配到的芯片等级；无法识别时返回空，调用方负责安全降级或拒绝加载。
     */
    public static Optional<ChipTier> fromSerializedName(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(tier -> tier.serializedName.equalsIgnoreCase(value) || tier.name().equalsIgnoreCase(value))
                .findFirst();
    }
}
