package com.github.zworion.network.payload;

import com.github.zworion.chip.block.LogicChipBlockEntity;
import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipValidationResult;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.chip.service.CureMaterialCost;
import com.github.zworion.chip.service.CuringCosts;
import com.github.zworion.chip.service.LifetimeBurnPolicy;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.validation.ValidationResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

import static com.github.zworion.ChipForge.MODID;

/**
 * 客户端请求固化当前草稿芯片的 C2S payload。
 *
 * <p>该 payload 会随固化请求携带当前草稿界面的名称、阈值和六面配置。服务端在固化前先用这些值生成临时草稿快照，
 * 再执行完整校验、材料扣除和状态转换，避免玩家必须先保存草稿再点击固化。</p>
 *
 * @param containerId 客户端当前打开菜单的容器 ID，用于防止旧界面或伪造界面提交。
 * @param blockPos 芯片方块坐标，用于服务端重新定位目标 BlockEntity。
 * @param name 玩家输入的芯片名称。
 * @param threshold 全局真假判断阈值，合法范围为 0-15。
 * @param faceConfig 六个物理面的输入、输出、禁用配置。
 */
public record CureChipPayload(
        int containerId,
        BlockPos blockPos,
        String name,
        int threshold,
        FaceConfig faceConfig
) implements CustomPacketPayload {
    /**
     * payload 类型标识。
     *
     * <p>该资源路径是网络协议的一部分，发布后改名需要做协议兼容处理。</p>
     */
    public static final Type<CureChipPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "cure_chip"));

    /**
     * 芯片名称网络传输长度上限。
     */
    private static final int MAX_NAME_LENGTH = 64;

    /**
     * 固化 payload 编解码器。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, CureChipPayload> STREAM_CODEC = CustomPacketPayload.codec(
            CureChipPayload::write,
            CureChipPayload::read
    );

    /**
     * 逻辑图校验和复杂度计算服务。
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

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
    }

    /**
     * 从网络缓冲区读取 payload。
     *
     * @param buffer 来源网络缓冲区。
     * @return 解码后的固化 payload。
     */
    private static CureChipPayload read(RegistryFriendlyByteBuf buffer) {
        return new CureChipPayload(
                buffer.readVarInt(),
                buffer.readBlockPos(),
                buffer.readUtf(MAX_NAME_LENGTH),
                buffer.readVarInt(),
                readFaceConfig(buffer)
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
     * 处理服务端收到的固化请求。
     *
     * @param payload 客户端提交的固化请求。
     * @param context payload 上下文。
     */
    public static void handle(CureChipPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOnServerThread(payload, context.player()));
    }

    /**
     * 在服务端主线程执行固化流程。
     *
     * @param payload 客户端提交的固化请求。
     * @param player 触发固化的玩家。
     */
    private static void handleOnServerThread(CureChipPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!(serverPlayer.containerMenu instanceof ChipEditorMenu menu)
                || menu.containerId != payload.containerId
                || !menu.blockPos().equals(payload.blockPos)
                || !menu.stillValid(serverPlayer)) {
            fail(serverPlayer, "message.chipforge.chip.cure_failed.invalid_menu");
            return;
        }

        BlockEntity blockEntity = serverPlayer.level().getBlockEntity(payload.blockPos);
        if (!(blockEntity instanceof LogicChipBlockEntity chipBlockEntity)) {
            fail(serverPlayer, "message.chipforge.chip.cure_failed.invalid_target");
            return;
        }

        ChipSnapshot current = chipBlockEntity.snapshot();
        if (current.status() != ChipStatus.DRAFT) {
            fail(serverPlayer, "message.chipforge.chip.cure_failed.not_draft");
            return;
        }

        SealValidation validation = validateSeal(current, payload);
        if (!validation.errors().isEmpty()) {
            fail(serverPlayer, "message.chipforge.chip.cure_failed.reason", validation.errors().getFirst());
            return;
        }

        List<CureMaterialCost> costs = CuringCosts.forTierAndComplexity(current.tier(), validation.complexity());
        Optional<CureMaterialCost> missingCost = firstMissingCost(serverPlayer, costs);
        if (missingCost.isPresent()) {
            CureMaterialCost cost = missingCost.get();
            fail(serverPlayer, "message.chipforge.chip.cure_failed.missing_material", cost.item().getName(), cost.count());
            return;
        }

        consumeCosts(serverPlayer, costs);
        ChipSnapshot sealed = validation.draft().sealed(validation.complexity());
        ServerLevel serverLevel = serverPlayer.level();
        ChipSnapshot result = applyLifetimeBurnIfNeeded(sealed, serverLevel);
        chipBlockEntity.setSnapshot(result);
        if (result.status() == ChipStatus.SEALED) {
            recomputeAndNotify(serverLevel, payload.blockPos, chipBlockEntity);
        } else {
            spawnLifetimeBurnSmoke(serverLevel, payload.blockPos);
        }
        serverPlayer.closeContainer();
        if (result.status() == ChipStatus.SEALED) {
            serverPlayer.sendSystemMessage(Component.translatable("message.chipforge.chip.cured", validation.complexity(), sealed.cureCount()));
        }
    }

    /**
     * 根据本次固化后的次数执行寿命熔毁判定。
     *
     * <p>材料已经扣除，sealed 也已经把固化次数加一。若命中寿命概率，返回只保留 metadata 的熔毁快照；
     * 若未命中，则返回原始已固化快照。</p>
     *
     * @param sealed 本次固化后的快照。
     * @param level 服务端世界，用于取得随机数源。
     * @return 已固化快照或寿命熔毁快照。
     */
    private static ChipSnapshot applyLifetimeBurnIfNeeded(ChipSnapshot sealed, ServerLevel level) {
        double randomRoll = level.getRandom().nextDouble();
        if (!LifetimeBurnPolicy.shouldBurn(sealed.tier(), sealed.cureCount(), randomRoll)) {
            return sealed;
        }
        return sealed.burnt(BurnReason.LIFETIME);
    }

    /**
     * 校验固化请求并构造待固化草稿快照。
     *
     * @param current 服务端当前芯片快照。
     * @param payload 客户端提交的固化请求。
     * @return 包含草稿快照、复杂度和错误信息的校验结果。
     */
    private static SealValidation validateSeal(ChipSnapshot current, CureChipPayload payload) {
        if (!ChipSnapshot.isThresholdInRange(payload.threshold)) {
            return SealValidation.failed(current, "阈值必须在 0-15 之间");
        }

        ChipSnapshot draft = current.withDraftData(payload.name, payload.threshold, payload.faceConfig, current.graph());
        ChipValidationResult chipValidation = draft.validateEditableConfiguration();
        if (!chipValidation.valid()) {
            return SealValidation.failed(draft, chipValidation.errors());
        }

        LogicGraph graph = draft.graph();
        ValidationResult graphValidation = LOGIC_ENGINE.validate(graph, draft.faceConfig());
        if (!graphValidation.valid()) {
            return SealValidation.failed(draft, graphValidation.errors());
        }

        int complexity = LOGIC_ENGINE.complexityOf(graph);
        if (complexity > draft.tier().complexityLimit()) {
            return SealValidation.failed(draft, "复杂度不能超过芯片等级上限");
        }
        return new SealValidation(draft, complexity, List.of());
    }

    /**
     * 查找玩家缺少的第一项材料。
     *
     * @param player 服务端玩家。
     * @param costs 固化材料成本列表。
     * @return 玩家库存不足时返回缺少的成本项；创造模式或材料足够时返回空。
     */
    private static Optional<CureMaterialCost> firstMissingCost(ServerPlayer player, List<CureMaterialCost> costs) {
        if (player.hasInfiniteMaterials()) {
            return Optional.empty();
        }
        for (CureMaterialCost cost : costs) {
            if (countItem(player.getInventory(), cost.item()) < cost.count()) {
                return Optional.of(cost);
            }
        }
        return Optional.empty();
    }

    /**
     * 从玩家库存扣除固化材料。
     *
     * <p>扣除前已经完成库存二次校验。创造模式玩家拥有无限材料，不执行实际扣除。</p>
     *
     * @param player 服务端玩家。
     * @param costs 固化材料成本列表。
     */
    private static void consumeCosts(ServerPlayer player, List<CureMaterialCost> costs) {
        if (player.hasInfiniteMaterials()) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (CureMaterialCost cost : costs) {
            removeItem(inventory, cost.item(), cost.count());
        }
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    /**
     * 统计玩家主库存中的指定物品数量。
     *
     * @param inventory 玩家主库存。
     * @param item 要统计的物品。
     * @return 库存中该物品总数量。
     */
    private static int countItem(Inventory inventory, Item item) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * 从玩家主库存移除指定数量物品。
     *
     * @param inventory 玩家主库存。
     * @param item 要移除的物品。
     * @param count 要移除的数量。
     */
    private static void removeItem(Inventory inventory, Item item, int count) {
        int remaining = count;
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(item)) {
                continue;
            }
            int removed = Math.min(remaining, stack.getCount());
            stack.shrink(removed);
            remaining -= removed;
            if (stack.isEmpty()) {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }
    }

    /**
     * 固化后立即按当前邻居红石信号重算输出，并在输出变化时通知邻居。
     *
     * @param level 服务端世界。
     * @param blockPos 芯片方块坐标。
     * @param chipBlockEntity 已固化的芯片 BlockEntity。
     */
    private static void recomputeAndNotify(ServerLevel level, BlockPos blockPos, LogicChipBlockEntity chipBlockEntity) {
        if (!chipBlockEntity.recomputeOutput(level)) {
            return;
        }
        BlockState state = level.getBlockState(blockPos);
        level.updateNeighborsAt(blockPos, state.getBlock());
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(blockPos.relative(direction), state.getBlock());
        }
    }

    /**
     * 生成寿命熔毁时的烟雾粒子。
     *
     * <p>需求要求寿命熔毁保持无提示，因此这里只给出世界内的视觉反馈，不发送聊天消息。</p>
     *
     * @param level 服务端世界。
     * @param blockPos 熔毁芯片坐标。
     */
    private static void spawnLifetimeBurnSmoke(ServerLevel level, BlockPos blockPos) {
        level.sendParticles(
                ParticleTypes.SMOKE,
                blockPos.getX() + 0.5D,
                blockPos.getY() + 0.6D,
                blockPos.getZ() + 0.5D,
                12,
                0.25D,
                0.25D,
                0.25D,
                0.02D
        );
    }

    /**
     * 向玩家发送固化失败提示。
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
     * @return 固化 payload 类型。
     */
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * 固化校验内部结果。
     *
     * @param draft 已合并客户端草稿字段的待固化快照。
     * @param complexity 逻辑图复杂度。
     * @param errors 校验错误列表；空列表代表可以继续执行材料校验。
     */
    private record SealValidation(
            ChipSnapshot draft,
            int complexity,
            List<String> errors
    ) {
        /**
         * 创建失败结果。
         *
         * @param draft 当前草稿快照。
         * @param error 单条错误信息。
         * @return 失败的固化校验结果。
         */
        private static SealValidation failed(ChipSnapshot draft, String error) {
            return failed(draft, List.of(error));
        }

        /**
         * 创建失败结果。
         *
         * @param draft 当前草稿快照。
         * @param errors 错误信息列表。
         * @return 失败的固化校验结果。
         */
        private static SealValidation failed(ChipSnapshot draft, List<String> errors) {
            return new SealValidation(draft, 0, errors);
        }
    }
}
