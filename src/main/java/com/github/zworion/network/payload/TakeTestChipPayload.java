package com.github.zworion.network.payload;

import com.github.zworion.testchip.menu.TestChipBoxMenu;
import com.github.zworion.testchip.model.TestChipDefinition;
import com.github.zworion.testchip.service.TestChipCatalog;
import com.github.zworion.testchip.service.TestChipItemFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.github.zworion.ChipForge.MODID;

/**
 * 客户端从测试芯片箱取出预设芯片的 C2S payload。
 *
 * <p>客户端只提交预设 ID 和目标数量。服务端会重新校验菜单、距离、创造模式权限和预设目录，
 * 然后把生成的芯片放入当前菜单的鼠标 carried stack，不信任客户端传入的任何物品 NBT。</p>
 *
 * @param containerId 客户端当前打开菜单的容器 ID。
 * @param blockPos 测试芯片箱坐标。
 * @param definitionId 预设芯片 ID。
 * @param count 请求数量，普通点击为 1，Shift 点击为 64。
 */
public record TakeTestChipPayload(
        int containerId,
        BlockPos blockPos,
        String definitionId,
        int count
) implements CustomPacketPayload {
    /**
     * payload 类型标识。
     *
     * <p>该路径属于网络协议稳定字段，发布后修改需要同步客户端和服务端兼容策略。</p>
     */
    public static final Type<TakeTestChipPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "take_test_chip"));

    /**
     * payload 编解码器。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, TakeTestChipPayload> STREAM_CODEC = CustomPacketPayload.codec(
            TakeTestChipPayload::write,
            TakeTestChipPayload::read
    );

    /**
     * 将 payload 写入网络缓冲区。
     *
     * @param buffer 目标网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeBlockPos(blockPos);
        buffer.writeUtf(definitionId, 64);
        buffer.writeVarInt(count);
    }

    /**
     * 从网络缓冲区读取 payload。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的取出请求。
     */
    private static TakeTestChipPayload read(RegistryFriendlyByteBuf buffer) {
        return new TakeTestChipPayload(
                buffer.readVarInt(),
                buffer.readBlockPos(),
                buffer.readUtf(64),
                buffer.readVarInt()
        );
    }

    /**
     * 处理服务端收到的取出请求。
     *
     * @param payload 客户端提交的取出请求。
     * @param context payload 上下文。
     */
    public static void handle(TakeTestChipPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOnServerThread(payload, context.player()));
    }

    /**
     * 在服务端主线程执行测试芯片发放。
     *
     * @param payload 客户端提交的取出请求。
     * @param player 触发请求的玩家。
     */
    private static void handleOnServerThread(TakeTestChipPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!(serverPlayer.containerMenu instanceof TestChipBoxMenu menu)
                || menu.containerId != payload.containerId
                || !menu.blockPos().equals(payload.blockPos)
                || !menu.stillValid(serverPlayer)) {
            return;
        }

        TestChipDefinition definition = TestChipCatalog.find(payload.definitionId).orElse(null);
        if (definition == null) {
            return;
        }
        ItemStack requested = TestChipItemFactory.createStack(definition, normalizedCount(payload.count), serverPlayer.registryAccess());
        mergeIntoCarriedStack(menu, requested);
    }

    /**
     * 归一化取出数量。
     *
     * @param count 客户端请求数量。
     * @return 只允许 1 或 64，其他值按 1 处理。
     */
    private static int normalizedCount(int count) {
        return count >= 64 ? 64 : 1;
    }

    /**
     * 将请求物品合并到鼠标 carried stack。
     *
     * <p>如果鼠标为空，直接放入请求栈；如果鼠标上已有完全相同物品和组件，则补满到堆叠上限；
     * 如果鼠标持有其他物品，则拒绝本次请求，避免覆盖玩家手上的物品。</p>
     *
     * @param menu 当前测试芯片箱菜单。
     * @param requested 服务端生成的测试芯片。
     */
    private static void mergeIntoCarriedStack(TestChipBoxMenu menu, ItemStack requested) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            menu.setCarried(requested);
            return;
        }
        if (!ItemStack.isSameItemSameComponents(carried, requested)) {
            return;
        }
        int maxCount = Math.min(carried.getMaxStackSize(), requested.getMaxStackSize());
        int mergedCount = Math.min(maxCount, carried.getCount() + requested.getCount());
        carried.setCount(mergedCount);
        menu.setCarried(carried);
    }

    /**
     * 返回 payload 类型。
     *
     * @return 测试芯片取出 payload 类型。
     */
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
