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
     * 铜基芯片：适合最小规模组合逻辑，20 Tick 窗口有效输入激活上限为 5 次。
     */
    COPPER("copper", "铜基芯片", 20, 5, 3),

    /**
     * 铁基芯片：承载中等复杂度逻辑，20 Tick 窗口有效输入激活上限为 10 次。
     */
    IRON("iron", "铁基芯片", 50, 10, 5),

    /**
     * 金基芯片：承载高复杂度逻辑，20 Tick 窗口有效输入激活上限为 20 次。
     */
    GOLD("gold", "金基芯片", 120, 20, 8);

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
     * 该等级在 20 Tick 窗口内最多可处理的有效输入激活次数。
     */
    private final int pulsePerSecondLimit;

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
     * @param pulsePerSecondLimit 20 Tick 窗口内有效输入激活上限。
     * @param safeCureCount 安全固化次数。
     */
    ChipTier(String serializedName, String displayName, int complexityLimit, int pulsePerSecondLimit, int safeCureCount) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.complexityLimit = complexityLimit;
        this.pulsePerSecondLimit = pulsePerSecondLimit;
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
     * 获取 20 Tick 窗口内有效输入激活上限。
     *
     * @return 最近 20 Tick 内最多可处理的 0 到有效电平激活次数。
     */
    public int pulsePerSecondLimit() {
        return pulsePerSecondLimit;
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
     * @param value NBT/JSON 中读取到的等级字符串，兼容稳定名称和当前枚举名。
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
