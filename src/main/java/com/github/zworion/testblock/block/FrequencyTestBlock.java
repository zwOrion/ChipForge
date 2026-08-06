package com.github.zworion.testblock.block;

import com.github.zworion.testblock.menu.FrequencyTestMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 频率测试方块。
 *
 * <p>该方块是开发期手工验收工具，只通过创造模式物品栏提供。它不需要外部输入，
 * 会按 BlockEntity 配置向六个方向输出同一红石强度，用于验证芯片输入频率窗口和超频熔毁。</p>
 */
public final class FrequencyTestBlock extends BaseEntityBlock {
    /**
     * BaseEntityBlock 所需的序列化 Codec。
     *
     * <p>测试方块没有构造参数，因此可以直接通过 simpleCodec 还原。</p>
     */
    public static final MapCodec<FrequencyTestBlock> CODEC = simpleCodec(FrequencyTestBlock::new);

    /**
     * 方块当前是否处于输出 Tick。
     *
     * <p>该属性只承担视觉模型选择和红石查询缓存职责；频率、强度等可配置数据保存在 BlockEntity 中。</p>
     */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    /**
     * 构造频率测试方块。
     *
     * @param properties 方块基础属性。
     */
    public FrequencyTestBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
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
     * 注册测试方块视觉状态。
     *
     * @param builder 方块状态定义构建器。
     */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    /**
     * 创建频率测试方块实体。
     *
     * @param pos 方块坐标。
     * @param state 当前方块状态。
     * @return 新的频率测试 BlockEntity。
     */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FrequencyTestBlockEntity(pos, state);
    }

    /**
     * 提供服务端 Tick 函数。
     *
     * @param level 当前世界。
     * @param state 当前方块状态。
     * @param blockEntityType 当前方块实体类型。
     * @return 服务端 ticker；客户端不执行输出调度。
     */
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return (tickerLevel, pos, tickerState, blockEntity) -> {
            if (blockEntity instanceof FrequencyTestBlockEntity frequencyTestBlockEntity) {
                FrequencyTestBlockEntity.serverTick(tickerLevel, pos, tickerState, frequencyTestBlockEntity);
            }
        };
    }

    /**
     * 处理玩家手持物品右键测试方块。
     *
     * @param stack 玩家手持物品。
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @param hand 交互手。
     * @param hit 命中信息。
     * @return 成功打开 GUI 时返回成功。
     */
    @Override
    protected InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return openSettings(level, pos, player);
    }

    /**
     * 处理玩家空手右键测试方块。
     *
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @param hit 命中信息。
     * @return 成功打开 GUI 时返回成功。
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openSettings(level, pos, player);
    }

    /**
     * 打开频率测试方块设置界面。
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @return 已处理时返回成功。
     */
    private static InteractionResult openSettings(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof FrequencyTestBlockEntity blockEntity)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inventory, menuPlayer) -> FrequencyTestMenu.server(containerId, inventory, pos, blockEntity),
                            Component.translatable("screen.chipforge.frequency_test_block")
                    ),
                    buffer -> {
                        buffer.writeBlockPos(pos);
                        buffer.writeVarInt(blockEntity.frequencyPerWindow());
                        buffer.writeVarInt(blockEntity.outputStrength());
                    }
            );
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * 指定测试方块使用普通模型渲染。
     *
     * @param state 当前方块状态。
     * @return 始终返回 MODEL。
     */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * 声明该方块可以提供红石信号。
     *
     * @param state 当前方块状态。
     * @return 固定返回 true。
     */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /**
     * 向任意方向提供弱红石输出。
     *
     * @param state 当前方块状态。
     * @param level 方块读取视图。
     * @param pos 方块坐标。
     * @param direction 查询方向；测试方块六面同强度，因此不需要区分方向。
     * @return 当前 Tick 的红石输出强度。
     */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof FrequencyTestBlockEntity blockEntity) {
            return blockEntity.redstoneSignal();
        }
        return 0;
    }

    /**
     * 向任意方向提供强红石输出。
     *
     * @param state 当前方块状态。
     * @param level 方块读取视图。
     * @param pos 方块坐标。
     * @param direction 查询方向；测试方块六面同强度，因此不需要区分方向。
     * @return 当前 Tick 的红石输出强度。
     */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }
}
