package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipTier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * v0.1.0 芯片固化材料成本表。
 *
 * <p>当前阶段尚未引入自定义工艺材料，因此先使用原版材料表达两类成本：
 * 等级外壳材料体现芯片等级，红石粉体现内部逻辑复杂度。后续自定义材料和芯片工坊上线时，
 * 应优先调整本类，而不是在 GUI、payload 或菜单中分散写死成本。</p>
 */
public final class CuringCosts {
    /**
     * 每份红石粉承载的复杂度单位。
     *
     * <p>红石粉数量按 {@code ceil(complexity / 5)} 计算，复杂度为 0 时仍收取 1 份基础逻辑材料，
     * 避免空草稿固化完全无成本。</p>
     */
    private static final int COMPLEXITY_PER_REDSTONE = 5;

    /**
     * 成本表不允许实例化。
     */
    private CuringCosts() {
    }

    /**
     * 计算指定等级和复杂度的固化材料成本。
     *
     * @param tier 芯片等级，决定外壳材料类型。
     * @param complexity 当前逻辑图复杂度，决定红石粉数量。
     * @return 按展示和扣除顺序排列的材料成本列表。
     */
    public static List<CureMaterialCost> forTierAndComplexity(ChipTier tier, int complexity) {
        if (complexity < 0) {
            throw new IllegalArgumentException("complexity must be non-negative");
        }
        return List.of(
                new CureMaterialCost(shellItem(tier), 1),
                new CureMaterialCost(Items.REDSTONE, redstoneCount(complexity))
        );
    }

    /**
     * 获取等级外壳材料。
     *
     * @param tier 芯片等级。
     * @return 该等级固化时消耗的原版外壳材料。
     */
    private static Item shellItem(ChipTier tier) {
        return switch (tier) {
            case BASIC -> Items.COPPER_INGOT;
            case ADVANCED -> Items.IRON_INGOT;
            case ELITE -> Items.GOLD_INGOT;
        };
    }

    /**
     * 根据复杂度计算红石粉数量。
     *
     * @param complexity 当前逻辑复杂度。
     * @return 至少为 1 的红石粉消耗数量。
     */
    private static int redstoneCount(int complexity) {
        return Math.max(1, Math.ceilDiv(complexity, COMPLEXITY_PER_REDSTONE));
    }
}
