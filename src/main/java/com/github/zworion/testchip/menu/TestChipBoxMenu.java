package com.github.zworion.testchip.menu;

import com.github.zworion.registry.ModMenus;
import com.github.zworion.testchip.block.TestChipBoxBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 测试芯片箱菜单。
 *
 * <p>该菜单没有箱子库存槽，只挂载玩家背包槽。取出行为通过 C2S payload 请求服务端把预置芯片放到鼠标
 * carried stack，玩家随后可以把它放入下方自己的背包；由于没有箱子侧槽位，外部物品无法被放入测试芯片箱。</p>
 */
public final class TestChipBoxMenu extends AbstractContainerMenu {
    /**
     * 玩家背包第一列在 GUI 中的相对 X 坐标。
     *
     * <p>该值需要与 TestChipBoxScreen 中绘制的背包槽背景保持一致，否则点击槽位和视觉槽位会错位。</p>
     */
    public static final int PLAYER_INVENTORY_LEFT = 43;

    /**
     * 玩家三行背包在 GUI 中的相对 Y 坐标。
     */
    public static final int PLAYER_INVENTORY_TOP = 174;

    /**
     * 玩家快捷栏在 GUI 中的相对 Y 坐标。
     */
    public static final int HOTBAR_TOP = 232;

    /**
     * 原版背包槽位间距。
     */
    public static final int SLOT_SPACING = 18;

    /**
     * 测试芯片箱所在坐标。
     *
     * <p>服务端 payload 处理时使用该坐标重新定位 BlockEntity，防止客户端伪造任意发放请求。</p>
     */
    private final BlockPos blockPos;

    /**
     * 服务端创建菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包，用于挂载可放入测试芯片的玩家侧槽位。
     * @param blockPos 测试芯片箱坐标。
     * @return 服务端菜单实例。
     */
    public static TestChipBoxMenu server(int containerId, Inventory inventory, BlockPos blockPos) {
        return new TestChipBoxMenu(containerId, inventory, blockPos);
    }

    /**
     * 客户端从打开菜单的网络缓冲区创建菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包。
     * @param buffer 服务端写入的初始化数据。
     * @return 客户端菜单实例。
     */
    public static TestChipBoxMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new TestChipBoxMenu(containerId, inventory, buffer.readBlockPos());
    }

    /**
     * 构造测试芯片箱菜单。
     *
     * @param containerId 容器同步 ID。
     * @param inventory 玩家背包，用于挂载可见背包槽位。
     * @param blockPos 测试芯片箱坐标。
     */
    private TestChipBoxMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        super(ModMenus.TEST_CHIP_BOX.get(), containerId);
        this.blockPos = blockPos;
        addPlayerInventorySlots(inventory);
    }

    /**
     * 获取测试芯片箱坐标。
     *
     * @return 方块坐标。
     */
    public BlockPos blockPos() {
        return blockPos;
    }

    /**
     * 当前菜单只有玩家背包槽，没有箱子侧库存，因此 Shift 点击不执行跨容器移动。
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
     * 挂载玩家背包和快捷栏槽位。
     *
     * <p>这些槽位只属于玩家自己的 Inventory，不属于测试芯片箱。这样玩家能把鼠标上的测试芯片放进背包，
     * 但无法把物品放入方块实体，因为测试芯片箱没有任何内部 Container。</p>
     *
     * @param inventory 玩家背包。
     */
    private void addPlayerInventorySlots(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(
                        inventory,
                        column + row * 9 + 9,
                        PLAYER_INVENTORY_LEFT + column * SLOT_SPACING,
                        PLAYER_INVENTORY_TOP + row * SLOT_SPACING
                ));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(
                    inventory,
                    column,
                    PLAYER_INVENTORY_LEFT + column * SLOT_SPACING,
                    HOTBAR_TOP
            ));
        }
    }

    /**
     * 校验玩家是否仍可操作目标测试芯片箱。
     *
     * @param player 当前玩家。
     * @return 创造模式玩家、方块实体仍存在且距离不超过 8 格时返回 true。
     */
    @Override
    public boolean stillValid(Player player) {
        if (!player.isCreative()) {
            return false;
        }
        if (player.distanceToSqr(blockPos.getCenter()) > 64.0D) {
            return false;
        }
        return player.level().getBlockEntity(blockPos) instanceof TestChipBoxBlockEntity;
    }
}
