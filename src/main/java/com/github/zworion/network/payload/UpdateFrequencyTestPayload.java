package com.github.zworion.network.payload;

import com.github.zworion.testblock.block.FrequencyTestBlockEntity;
import com.github.zworion.testblock.menu.FrequencyTestMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.github.zworion.ChipForge.MODID;

/**
 * 客户端更新频率测试方块设置的 C2S payload。
 *
 * <p>客户端滑块只提交目标频率和强度；服务端会重新校验当前菜单、玩家距离和目标 BlockEntity，
 * 然后由 FrequencyTestBlockEntity 统一执行范围钳制和邻居通知。</p>
 *
 * @param containerId 客户端当前打开菜单的容器 ID。
 * @param blockPos 测试方块坐标。
 * @param frequencyPerWindow 20 Tick 窗口内的目标可见上升沿次数。
 * @param outputStrength 目标红石输出强度。
 */
public record UpdateFrequencyTestPayload(
        int containerId,
        BlockPos blockPos,
        int frequencyPerWindow,
        int outputStrength
) implements CustomPacketPayload {
    /**
     * payload 类型标识。
     *
     * <p>该路径属于网络协议稳定字段，发布后修改需要同步客户端和服务端兼容策略。</p>
     */
    public static final Type<UpdateFrequencyTestPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "update_frequency_test"));

    /**
     * payload 编解码器。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateFrequencyTestPayload> STREAM_CODEC = CustomPacketPayload.codec(
            UpdateFrequencyTestPayload::write,
            UpdateFrequencyTestPayload::read
    );

    /**
     * 将 payload 写入网络缓冲区。
     *
     * @param buffer 目标网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeBlockPos(blockPos);
        buffer.writeVarInt(frequencyPerWindow);
        buffer.writeVarInt(outputStrength);
    }

    /**
     * 从网络缓冲区读取 payload。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的测试方块更新请求。
     */
    private static UpdateFrequencyTestPayload read(RegistryFriendlyByteBuf buffer) {
        return new UpdateFrequencyTestPayload(
                buffer.readVarInt(),
                buffer.readBlockPos(),
                buffer.readVarInt(),
                buffer.readVarInt()
        );
    }

    /**
     * 处理服务端收到的测试方块设置更新。
     *
     * @param payload 客户端提交的设置。
     * @param context payload 上下文。
     */
    public static void handle(UpdateFrequencyTestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOnServerThread(payload, context.player()));
    }

    /**
     * 在服务端主线程执行设置更新。
     *
     * @param payload 客户端提交的设置。
     * @param player 触发更新的玩家。
     */
    private static void handleOnServerThread(UpdateFrequencyTestPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!(serverPlayer.containerMenu instanceof FrequencyTestMenu menu)
                || menu.containerId != payload.containerId
                || !menu.blockPos().equals(payload.blockPos)
                || !menu.stillValid(serverPlayer)) {
            return;
        }

        BlockEntity blockEntity = serverPlayer.level().getBlockEntity(payload.blockPos);
        if (blockEntity instanceof FrequencyTestBlockEntity frequencyTestBlockEntity) {
            frequencyTestBlockEntity.setSettings(payload.frequencyPerWindow, payload.outputStrength);
        }
    }

    /**
     * 返回 payload 类型。
     *
     * @return 测试方块设置更新 payload 类型。
     */
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
