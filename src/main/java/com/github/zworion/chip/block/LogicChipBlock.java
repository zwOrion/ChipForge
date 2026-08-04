package com.github.zworion.chip.block;

import com.github.zworion.chip.model.ChipTier;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jetbrains.annotations.Nullable;

/**
 * 逻辑芯片方块。
 *
 * <p>该方块是 v0.1.0 单芯片生命周期的物理载体。当前阶段只负责暴露芯片等级、
 * 创建对应 BlockEntity，以及保持普通模型渲染；编辑 GUI、红石输入输出和熔毁交互会在 5.2/5.3 阶段接入。</p>
 */
public final class LogicChipBlock extends BaseEntityBlock {
    /**
     * BaseEntityBlock 所需的序列化 Codec。
     *
     * <p>当前方块实例通过注册表按等级创建，不依赖方块状态 Codec 还原等级；这里保留 Codec 是为了满足
     * Minecraft 方块基类约束。真正的等级来源仍以注册出的具体方块实例为准。</p>
     */
    public static final MapCodec<LogicChipBlock> CODEC = simpleCodec(properties -> new LogicChipBlock(ChipTier.BASIC, properties));

    /**
     * 该方块代表的芯片等级。
     *
     * <p>等级决定默认芯片快照、复杂度上限和后续运行时频率上限；一个方块实例只对应一个固定等级。</p>
     */
    private final ChipTier tier;

    /**
     * 构造逻辑芯片方块。
     *
     * @param tier 芯片等级。
     * @param properties 方块属性，包括硬度、爆炸抗性和采集工具要求。
     */
    public LogicChipBlock(ChipTier tier, BlockBehaviour.Properties properties) {
        super(properties);
        this.tier = tier;
    }

    /**
     * 返回方块 Codec。
     *
     * @return BaseEntityBlock 序列化所需 Codec。
     */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /**
     * 获取该方块固定绑定的芯片等级。
     *
     * @return 芯片等级。
     */
    public ChipTier tier() {
        return tier;
    }

    /**
     * 创建逻辑芯片 BlockEntity。
     *
     * @param pos 方块坐标。
     * @param state 当前方块状态。
     * @return 绑定当前芯片等级的 BlockEntity。
     */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogicChipBlockEntity(pos, state);
    }

    /**
     * 指定芯片方块使用普通方块模型渲染。
     *
     * @param state 当前方块状态。
     * @return 始终返回 MODEL，让 blockstates/models 中的资源生效。
     */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * 判断该方块是否提供模拟信号。
     *
     * <p>红石输出行为会在 5.3 接入；当前注册阶段明确返回 false，避免玩家误以为芯片已能驱动红石。</p>
     *
     * @param state 当前方块状态。
     * @return 当前阶段固定为 false。
     */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return false;
    }

    /**
     * 当前阶段不提供红石输出强度。
     *
     * @param state 当前方块状态。
     * @param level 方块读取视图。
     * @param pos 方块坐标。
     * @param direction 查询方向。
     * @return 固定返回 0。
     */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.core.Direction direction) {
        return 0;
    }
}
