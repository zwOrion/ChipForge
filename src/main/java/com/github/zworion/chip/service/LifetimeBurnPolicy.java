package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipTier;

/**
 * 芯片固化寿命熔毁策略。
 *
 * <p>该类只表达“固化次数超过安全次数后，对应第几次超限有多少熔毁概率”的纯规则。
 * 它不读取玩家库存、不修改 BlockEntity，也不直接生成随机数，方便服务端流程和单元测试共用同一套概率表。</p>
 */
public final class LifetimeBurnPolicy {
    /**
     * 第 1 次超过安全固化次数时的熔毁概率。
     */
    private static final double FIRST_EXCESS_CHANCE = 0.10D;

    /**
     * 第 2 次超过安全固化次数时的熔毁概率。
     */
    private static final double SECOND_EXCESS_CHANCE = 0.20D;

    /**
     * 第 3 次超过安全固化次数时的熔毁概率。
     */
    private static final double THIRD_EXCESS_CHANCE = 0.40D;

    /**
     * 第 4 次超过安全固化次数时的熔毁概率。
     */
    private static final double FOURTH_EXCESS_CHANCE = 0.80D;

    /**
     * 第 5 次及以后超过安全固化次数时的固定熔毁概率。
     */
    private static final double FIFTH_AND_LATER_EXCESS_CHANCE = 0.95D;

    /**
     * 随机数下界，服务端 RandomSource.nextDouble 会生成包含 0 且不包含 1 的值。
     */
    private static final double MIN_RANDOM_ROLL = 0.0D;

    /**
     * 随机数上界；为了测试边界表达清晰，这里允许传入 1.0 作为“不命中任何小于 1 概率”的值。
     */
    private static final double MAX_RANDOM_ROLL = 1.0D;

    /**
     * 工具类不允许实例化。
     */
    private LifetimeBurnPolicy() {
    }

    /**
     * 计算本次固化后的寿命熔毁概率。
     *
     * @param tier 芯片等级，用于读取安全固化次数。
     * @param cureCountAfterSeal 本次固化完成后的固化次数。
     * @return 熔毁概率，范围为 0.0-0.95；未超过安全次数时返回 0。
     */
    public static double burnChance(ChipTier tier, int cureCountAfterSeal) {
        int excessCount = excessCount(tier, cureCountAfterSeal);
        return switch (excessCount) {
            case 0 -> 0.0D;
            case 1 -> FIRST_EXCESS_CHANCE;
            case 2 -> SECOND_EXCESS_CHANCE;
            case 3 -> THIRD_EXCESS_CHANCE;
            case 4 -> FOURTH_EXCESS_CHANCE;
            default -> FIFTH_AND_LATER_EXCESS_CHANCE;
        };
    }

    /**
     * 判断指定随机数是否触发寿命熔毁。
     *
     * <p>服务端应在完成材料扣除和固化次数递增后调用本方法。
     * 当随机数严格小于概率时触发熔毁，等于概率边界时不触发，保证概率区间为 [0, chance)。</p>
     *
     * @param tier 芯片等级。
     * @param cureCountAfterSeal 本次固化完成后的固化次数。
     * @param randomRoll 0.0-1.0 范围内的随机数。
     * @return 命中寿命熔毁概率时返回 true。
     */
    public static boolean shouldBurn(ChipTier tier, int cureCountAfterSeal, double randomRoll) {
        requireRandomRollInRange(randomRoll);
        return randomRoll < burnChance(tier, cureCountAfterSeal);
    }

    /**
     * 计算本次固化属于第几次超过安全次数。
     *
     * @param tier 芯片等级。
     * @param cureCountAfterSeal 本次固化完成后的固化次数。
     * @return 未超过安全次数时返回 0；第一次超过返回 1，以此类推。
     */
    public static int excessCount(ChipTier tier, int cureCountAfterSeal) {
        if (cureCountAfterSeal < 0) {
            throw new IllegalArgumentException("cureCountAfterSeal must be non-negative");
        }
        return Math.max(0, cureCountAfterSeal - tier.safeCureCount());
    }

    /**
     * 校验随机数位于概率判定允许范围内。
     *
     * @param randomRoll 待校验随机数。
     */
    private static void requireRandomRollInRange(double randomRoll) {
        if (Double.isNaN(randomRoll) || randomRoll < MIN_RANDOM_ROLL || randomRoll > MAX_RANDOM_ROLL) {
            throw new IllegalArgumentException("randomRoll must be between 0.0 and 1.0");
        }
    }
}
