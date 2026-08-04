package com.github.zworion.network.payload;

import com.github.zworion.chip.block.LogicChipBlockEntity;
import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.service.ChipConfigurationValidation;
import com.github.zworion.chip.service.ChipConfigurationValidator;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.network.codec.LogicGraphStreamCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.EnumMap;

import static com.github.zworion.ChipForge.MODID;

/**
 * 客户端提交草稿配置的 C2S payload。
 *
 * <p>该 payload 同时携带名称、阈值、六面配置和客户端草稿逻辑图。
 * 服务端会重新定位 BlockEntity 并完整校验图结构，不信任客户端直接提交的数据。</p>
 *
 * @param containerId 客户端当前打开菜单的容器 ID，用于防止旧界面或伪造界面提交。
 * @param blockPos 芯片方块坐标，用于服务端重新定位目标 BlockEntity。
 * @param name 玩家输入的芯片名称。
 * @param threshold 全局真假判断阈值，合法范围为 1-15。
 * @param faceConfig 六个物理面的输入、输出、禁用配置。
 * @param graph 客户端当前草稿逻辑图。
 */
public record SaveDraftPayload(
        int containerId,
        BlockPos blockPos,
        String name,
        int threshold,
        FaceConfig faceConfig,
        LogicGraph graph
) implements CustomPacketPayload {
    /**
     * payload 类型标识。
     *
     * <p>该资源路径会参与客户端和服务端的网络协商，发布后改名会破坏旧版本兼容性。
     * NeoForge 21.11.45 当前源码映射使用 Identifier 作为资源标识类名，对应旧文档中的 ResourceLocation。</p>
     */
    public static final Type<SaveDraftPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "save_draft"));

    /**
     * 芯片名称网络传输长度上限。
     *
     * <p>该值需要与打开菜单时同步名称的上限保持一致，避免客户端能保存但重新打开时读取失败。</p>
     */
    private static final int MAX_NAME_LENGTH = 64;

    /**
     * 草稿保存 payload 编解码器。
     *
     * <p>这里手写编码顺序，避免为临时最小 GUI 引入额外 JSON/NBT 网络格式。</p>
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, SaveDraftPayload> STREAM_CODEC = CustomPacketPayload.codec(
            SaveDraftPayload::write,
            SaveDraftPayload::read
    );

    /**
     * 将 payload 写入网络缓冲区。
     *
     * @param buffer 目标网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(containerId);
        buffer.writeBlockPos(blockPos);
        buffer.writeUtf(name, MAX_NAME_LENGTH);
        buffer.writeVarInt(threshold);
        writeFaceConfig(buffer, faceConfig);
        LogicGraphStreamCodec.write(buffer, graph);
    }

    /**
     * 从网络缓冲区读取 payload。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的草稿保存 payload。
     */
    private static SaveDraftPayload read(RegistryFriendlyByteBuf buffer) {
        return new SaveDraftPayload(
                buffer.readVarInt(),
                buffer.readBlockPos(),
                buffer.readUtf(MAX_NAME_LENGTH),
                buffer.readVarInt(),
                readFaceConfig(buffer),
                LogicGraphStreamCodec.read(buffer)
        );
    }

    /**
     * 写入六面配置。
     *
     * @param buffer 目标网络缓冲区。
     * @param faceConfig 要写入的六面配置。
     */
    private static void writeFaceConfig(RegistryFriendlyByteBuf buffer, FaceConfig faceConfig) {
        for (Direction direction : Direction.values()) {
            buffer.writeEnum(faceConfig.mode(direction));
        }
    }

    /**
     * 读取六面配置。
     *
     * @param buffer 来源网络缓冲区。
     * @return 归一化后的六面配置。
     */
    private static FaceConfig readFaceConfig(RegistryFriendlyByteBuf buffer) {
        EnumMap<Direction, FaceMode> modes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            modes.put(direction, buffer.readEnum(FaceMode.class));
        }
        return new FaceConfig(modes);
    }

    /**
     * 处理服务端收到的草稿保存请求。
     *
     * <p>NeoForge 网络线程可能不是主线程，因此实际世界读写必须通过 enqueueWork 切回服务端主线程。</p>
     *
     * @param payload 客户端提交的草稿配置。
     * @param context payload 上下文。
     */
    public static void handle(SaveDraftPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOnServerThread(payload, context.player()));
    }

    /**
     * 在服务端主线程执行草稿保存。
     *
     * @param payload 客户端提交的草稿配置。
     * @param player 触发保存的玩家。
     */
    private static void handleOnServerThread(SaveDraftPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!(serverPlayer.containerMenu instanceof ChipEditorMenu menu)
                || menu.containerId != payload.containerId
                || !menu.blockPos().equals(payload.blockPos)
                || !menu.stillValid(serverPlayer)) {
            fail(serverPlayer, "message.chipforge.chip.save_failed.invalid_menu");
            return;
        }

        BlockEntity blockEntity = serverPlayer.level().getBlockEntity(payload.blockPos);
        if (!(blockEntity instanceof LogicChipBlockEntity chipBlockEntity)) {
            fail(serverPlayer, "message.chipforge.chip.save_failed.invalid_target");
            return;
        }

        ChipSnapshot current = chipBlockEntity.snapshot();
        if (current.status() != ChipStatus.DRAFT) {
            fail(serverPlayer, "message.chipforge.chip.save_failed.not_draft");
            return;
        }

        ChipConfigurationValidation validation = ChipConfigurationValidator.validate(current, payload.name, payload.threshold, payload.faceConfig, payload.graph);
        if (!validation.valid()) {
            fail(serverPlayer, "message.chipforge.chip.save_failed.reason", validation.errors().getFirst());
            return;
        }

        chipBlockEntity.setSnapshot(validation.draft());
        serverPlayer.closeContainer();
        serverPlayer.sendSystemMessage(Component.translatable("message.chipforge.chip.saved"));
    }

    /**
     * 向玩家发送保存失败提示。
     *
     * @param player 目标玩家。
     * @param translationKey 本地化键。
     * @param args 本地化参数。
     */
    private static void fail(ServerPlayer player, String translationKey, Object... args) {
        player.sendSystemMessage(Component.translatable(translationKey, args));
    }

    /**
     * 返回 payload 类型。
     *
     * @return 草稿保存 payload 类型。
     */
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
