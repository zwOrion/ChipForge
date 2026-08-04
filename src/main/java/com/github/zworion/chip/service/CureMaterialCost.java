package com.github.zworion.chip.service;

import net.minecraft.world.item.Item;

/**
 * 单项固化材料成本。
 *
 * <p>该记录类只描述“需要多少个某种物品”，不直接读取或修改玩家库存。
 * 客户端用它做按钮灰显和成本展示，服务端用同一份规则进行库存二次校验和实际扣除。</p>
 *
 * @param item 需要消耗的物品类型。
 * @param count 需要消耗的数量，必须大于 0。
 */
public record CureMaterialCost(
        Item item,
        int count
) {
    /**
     * 归一化并校验材料成本。
     */
    public CureMaterialCost {
        if (item == null) {
            throw new IllegalArgumentException("item cannot be null");
        }
        if (count <= 0) {
            throw new IllegalArgumentException("count must be positive");
        }
    }
}
