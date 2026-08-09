package com.github.zworion.chip.item;

import com.github.zworion.chip.codec.ChipNbtCodec;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipTier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.Optional;

/**
 * 芯片方块物品数据组件读写工具。
 *
 * <p>芯片被挖掘掉落、测试芯片箱发放、后续复制/工坊生成都会把 ChipSnapshot 写入方块物品的
 * BlockEntity 数据组件。该类集中处理写入和读取，避免各模块各自拼装组件结构，导致物品堆叠、
 * 放置恢复和 NBT 迁移行为不一致。</p>
 */
public final class ChipItemData {
    /**
     * 工具类不允许实例化。
     */
    private ChipItemData() {
    }

    /**
     * 将芯片快照写入方块物品的 BlockEntity 数据组件。
     *
     * <p>写入仍使用原版 BlockItem.setBlockEntityData，让组件结构包含 Minecraft 需要的方块实体 id。
     * 后续放置恢复时再从同一个组件中读取芯片领域字段。</p>
     *
     * @param stack 目标芯片方块物品。
     * @param blockEntityType 对应等级的芯片 BlockEntityType。
     * @param snapshot 要写入的芯片快照。
     * @param registries 当前世界注册表上下文。
     */
    public static void writeSnapshot(ItemStack stack, BlockEntityType<?> blockEntityType, ChipSnapshot snapshot, HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.store(ChipNbtCodec.write(snapshot));
        BlockItem.setBlockEntityData(stack, blockEntityType, output);
    }

    /**
     * 从芯片方块物品的 BlockEntity 数据组件读取芯片快照。
     *
     * <p>该方法只在组件存在时读取；没有组件代表普通空白芯片物品，应由调用方保持默认新草稿。
     * 读取失败会复用 ChipNbtCodec 的安全降级策略，避免损坏物品导致放置崩溃。</p>
     *
     * @param stack 待读取的芯片方块物品。
     * @param fallbackTier 数据损坏时使用的安全芯片等级。
     * @return 读取到的芯片快照；没有 BlockEntity 数据组件时返回空。
     */
    public static Optional<ChipSnapshot> readSnapshot(ItemStack stack, ChipTier fallbackTier) {
        TypedEntityData<BlockEntityType<?>> blockEntityData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return readSnapshot(blockEntityData, fallbackTier);
    }

    /**
     * 从已解析出的方块实体数据组件读取芯片快照。
     *
     * <p>拆出该方法是为了让单元测试可以避开完整 Minecraft/FML 启动，仅验证 1.21.11 的
     * TypedEntityData 组件结构能够正确剥离原版 id 字段并还原芯片领域 NBT。</p>
     *
     * @param blockEntityData 方块实体数据组件；为空时代表物品没有携带芯片快照。
     * @param fallbackTier 数据损坏时使用的安全芯片等级。
     * @return 读取到的芯片快照；没有 BlockEntity 数据组件时返回空。
     */
    static Optional<ChipSnapshot> readSnapshot(TypedEntityData<?> blockEntityData, ChipTier fallbackTier) {
        if (blockEntityData == null) {
            return Optional.empty();
        }
        CompoundTag tag = blockEntityData.copyTagWithoutId();
        return Optional.of(ChipNbtCodec.readOrNewDraft(tag, fallbackTier));
    }
}
