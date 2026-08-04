package com.github.zworion.chip.block;

import com.github.zworion.chip.codec.ChipNbtCodec;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 逻辑芯片 BlockEntity。
 *
 * <p>该对象承载芯片静态配置快照，并负责把快照写入方块实体 NBT。
 * v0.1.0 后续的编辑、固化、红石计算都会围绕该快照进行；运行时频率窗口等动态数据不应写入这里。</p>
 */
public final class LogicChipBlockEntity extends BlockEntity {
    /**
     * 当前方块实体持有的芯片静态配置。
     *
     * <p>新放置方块会按方块等级创建默认草稿芯片；从存档加载时会由 NBT 覆盖。
     * 修改该字段后必须调用 setChanged，确保 Minecraft 世界保存能落盘。</p>
     */
    private ChipSnapshot snapshot;

    /**
     * 构造逻辑芯片方块实体。
     *
     * @param pos 方块坐标。
     * @param blockState 当前方块状态；用于从 LogicChipBlock 推断芯片等级。
     */
    public LogicChipBlockEntity(BlockPos pos, BlockState blockState) {
        super(typeFor(blockState), pos, blockState);
        this.snapshot = ChipSnapshot.newDraft(tierFor(blockState));
    }

    /**
     * 获取当前芯片快照。
     *
     * @return 当前静态配置快照。
     */
    public ChipSnapshot snapshot() {
        return snapshot;
    }

    /**
     * 替换芯片快照并标记方块实体已变更。
     *
     * @param snapshot 新的芯片静态配置。
     */
    public void setSnapshot(ChipSnapshot snapshot) {
        this.snapshot = snapshot;
        setChanged();
    }

    /**
     * 将芯片静态配置保存到方块实体 NBT。
     *
     * @param output 写入目标；1.21.11 之后 BlockEntity 使用 ValueOutput 代替直接写 CompoundTag。
     */
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        /*
         * 芯片 schema 直接写入 BlockEntity 自定义 NBT 根部。
         * 字段名由 ChipNbtKeys 集中维护，避免 BlockEntity 层产生第二套持久化结构。
         */
        output.store(ChipNbtCodec.write(snapshot));
    }

    /**
     * 从方块实体 NBT 恢复芯片静态配置。
     *
     * @param input 读取来源；1.21.11 之后 BlockEntity 使用 ValueInput 代替直接读 CompoundTag。
     */
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        snapshot = ChipNbtCodec.readOrNewDraft(input, tierFor(getBlockState()));
    }

    /**
     * 根据方块状态推断芯片等级。
     *
     * @param blockState 当前方块状态。
     * @return LogicChipBlock 声明的等级；异常状态下安全降级为初级芯片。
     */
    private static ChipTier tierFor(BlockState blockState) {
        if (blockState.getBlock() instanceof LogicChipBlock logicChipBlock) {
            return logicChipBlock.tier();
        }
        return ChipTier.BASIC;
    }

    /**
     * 根据方块状态选择对应 BlockEntityType。
     *
     * @param blockState 当前方块状态。
     * @return 与芯片等级匹配的已注册 BlockEntityType。
     */
    private static BlockEntityType<?> typeFor(BlockState blockState) {
        return switch (tierFor(blockState)) {
            case BASIC -> ModBlockEntities.BASIC_LOGIC_CHIP.get();
            case ADVANCED -> ModBlockEntities.ADVANCED_LOGIC_CHIP.get();
            case ELITE -> ModBlockEntities.ELITE_LOGIC_CHIP.get();
        };
    }
}
