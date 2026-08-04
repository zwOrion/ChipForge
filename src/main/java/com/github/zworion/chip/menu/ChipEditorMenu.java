package com.github.zworion.chip.menu;

import com.github.zworion.chip.block.LogicChipBlockEntity;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.network.codec.LogicGraphStreamCodec;
import com.github.zworion.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 芯片编辑器最小菜单。
 *
 * <p>该菜单是 5.2 状态交互和 8.1 GUI 网络入口的基础骨架。当前同步芯片位置、等级、状态、名称、
 * 阈值、固化次数、复杂度、六面配置和逻辑图。后续画布会在客户端维护草稿图并通过 payload 回传服务端。</p>
 */
public final class ChipEditorMenu extends AbstractContainerMenu {
    /**
     * 逻辑图复杂度计算服务。
     *
     * <p>菜单打开时只需要计算一次复杂度用于客户端展示和材料按钮灰显；服务端固化时仍会重新计算，不信任这里的同步值。</p>
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 调整按钮 ID。
     *
     * <p>客户端 Screen 点击“调整”按钮后通过原版菜单按钮通道发送该 ID，服务端在 clickMenuButton 中执行状态转换。</p>
     */
    public static final int ADJUST_BUTTON_ID = 1;

    /**
     * 芯片所在方块坐标。
     *
     * <p>服务端使用该坐标校验玩家仍在目标方块附近，并在调整按钮触发时重新读取 BlockEntity。</p>
     */
    private final BlockPos blockPos;

    /**
     * 打开菜单时同步到客户端的芯片状态。
     */
    private final ChipStatus status;

    /**
     * 打开菜单时同步到客户端的芯片等级。
     */
    private final ChipTier tier;

    /**
     * 打开菜单时同步到客户端的芯片名称。
     */
    private final String chipName;

    /**
     * 打开菜单时同步到客户端的全局阈值。
     */
    private final int threshold;

    /**
     * 打开菜单时同步到客户端的固化次数。
     */
    private final int cureCount;

    /**
     * 打开菜单时同步到客户端的逻辑图复杂度。
     *
     * <p>该值只用于显示和客户端按钮状态。真正固化时会在服务端根据当前 BlockEntity 快照重新计算。</p>
     */
    private final int complexity;

    /**
     * 打开菜单时同步到客户端的逻辑图。
     *
     * <p>当前最小 GUI 还不能编辑图，但保存草稿和固化 payload 已经携带该对象，
     * 后续画布操作完成后可以直接替换客户端草稿图，而不用再改服务端网络入口。</p>
     */
    private final LogicGraph graph;

    /**
     * 打开菜单时同步到客户端的六面配置。
     *
     * <p>客户端会以它作为草稿编辑初始值；保存时服务端仍会重新校验，不信任客户端数据。</p>
     */
    private final FaceConfig faceConfig;

    /**
     * 服务器侧创建菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包。
     * @param blockPos 芯片方块坐标。
     * @param snapshot 当前芯片快照。
     * @return 服务端菜单实例。
     */
    public static ChipEditorMenu server(int containerId, Inventory inventory, BlockPos blockPos, ChipSnapshot snapshot) {
        return new ChipEditorMenu(
                containerId,
                inventory,
                blockPos,
                snapshot.status(),
                snapshot.tier(),
                snapshot.name(),
                snapshot.threshold(),
                snapshot.cureCount(),
                LOGIC_ENGINE.complexityOf(snapshot.graph()),
                snapshot.graph(),
                snapshot.faceConfig()
        );
    }

    /**
     * 客户端从网络缓冲区创建菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包。
     * @param buffer 服务端 openMenu 写入的初始化数据。
     * @return 客户端菜单实例。
     */
    public static ChipEditorMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new ChipEditorMenu(
                containerId,
                inventory,
                buffer.readBlockPos(),
                buffer.readEnum(ChipStatus.class),
                buffer.readEnum(ChipTier.class),
                buffer.readUtf(64),
                buffer.readVarInt(),
                buffer.readVarInt(),
                buffer.readVarInt(),
                LogicGraphStreamCodec.read(buffer),
                readFaceConfig(buffer)
        );
    }

    /**
     * 构造芯片编辑器菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包。
     * @param blockPos 芯片方块坐标。
     * @param status 芯片状态。
     * @param tier 芯片等级。
     * @param chipName 芯片名称。
     * @param threshold 全局阈值。
     * @param cureCount 固化次数。
     * @param complexity 当前逻辑图复杂度。
     * @param graph 当前逻辑图。
     * @param faceConfig 六面配置。
     */
    private ChipEditorMenu(int containerId, Inventory inventory, BlockPos blockPos, ChipStatus status, ChipTier tier, String chipName, int threshold, int cureCount, int complexity, LogicGraph graph, FaceConfig faceConfig) {
        super(ModMenus.CHIP_EDITOR.get(), containerId);
        this.blockPos = blockPos;
        this.status = status;
        this.tier = tier;
        this.chipName = chipName;
        this.threshold = threshold;
        this.cureCount = cureCount;
        this.complexity = complexity;
        this.graph = graph;
        this.faceConfig = faceConfig;
    }

    /**
     * 获取芯片坐标。
     *
     * @return 方块坐标。
     */
    public BlockPos blockPos() {
        return blockPos;
    }

    /**
     * 获取打开菜单时的芯片状态。
     *
     * @return 芯片状态。
     */
    public ChipStatus status() {
        return status;
    }

    /**
     * 获取打开菜单时的芯片等级。
     *
     * @return 芯片等级。
     */
    public ChipTier tier() {
        return tier;
    }

    /**
     * 获取打开菜单时的芯片名称。
     *
     * @return 芯片名称。
     */
    public String chipName() {
        return chipName;
    }

    /**
     * 获取打开菜单时的全局阈值。
     *
     * @return 阈值。
     */
    public int threshold() {
        return threshold;
    }

    /**
     * 获取打开菜单时的固化次数。
     *
     * @return 固化次数。
     */
    public int cureCount() {
        return cureCount;
    }

    /**
     * 获取打开菜单时的逻辑图复杂度。
     *
     * @return 当前复杂度。
     */
    public int complexity() {
        return complexity;
    }

    /**
     * 获取打开菜单时的逻辑图。
     *
     * @return 当前逻辑图。
     */
    public LogicGraph graph() {
        return graph;
    }

    /**
     * 获取打开菜单时的六面配置。
     *
     * @return 六面配置。
     */
    public FaceConfig faceConfig() {
        return faceConfig;
    }

    /**
     * 将六面配置写入打开菜单的初始化缓冲区。
     *
     * @param buffer 目标网络缓冲区。
     * @param faceConfig 要同步的六面配置。
     */
    public static void writeFaceConfig(RegistryFriendlyByteBuf buffer, FaceConfig faceConfig) {
        for (Direction direction : Direction.values()) {
            buffer.writeEnum(faceConfig.mode(direction));
        }
    }

    /**
     * 从打开菜单的初始化缓冲区读取六面配置。
     *
     * @param buffer 来源网络缓冲区。
     * @return 归一化后的六面配置。
     */
    private static FaceConfig readFaceConfig(RegistryFriendlyByteBuf buffer) {
        java.util.EnumMap<Direction, FaceMode> modes = new java.util.EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            modes.put(direction, buffer.readEnum(FaceMode.class));
        }
        return new FaceConfig(modes);
    }

    /**
     * 当前菜单没有物品槽，因此 Shift 点击不移动任何物品。
     *
     * @param player 触发玩家。
     * @param index 槽位索引。
     * @return 始终返回空物品栈。
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    /**
     * 校验玩家是否仍可操作目标芯片。
     *
     * @param player 当前玩家。
     * @return 目标方块仍是逻辑芯片 BlockEntity 且玩家距离不超过 8 格时返回 true。
     */
    @Override
    public boolean stillValid(Player player) {
        if (player.distanceToSqr(blockPos.getCenter()) > 64.0D) {
            return false;
        }
        return player.level().getBlockEntity(blockPos) instanceof LogicChipBlockEntity;
    }

    /**
     * 处理菜单按钮点击。
     *
     * <p>当前只支持已固化芯片的“调整”按钮。调整成功后关闭旧菜单，玩家再次右键会进入草稿编辑入口。</p>
     *
     * @param player 触发玩家。
     * @param id 按钮 ID。
     * @return 按钮被处理时返回 true。
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != ADJUST_BUTTON_ID || status != ChipStatus.SEALED) {
            return false;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(blockPos);
        if (!(blockEntity instanceof LogicChipBlockEntity chipBlockEntity)) {
            return false;
        }
        if (chipBlockEntity.snapshot().status() != ChipStatus.SEALED) {
            return false;
        }
        chipBlockEntity.setSnapshot(chipBlockEntity.snapshot().adjusted());
        if (player.level() instanceof ServerLevel serverLevel) {
            notifyOutputNeighbors(serverLevel);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.closeContainer();
            serverPlayer.sendSystemMessage(Component.translatable("message.chipforge.chip.adjusted"));
        }
        return true;
    }

    /**
     * 调整后通知芯片自身和六个相邻方块重新读取红石状态。
     *
     * <p>已固化芯片在调整为草稿时会立即停止输出。即使旧输出是否非零由 BlockEntity 内部运行态决定，
     * 这里也统一通知邻居，保证外部红石网络不会继续缓存旧强度。</p>
     *
     * @param level 服务端世界。
     */
    private void notifyOutputNeighbors(ServerLevel level) {
        net.minecraft.world.level.block.Block block = level.getBlockState(blockPos).getBlock();
        level.updateNeighborsAt(blockPos, block);
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(blockPos.relative(direction), block);
        }
    }
}
