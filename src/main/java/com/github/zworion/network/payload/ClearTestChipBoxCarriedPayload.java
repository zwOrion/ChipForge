package com.github.zworion.network.payload;

import com.github.zworion.testchip.menu.TestChipBoxMenu;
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
 * 客户端请求清空测试芯片箱鼠标指针物品的 C2S payload。
 *
 * <p>该行为服务于测试芯片箱右下角垃圾桶，类似创造模式物品栏的删除格。服务端必须重新校验当前菜单、
 * 方块坐标和创造模式权限，避免客户端在其他界面伪造清空请求。</p>
 *
 * @param containerId 客户端当前打开菜单的容器 ID。
 * @param blockPos 测试芯片箱坐标。
 */
public record ClearTestChipBoxCarriedPayload(
        int containerId,
        BlockPos blockPos
) implements CustomPacketPayload {
    /**
     * payload 类型标识。
     *
     * <p>该路径属于网络协议稳定字段，发布后修改需要同步客户端和服务端兼容策略。</p>
     */
    public static final Type<ClearTestChipBoxCarriedPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "clear_test_chip_box_carried"));

    /**
     * payload 编解码器。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, ClearTestChipBoxCarriedPayload> STREAM_CODEC = CustomPacketPayload.codec(
            ClearTestChipBoxCarriedPayload::write,
            ClearTestChipBoxCarriedPayload::read
    );

    /**
     * 将 payload 写入网络缓冲区。
     *
     * @param buffer 目标网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeBlockPos(blockPos);
    }

    /**
     * 从网络缓冲区读取 payload。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的清空请求。
     */
    private static ClearTestChipBoxCarriedPayload read(RegistryFriendlyByteBuf buffer) {
        return new ClearTestChipBoxCarriedPayload(buffer.readVarInt(), buffer.readBlockPos());
    }

    /**
     * 处理服务端收到的清空鼠标物品请求。
     *
     * @param payload 客户端提交的清空请求。
     * @param context payload 上下文。
     */
    public static void handle(ClearTestChipBoxCarriedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOnServerThread(payload, context.player()));
    }

    /**
     * 在服务端主线程执行鼠标物品清空。
     *
     * @param payload 客户端提交的清空请求。
     * @param player 触发请求的玩家。
     */
    private static void handleOnServerThread(ClearTestChipBoxCarriedPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!(serverPlayer.containerMenu instanceof TestChipBoxMenu menu)
                || menu.containerId != payload.containerId
                || !menu.blockPos().equals(payload.blockPos)
                || !menu.stillValid(serverPlayer)) {
            return;
        }
        menu.setCarried(ItemStack.EMPTY);
    }

    /**
     * 返回 payload 类型。
     *
     * @return 测试芯片箱清空鼠标物品 payload 类型。
     */
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
