package com.github.zworion.chip.item;

import com.github.zworion.chip.block.LogicChipBlockEntity;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * 芯片旋转工具物品。
 *
 * <p>该工具负责把逻辑芯片的六面配置和内部逻辑图中的外部 pin 引用一起按玩家点击的面顺时针轮转。
 * 它是芯片物理朝向调整的专用入口，避免玩家为了换个面朝向不得不重画整块芯片，同时确保旋转后
 * GUI 显示的输入/输出面仍然和内部电路实际连接的物理引脚一致。</p>
 */
public final class ChipRotationToolItem extends Item {
    /**
     * 构造芯片旋转工具。
     *
     * @param properties 物品属性，包括堆叠上限和其他基础约束。
     */
    public ChipRotationToolItem(Properties properties) {
        super(properties);
    }

    /**
     * 对指定芯片执行一次六面顺时针旋转。
     *
     * <p>旋转以玩家点击到的方块面为视角基准：点击哪一面，就把那一面与对向面视为旋转轴。
     * 已固化芯片会在旋转后立即恢复输出，草稿芯片只更新 NBT 中的面配置。</p>
     *
     * @param level 当前世界。
     * @param pos 目标芯片坐标。
     * @param clickedFace 玩家点击到的方块面。
     * @return 成功时返回已处理；目标不是芯片或芯片已熔毁时交给其他交互链路。
     */
    public InteractionResult rotateOnChip(Level level, BlockPos pos, Direction clickedFace) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof LogicChipBlockEntity chipBlockEntity)) {
            return InteractionResult.PASS;
        }

        ChipSnapshot snapshot = chipBlockEntity.snapshot();
        if (snapshot.status() == ChipStatus.BURNT) {
            return InteractionResult.PASS;
        }

        chipBlockEntity.setSnapshot(snapshot.rotatedFaces(clickedFace));
        if (chipBlockEntity.refreshOutputAfterConfigurationChange(level)) {
            notifyOutputNeighbors(level, pos);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * 通知芯片自身和六个相邻方块重新读取红石信号。
     *
     * <p>旋转后外部引脚可能从“输入”变成“输出”或反过来，因此必须主动推一轮邻居更新，
     * 让原版红石网络立刻读取新的物理面配置。</p>
     *
     * @param level 服务端世界。
     * @param pos 芯片坐标。
     */
    private static void notifyOutputNeighbors(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.updateNeighborsAt(pos, serverLevel.getBlockState(pos).getBlock());
        for (Direction direction : Direction.values()) {
            serverLevel.updateNeighborsAt(pos.relative(direction), serverLevel.getBlockState(pos).getBlock());
        }
    }
}
