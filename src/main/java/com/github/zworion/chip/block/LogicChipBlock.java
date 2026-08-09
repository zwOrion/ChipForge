package com.github.zworion.chip.block;

import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.item.ChipItemData;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.chip.item.ChipRotationToolItem;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.network.codec.LogicGraphStreamCodec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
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
    public static final MapCodec<LogicChipBlock> CODEC = simpleCodec(properties -> new LogicChipBlock(ChipTier.COPPER, properties));

    /**
     * 方块是否处于熔毁视觉状态。
     *
     * <p>真实业务状态仍以 BlockEntity 中的 ChipSnapshot 为准；该属性只服务于方块模型选择。
     * 熔毁时六面统一显示熔毁贴图，因此模型 JSON 会优先按该属性渲染整块方块。</p>
     */
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");

    /**
     * 下方面的视觉模式属性。
     */
    public static final EnumProperty<FaceMode> DOWN = EnumProperty.create("down", FaceMode.class);

    /**
     * 上方面的视觉模式属性。
     */
    public static final EnumProperty<FaceMode> UP = EnumProperty.create("up", FaceMode.class);

    /**
     * 北面的视觉模式属性。
     */
    public static final EnumProperty<FaceMode> NORTH = EnumProperty.create("north", FaceMode.class);

    /**
     * 南面的视觉模式属性。
     */
    public static final EnumProperty<FaceMode> SOUTH = EnumProperty.create("south", FaceMode.class);

    /**
     * 西面的视觉模式属性。
     */
    public static final EnumProperty<FaceMode> WEST = EnumProperty.create("west", FaceMode.class);

    /**
     * 东面的视觉模式属性。
     */
    public static final EnumProperty<FaceMode> EAST = EnumProperty.create("east", FaceMode.class);

    /**
     * 挖掘方块时给玩家增加的饥饿消耗。
     *
     * <p>保持与原版 Block.playerDestroy 默认实现一致，只替换掉落物生成逻辑，不改变挖掘消耗体验。</p>
     */
    private static final float DEFAULT_MINING_EXHAUSTION = 0.005F;

    /**
     * 逻辑图复杂度计算服务。
     *
     * <p>这里只在打开菜单时计算展示用复杂度；固化 payload 服务端处理阶段会再次计算并校验。</p>
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 该方块代表的芯片等级。
     *
     * <p>等级决定默认芯片快照、复杂度上限和后续运行时有效激活上限；一个方块实例只对应一个固定等级。</p>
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
        registerDefaultState(stateDefinition.any()
                .setValue(BURNT, false)
                .setValue(DOWN, FaceMode.DISABLED)
                .setValue(UP, FaceMode.DISABLED)
                .setValue(NORTH, FaceMode.DISABLED)
                .setValue(SOUTH, FaceMode.DISABLED)
                .setValue(WEST, FaceMode.DISABLED)
                .setValue(EAST, FaceMode.DISABLED));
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
     * 把芯片快照转换为仅用于渲染的方块状态。
     *
     * <p>六面配置仍由 NBT 中的 FaceConfig 持久化，BlockState 只是客户端模型选择缓存。
     * 熔毁芯片会清空可恢复逻辑数据，模型层只需要知道 burnt=true；面模式保留禁用值，避免熔毁状态下
     * blockstate 继续暴露旧引脚配置。</p>
     *
     * @param current 当前方块状态，必须属于当前逻辑芯片方块。
     * @param snapshot 当前芯片静态快照。
     * @return 与快照一致的视觉方块状态。
     */
    public static BlockState visualStateForSnapshot(BlockState current, ChipSnapshot snapshot) {
        BlockState visualState = current
                .setValue(BURNT, snapshot.status() == ChipStatus.BURNT)
                .setValue(DOWN, FaceMode.DISABLED)
                .setValue(UP, FaceMode.DISABLED)
                .setValue(NORTH, FaceMode.DISABLED)
                .setValue(SOUTH, FaceMode.DISABLED)
                .setValue(WEST, FaceMode.DISABLED)
                .setValue(EAST, FaceMode.DISABLED);
        if (snapshot.status() == ChipStatus.BURNT) {
            return visualState;
        }
        return visualState
                .setValue(DOWN, snapshot.faceConfig().mode(Direction.DOWN))
                .setValue(UP, snapshot.faceConfig().mode(Direction.UP))
                .setValue(NORTH, snapshot.faceConfig().mode(Direction.NORTH))
                .setValue(SOUTH, snapshot.faceConfig().mode(Direction.SOUTH))
                .setValue(WEST, snapshot.faceConfig().mode(Direction.WEST))
                .setValue(EAST, snapshot.faceConfig().mode(Direction.EAST));
    }

    /**
     * 将物理方向映射到对应的方块状态属性。
     *
     * @param direction 需要更新或查询的芯片物理面方向。
     * @return 与该方向同名的 FaceMode 方块状态属性。
     */
    public static EnumProperty<FaceMode> faceProperty(Direction direction) {
        return switch (direction) {
            case DOWN -> DOWN;
            case UP -> UP;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
        };
    }

    /**
     * 注册芯片方块使用的视觉状态属性。
     *
     * <p>业务配置仍保存在 BlockEntity NBT 中；这里注册的属性只让资源系统能够根据六面模式和熔毁状态
     * 选择贴图。新增属性时必须同步 blockstate JSON，否则资源加载会缺少模型分支。</p>
     *
     * @param builder 方块状态定义构建器。
     */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BURNT, DOWN, UP, NORTH, SOUTH, WEST, EAST);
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
     * 方块放置完成后从物品数据恢复芯片快照。
     *
     * <p>BaseEntityBlock 构造出的 BlockEntity 默认是新草稿。测试芯片箱、挖掘掉落、复制和工坊生成都会把
     * ChipSnapshot 写入方块物品的 BlockEntity 数据组件；这里在放置后主动读取并写回 BlockEntity，确保已固化
     * 测试芯片放下后仍保留内部逻辑图、面配置、阈值和名称，而不是退回空草稿。</p>
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param state 放置后的方块状态。
     * @param placer 放置实体；可能为空。
     * @param stack 被放置的物品栈。
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof LogicChipBlockEntity chipBlockEntity)) {
            return;
        }
        ChipItemData.readSnapshot(stack, tier)
                .ifPresent(snapshot -> {
                    chipBlockEntity.setSnapshot(snapshot);
                    if (chipBlockEntity.refreshOutputAfterConfigurationChange(level)) {
                        notifyOutputNeighbors(level, pos);
                    }
                });
    }

    /**
     * 处理玩家右键芯片方块。
     *
     * <p>旋转工具会优先拦截并重排六面配置；草稿芯片打开编辑入口，已固化芯片打开查看入口，熔毁芯片不响应。
     * 当前阶段 GUI 只是状态交互骨架，完整编辑画布和保存/固化动作会在后续阶段实现。</p>
     *
     * @param stack 玩家手持物品。
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @param hand 交互手。
     * @param hit 命中信息。
     * @return 已处理时返回成功；熔毁或目标异常时交给后续交互处理。
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ChipRotationToolItem rotationToolItem) {
            return rotationToolItem.rotateOnChip(level, pos, hit.getDirection());
        }
        return handleChipUse(level, pos, player);
    }

    /**
     * 处理玩家空手右键芯片方块。
     *
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @param hit 命中信息。
     * @return 已处理时返回成功；熔毁或目标异常时交给后续交互处理。
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return handleChipUse(level, pos, player);
    }

    /**
     * 执行芯片右键交互的公共逻辑。
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param player 交互玩家。
     * @return 已处理时返回成功；熔毁或目标异常时交给后续交互处理。
     */
    private static InteractionResult handleChipUse(Level level, BlockPos pos, Player player) {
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
        if (player instanceof ServerPlayer serverPlayer) {
            openChipMenu(serverPlayer, pos, snapshot);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * 为指定玩家打开芯片菜单。
     *
     * @param player 服务端玩家。
     * @param pos 芯片方块坐标。
     * @param snapshot 当前芯片快照。
     */
    private static void openChipMenu(ServerPlayer player, BlockPos pos, ChipSnapshot snapshot) {
        Component title = snapshot.status() == ChipStatus.DRAFT
                ? Component.translatable("screen.chipforge.chip_editor")
                : Component.translatable("screen.chipforge.chip_viewer");
        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inventory, menuPlayer) -> ChipEditorMenu.server(containerId, inventory, pos, snapshot),
                        title
                ),
                buffer -> {
                    buffer.writeBlockPos(pos);
                    buffer.writeEnum(snapshot.status());
                    buffer.writeEnum(snapshot.tier());
                    buffer.writeUtf(snapshot.name(), 64);
                    buffer.writeVarInt(snapshot.threshold());
                    buffer.writeVarInt(snapshot.cureCount());
                    buffer.writeVarInt(LOGIC_ENGINE.complexityOf(snapshot.graph()));
                    LogicGraphStreamCodec.write(buffer, snapshot.graph());
                    ChipEditorMenu.writeFaceConfig(buffer, snapshot.faceConfig());
                }
        );
    }

    /**
     * 玩家成功采集芯片方块后的掉落逻辑。
     *
     * <p>草稿和已固化芯片掉落携带 BlockEntity 数据的芯片方块物品，确保内部逻辑、名称、阈值和面配置不丢失。
     * 熔毁芯片当前阶段临时掉落少量基础材料；v1.0 回收站完成后，这条临时材料掉落应移除，改为让玩家通过回收站处理熔毁芯片。</p>
     *
     * @param level 当前世界。
     * @param player 采集玩家。
     * @param pos 方块坐标。
     * @param state 当前方块状态。
     * @param blockEntity 被采集方块的 BlockEntity。
     * @param tool 玩家使用的工具。
     */
    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool) {
        player.awardStat(Stats.BLOCK_MINED.get(this));
        player.causeFoodExhaustion(DEFAULT_MINING_EXHAUSTION);
        if (level.isClientSide()) {
            return;
        }
        if (!(blockEntity instanceof LogicChipBlockEntity chipBlockEntity)) {
            popResource(level, pos, new ItemStack(this));
            return;
        }
        ChipSnapshot snapshot = chipBlockEntity.snapshot();
        if (snapshot.status() == ChipStatus.BURNT) {
            dropBurntMaterials(level, pos, snapshot.tier());
            return;
        }
        if (snapshot.isPristineDraft()) {
            /*
             * 完全未编辑过的默认草稿不需要携带任何 BlockEntity 静态配置。
             * 省略 BlockEntity 数据后，它可以继续和合成出的空芯片正常堆叠。
             */
            popResource(level, pos, new ItemStack(this));
            return;
        }
        popResource(level, pos, chipItemWithSnapshot(level, chipBlockEntity, snapshot));
    }

    /**
     * 创建携带芯片静态配置的方块物品。
     *
     * @param level 当前世界，用于提供注册表上下文。
     * @param blockEntity 芯片 BlockEntity，用于取得正确的 BlockEntityType。
     * @param snapshot 要保存进物品数据组件的芯片快照。
     * @return 携带 BlockEntity 数据的芯片方块物品。
     */
    private ItemStack chipItemWithSnapshot(Level level, LogicChipBlockEntity blockEntity, ChipSnapshot snapshot) {
        ItemStack stack = new ItemStack(this);
        ChipItemData.writeSnapshot(stack, blockEntity.getType(), snapshot, level.registryAccess());
        return stack;
    }

    /**
     * 熔毁芯片临时材料掉落。
     *
     * <p>该逻辑只是 v0.1.0 在回收站尚未实现前的兜底反馈。回收站完成后，熔毁芯片应作为回收输入，
     * 不再通过挖掘直接返还材料。</p>
     *
     * @param level 当前世界。
     * @param pos 方块坐标。
     * @param tier 熔毁前芯片等级。
     */
    private static void dropBurntMaterials(Level level, BlockPos pos, ChipTier tier) {
        switch (tier) {
            case COPPER -> {
                popResource(level, pos, new ItemStack(Items.REDSTONE, 1));
                popResource(level, pos, new ItemStack(Items.COPPER_NUGGET, 2));
            }
            case IRON -> {
                popResource(level, pos, new ItemStack(Items.REDSTONE, 2));
                popResource(level, pos, new ItemStack(Items.IRON_NUGGET, 2));
            }
            case GOLD -> {
                popResource(level, pos, new ItemStack(Items.REDSTONE, 3));
                popResource(level, pos, new ItemStack(Items.GOLD_NUGGET, 2));
            }
        }
    }

    /**
     * 响应相邻方块红石状态变化。
     *
     * <p>已固化芯片会读取所有输入面、执行内部逻辑图并更新输出面。只有输出发生变化时才通知邻居，
     * 避免相同输出值导致重复红石更新。</p>
     *
     * @param state 当前方块状态。
     * @param level 当前世界。
     * @param pos 芯片方块坐标。
     * @param neighborBlock 触发变化的相邻方块。
     * @param orientation NeoForge/Minecraft 红石方向上下文。
     * @param movedByPiston 是否由活塞移动触发。
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide()) {
            return;
        }
        if (isBurnt(state)) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof LogicChipBlockEntity chipBlockEntity && chipBlockEntity.recomputeOutput(level)) {
            notifyOutputNeighbors(level, pos);
        }
    }

    /**
     * 通知芯片自身和六个相邻方块重新读取红石信号。
     *
     * <p>这里不区分具体哪个输出面变化，是为了让多输出芯片在一次重算后稳定刷新所有相邻红石组件。
     * 该方法只在输出实际变化后调用。</p>
     *
     * @param level 当前世界。
     * @param pos 芯片方块坐标。
     */
    private void notifyOutputNeighbors(Level level, BlockPos pos) {
        level.updateNeighborsAt(pos, this);
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(pos.relative(direction), this);
        }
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
     * <p>非熔毁状态仍然需要让 Minecraft 进入 getSignal 查询流程，才能让输出面正常供电。
     * 熔毁芯片则应直接退出红石网络，避免继续被邻居当成信号源。</p>
     *
     * @param state 当前方块状态。
     * @return 非熔毁时返回 true；熔毁时返回 false。
     */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return !isBurnt(state);
    }

    /**
     * 提供弱红石输出强度。
     *
     * <p>Minecraft 的红石查询方向是反向语义：例如 getSignal(pos, EAST) 检查的是目标方块
     * 向 WEST 发出的信号。因此这里必须把查询方向转换为对向物理面，再去读取玩家配置的输出面。
     * 若直接使用 direction，会让输出投到对向面上，并可能被输入侧红石线读回形成误触发。</p>
     *
     * @param state 当前方块状态。
     * @param level 方块读取视图。
     * @param pos 方块坐标。
     * @param direction 查询方向。
     * @return 对应输出面的红石强度。
     */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (isBurnt(state)) {
            return 0;
        }
        if (level.getBlockEntity(pos) instanceof LogicChipBlockEntity chipBlockEntity) {
            return chipBlockEntity.outputSignal(physicalOutputFaceForSignalQuery(direction));
        }
        return 0;
    }

    /**
     * 提供强红石输出强度。
     *
     * <p>当前芯片输出对弱/强红石信号使用同一数值，后续如果需要模拟特定红石元件差异，可以在这里细分。</p>
     *
     * @param state 当前方块状态。
     * @param level 方块读取视图。
     * @param pos 方块坐标。
     * @param direction 查询方向。
     * @return 对应输出面的红石强度。
     */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    /**
     * 判断当前方块状态是否已经熔毁。
     *
     * <p>熔毁状态必须完全脱离红石网络，因此这类检查需要在方块层尽早拦截，避免 BlockEntity
     * 继续参与邻居更新或被原版红石查询当成信号源。</p>
     *
     * @param state 当前方块状态。
     * @return 熔毁时返回 true。
     */
    private static boolean isBurnt(BlockState state) {
        return state.hasProperty(BURNT) && state.getValue(BURNT);
    }

    /**
     * 将 Minecraft 红石查询方向转换为芯片的物理输出面。
     *
     * <p>原版 SignalGetter 文档明确说明红石相关方向是反向语义：传入方向表示“从哪个邻居位置查询”，
     * 实际要读取的是源方块朝对向方向发出的信号。芯片 GUI 和 NBT 中保存的是玩家看到的物理面，
     * 因此方块层必须在这里集中完成一次方向反转，避免输入/输出面映射在不同调用点各自处理。</p>
     *
     * @param queryDirection Minecraft 传入 getSignal/getDirectSignal 的查询方向。
     * @return 对应玩家配置中的芯片物理输出面。
     */
    static Direction physicalOutputFaceForSignalQuery(Direction queryDirection) {
        return queryDirection.getOpposite();
    }
}
