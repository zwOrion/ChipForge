package com.github.zworion.chip.model;

import java.util.Objects;

/**
 * 熔毁芯片保留的最小回收元数据。
 *
 * <p>芯片进入 BURNT 状态后，原有逻辑图、面配置、名称、阈值等可恢复数据必须清空。
 * 回收站只依赖这里的等级、最后复杂度和熔毁原因计算产出。</p>
 *
 * @param tier 熔毁前芯片等级。
 * @param complexity 最后一次固化时的复杂度。
 * @param burnReason 芯片熔毁原因。
 */
public record BurntChipMetadata(
        ChipTier tier,
        int complexity,
        BurnReason burnReason
) {
    /**
     * 校验熔毁元数据的基础约束。
     */
    public BurntChipMetadata {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(burnReason, "burnReason");
        if (complexity < 0) {
            throw new IllegalArgumentException("complexity must be non-negative");
        }
    }
}
