package com.github.zworion.testchip.block;

import com.github.zworion.testchip.menu.TestChipBoxMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 测试芯片箱方块。
 *
 * <p>该方块是开发期/创造模式测试工具，用于打开一个非容器式 GUI 并无限取出预设芯片。
 * 它不保存物品库存，BlockEntity 只作为菜单打开目标和后续扩展挂点。</p>
 */
public final class TestChipBoxBlock extends BaseEntityBlock {
    /**
     * BaseEntityBlock 所需的序列化 Codec。
     */
    public static final MapCodec<TestChipBoxBlock> CODEC = simpleCodec(TestChipBoxBlock::new);

    /**
     * 方块正面朝向。
     *
     * <p>该属性只影响前后侧贴图方向，不影响测试芯片发放逻辑。</p>
     */
    public static final Property<Direction> FACING = HorizontalDirectionalBlock.FACING;

    /**
     * 14x14x14 的箱体碰撞形状。
     *
     * <p>形状接近原版箱子，但该方块不会和相邻同类方块合并为大箱子。</p>
     */
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);

    /**
     * 构造测试芯片箱方块。
     *
     * @param properties 方块基础属性。
     */
    public TestChipBoxBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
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
     * 注册方块状态属性。
     *
     * @param builder 方块状态定义构建器。
     */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /**
     * 放置时让箱子正面朝向玩家。
     *
     * @param context 放置上下文。
     * @return 带水平朝向的方块状态。
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /**
     * 处理结构旋转时的朝向变换。
     *
     * @param state 当前状态。
     * @param rotation 旋转操作。
     * @return 旋转后的状态。
     */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /**
     * 处理结构镜像时的朝向变换。
     *
     * @param state 当前状态。
     * @param mirror 镜像操作。
     * @return 镜像后的状态。
     */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /**
     * 创建测试芯片箱 BlockEntity。
     *
     * @param pos 方块坐标。
     * @param state 当前方块状态。
     * @return 新的测试芯片箱 BlockEntity。
     */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TestChipBoxBlockEntity(pos, state);
    }

    /**
     * 处理玩家手持物品右键测试芯片箱。
     *
     * @param stack 玩家手持物品。
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @param hand 交互手。
     * @param hit 命中信息。
     * @return 已处理时返回成功。
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return openBox(level, pos, player);
    }

    /**
     * 处理玩家空手右键测试芯片箱。
     *
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @param hit 命中信息。
     * @return 已处理时返回成功。
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openBox(level, pos, player);
    }

    /**
     * 打开测试芯片箱 GUI。
     *
     * <p>发放工具只允许创造模式玩家使用。这里在打开前校验权限，payload 处理阶段还会再次校验。</p>
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @return 已处理时返回成功。
     */
    private static InteractionResult openBox(Level level, BlockPos pos, Player player) {
        if (!player.isCreative()) {
            if (level.isClientSide()) {
                player.displayClientMessage(Component.translatable("message.chipforge.test_chip_box.creative_only"), true);
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof TestChipBoxBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inventory, menuPlayer) -> TestChipBoxMenu.server(containerId, inventory, pos),
                            Component.translatable("screen.chipforge.test_chip_box")
                    ),
                    buffer -> buffer.writeBlockPos(pos)
            );
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * 指定测试芯片箱使用普通模型渲染。
     *
     * @param state 当前方块状态。
     * @return 始终返回 MODEL。
     */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * 获取箱体碰撞形状。
     *
     * @param state 当前方块状态。
     * @param level 方块读取视图。
     * @param pos 方块坐标。
     * @param context 碰撞上下文。
     * @return 固定 14x14x14 箱体形状。
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
