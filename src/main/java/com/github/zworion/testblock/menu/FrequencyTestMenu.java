package com.github.zworion.testblock.menu;

import com.github.zworion.registry.ModMenus;
import com.github.zworion.testblock.block.FrequencyTestBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * 频率测试方块菜单。
 *
 * <p>该菜单没有物品槽，只负责同步测试方块位置和两个滑块初始值。后续滑块修改通过 C2S payload 回写服务端，
 * 菜单本身负责提供 containerId 和 stillValid 校验基础。</p>
 */
public final class FrequencyTestMenu extends AbstractContainerMenu {
    /**
     * 测试方块所在坐标。
     *
     * <p>payload 处理时会用该坐标重新定位服务端 BlockEntity，避免客户端直接控制任意方块。</p>
     */
    private final BlockPos blockPos;

    /**
     * 打开菜单时同步到客户端的初始频率。
     */
    private final int initialFrequencyPerWindow;

    /**
     * 打开菜单时同步到客户端的初始输出强度。
     */
    private final int initialOutputStrength;

    /**
     * 服务端创建菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包。
     * @param blockPos 测试方块坐标。
     * @param blockEntity 测试方块实体。
     * @return 服务端菜单实例。
     */
    public static FrequencyTestMenu server(int containerId, Inventory inventory, BlockPos blockPos, FrequencyTestBlockEntity blockEntity) {
        return new FrequencyTestMenu(containerId, inventory, blockPos, blockEntity.frequencyPerWindow(), blockEntity.outputStrength());
    }

    /**
     * 客户端从打开菜单的网络缓冲区创建菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包。
     * @param buffer 服务端写入的初始化数据。
     * @return 客户端菜单实例。
     */
    public static FrequencyTestMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new FrequencyTestMenu(
                containerId,
                inventory,
                buffer.readBlockPos(),
                buffer.readVarInt(),
                buffer.readVarInt()
        );
    }

    /**
     * 构造频率测试菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包；当前无槽位，仅保留构造签名与 MenuType 工厂一致。
     * @param blockPos 测试方块坐标。
     * @param initialFrequencyPerWindow 初始频率。
     * @param initialOutputStrength 初始强度。
     */
    private FrequencyTestMenu(int containerId, Inventory inventory, BlockPos blockPos, int initialFrequencyPerWindow, int initialOutputStrength) {
        super(ModMenus.FREQUENCY_TEST_BLOCK.get(), containerId);
        this.blockPos = blockPos;
        this.initialFrequencyPerWindow = FrequencyTestBlockEntity.clampFrequency(initialFrequencyPerWindow);
        this.initialOutputStrength = FrequencyTestBlockEntity.clampStrength(initialOutputStrength);
    }

    /**
     * 获取测试方块坐标。
     *
     * @return 方块坐标。
     */
    public BlockPos blockPos() {
        return blockPos;
    }

    /**
     * 获取初始频率。
     *
     * @return 20 Tick 窗口内的可见上升沿次数。
     */
    public int initialFrequencyPerWindow() {
        return initialFrequencyPerWindow;
    }

    /**
     * 获取初始输出强度。
     *
     * @return 红石强度，范围为 0-15。
     */
    public int initialOutputStrength() {
        return initialOutputStrength;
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
     * 校验玩家是否仍可操作目标测试方块。
     *
     * @param player 当前玩家。
     * @return 目标方块实体存在且玩家距离不超过 8 格时返回 true。
     */
    @Override
    public boolean stillValid(Player player) {
        if (player.distanceToSqr(blockPos.getCenter()) > 64.0D) {
            return false;
        }
        return player.level().getBlockEntity(blockPos) instanceof FrequencyTestBlockEntity;
    }
}
