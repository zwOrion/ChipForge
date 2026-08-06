package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片寿命熔毁策略测试。
 *
 * <p>这些测试固定安全固化次数和超限概率表，避免后续调整固化流程时改变“第几次超限对应多少概率”的需求语义。</p>
 */
class LifetimeBurnPolicyTest {
    /**
     * 各等级安全固化次数以内不应进入寿命熔毁概率判定。
     */
    @Test
    void cureCountsWithinSafeLimitHaveZeroBurnChance() {
        assertEquals(0.0D, LifetimeBurnPolicy.burnChance(ChipTier.COPPER, ChipTier.COPPER.safeCureCount()));
        assertEquals(0.0D, LifetimeBurnPolicy.burnChance(ChipTier.IRON, ChipTier.IRON.safeCureCount()));
        assertEquals(0.0D, LifetimeBurnPolicy.burnChance(ChipTier.GOLD, ChipTier.GOLD.safeCureCount()));
        assertFalse(LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, ChipTier.COPPER.safeCureCount(), 0.0D));
    }

    /**
     * 第 1 到第 5 次超限应分别匹配需求中的固定概率表。
     */
    @Test
    void excessCureCountsUseConfiguredChanceTable() {
        assertEquals(0.10D, chanceForBasicExcess(1));
        assertEquals(0.20D, chanceForBasicExcess(2));
        assertEquals(0.40D, chanceForBasicExcess(3));
        assertEquals(0.80D, chanceForBasicExcess(4));
        assertEquals(0.95D, chanceForBasicExcess(5));
        assertEquals(0.95D, chanceForBasicExcess(9));
    }

    /**
     * 随机数严格小于概率才会熔毁，等于概率边界时不熔毁。
     */
    @Test
    void burnUsesHalfOpenProbabilityRange() {
        int firstExcessCureCount = ChipTier.COPPER.safeCureCount() + 1;

        assertTrue(LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, firstExcessCureCount, 0.099D));
        assertFalse(LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, firstExcessCureCount, 0.10D));
        assertFalse(LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, firstExcessCureCount, 1.0D));
    }

    /**
     * 负固化次数和非法随机数应被拒绝，防止调用方把异常状态静默折算成概率。
     */
    @Test
    void invalidInputsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> LifetimeBurnPolicy.excessCount(ChipTier.COPPER, -1));
        assertThrows(IllegalArgumentException.class, () -> LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, 4, -0.01D));
        assertThrows(IllegalArgumentException.class, () -> LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, 4, 1.01D));
        assertThrows(IllegalArgumentException.class, () -> LifetimeBurnPolicy.shouldBurn(ChipTier.COPPER, 4, Double.NaN));
    }

    /**
     * 根据铜基芯片安全次数换算指定超限序号的概率。
     *
     * @param excessCount 第几次超过安全固化次数。
     * @return 对应寿命熔毁概率。
     */
    private static double chanceForBasicExcess(int excessCount) {
        return LifetimeBurnPolicy.burnChance(ChipTier.COPPER, ChipTier.COPPER.safeCureCount() + excessCount);
    }
}
