package com.github.zworion.chip.block;

import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.codec.ChipNbtCodec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.TagValueOutput;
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
    public static final MapCodec<LogicChipBlock> CODEC = simpleCodec(properties -> new LogicChipBlock(ChipTier.BASIC, properties));

    /**
     * 挖掘方块时给玩家增加的饥饿消耗。
     *
     * <p>保持与原版 Block.playerDestroy 默认实现一致，只替换掉落物生成逻辑，不改变挖掘消耗体验。</p>
     */
    private static final float DEFAULT_MINING_EXHAUSTION = 0.005F;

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
     * 处理玩家右键芯片方块。
     *
     * <p>草稿芯片打开编辑入口，已固化芯片打开查看入口，熔毁芯片不响应。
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
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        output.store(ChipNbtCodec.write(snapshot));
        BlockItem.setBlockEntityData(stack, blockEntity.getType(), output);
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
            case BASIC -> {
                popResource(level, pos, new ItemStack(Items.REDSTONE, 1));
                popResource(level, pos, new ItemStack(Items.COPPER_NUGGET, 2));
            }
            case ADVANCED -> {
                popResource(level, pos, new ItemStack(Items.REDSTONE, 2));
                popResource(level, pos, new ItemStack(Items.IRON_NUGGET, 2));
            }
            case ELITE -> {
                popResource(level, pos, new ItemStack(Items.REDSTONE, 3));
                popResource(level, pos, new ItemStack(Items.GOLD_NUGGET, 2));
            }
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
