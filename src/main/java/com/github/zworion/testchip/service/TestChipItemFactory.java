package com.github.zworion.testchip.service;

import com.github.zworion.chip.item.ChipItemData;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.registry.ModBlockEntities;
import com.github.zworion.registry.ModItems;
import com.github.zworion.testchip.model.TestChipDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * 测试芯片物品生成工厂。
 *
 * <p>该工厂把 TestChipDefinition 转换成正常芯片方块物品。它只写入芯片 BlockEntity 数据和展示名称，
 * 不创建测试专用芯片物品类型，因此玩家取出的物品仍然走普通芯片放置、编辑、固化和熔毁逻辑。</p>
 */
public final class TestChipItemFactory {
    /**
     * 工具类不允许实例化。
     */
    private TestChipItemFactory() {
    }

    /**
     * 创建服务端发放用测试芯片物品。
     *
     * <p>同一预设每次生成都会写入完全一致的快照和自定义名称组件，从而保证可堆叠。
     * count 只控制返回栈数量，不进入 NBT。</p>
     *
     * @param definition 测试芯片定义。
     * @param count 目标数量，调用方应传 1 或 64。
     * @param registries 当前世界注册表上下文，用于 Minecraft 1.21.11 的 ValueOutput 创建。
     * @return 携带已固化芯片数据的 ItemStack。
     */
    public static ItemStack createStack(TestChipDefinition definition, int count, HolderLookup.Provider registries) {
        ChipSnapshot snapshot = definition.snapshot();
        ItemStack stack = new ItemStack(blockItemForTier(snapshot.tier()));
        stack.setCount(Math.max(1, Math.min(stack.getMaxStackSize(), count)));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable(definition.nameKey()));

        ChipItemData.writeSnapshot(stack, blockEntityTypeForTier(snapshot.tier()), snapshot, registries);
        return stack;
    }

    /**
     * 创建客户端列表展示用物品。
     *
     * <p>预览物品不写 BlockEntity 数据，避免客户端 Screen 在没有世界注册表上下文时构造失败。
     * 点击取出时真正的芯片 NBT 仍由服务端 createStack 生成。</p>
     *
     * @param definition 测试芯片定义。
     * @return 带显示名称的芯片物品预览。
     */
    public static ItemStack createPreviewStack(TestChipDefinition definition) {
        ItemStack stack = new ItemStack(blockItemForTier(definition.snapshot().tier()));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable(definition.nameKey()));
        return stack;
    }

    /**
     * 根据芯片等级选择正常芯片方块物品。
     *
     * @param tier 芯片等级。
     * @return 对应等级的 BlockItem。
     */
    private static BlockItem blockItemForTier(ChipTier tier) {
        return switch (tier) {
            case COPPER -> ModItems.COPPER_LOGIC_CHIP.get();
            case IRON -> ModItems.IRON_LOGIC_CHIP.get();
            case GOLD -> ModItems.GOLD_LOGIC_CHIP.get();
        };
    }

    /**
     * 根据芯片等级选择对应 BlockEntityType。
     *
     * @param tier 芯片等级。
     * @return 对应等级的逻辑芯片 BlockEntityType。
     */
    private static BlockEntityType<?> blockEntityTypeForTier(ChipTier tier) {
        return switch (tier) {
            case COPPER -> ModBlockEntities.COPPER_LOGIC_CHIP.get();
            case IRON -> ModBlockEntities.IRON_LOGIC_CHIP.get();
            case GOLD -> ModBlockEntities.GOLD_LOGIC_CHIP.get();
        };
    }
}
