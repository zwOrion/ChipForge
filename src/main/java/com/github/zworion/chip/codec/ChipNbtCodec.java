package com.github.zworion.chip.codec;

import com.github.zworion.ChipForge;
import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.chip.model.BurntChipMetadata;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.codec.LogicGraphNbtCodec;
import com.github.zworion.logic.model.LogicGraph;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 芯片快照 NBT 编解码器。
 *
 * <p>该类是芯片 BlockEntity 静态配置的唯一 NBT 结构入口。正常芯片写入完整静态配置；
 * 熔毁芯片只写入 status 和 metadata，确保内部逻辑图、面配置、阈值等数据无法恢复。</p>
 */
public final class ChipNbtCodec {
    /**
     * 工具类不允许实例化。
     */
    private ChipNbtCodec() {
    }

    /**
     * 将芯片快照写入 NBT。
     *
     * @param chip 待写入的芯片快照。
     * @return 符合当前 schema 的 CompoundTag。
     */
    public static CompoundTag write(ChipSnapshot chip) {
        if (chip.status() == ChipStatus.BURNT) {
            return writeBurnt(chip);
        }
        return writeNormal(chip);
    }

    /**
     * 从 NBT 安全读取芯片快照。
     *
     * <p>如果 NBT 缺字段、枚举值非法或逻辑图损坏，会记录明确日志，并安全降级为指定等级的新草稿芯片。</p>
     *
     * @param tag 原始芯片 NBT。
     * @param fallbackTier 安全降级时使用的芯片等级。
     * @return 读取成功的芯片快照，或降级后的新草稿快照。
     */
    public static ChipSnapshot readOrNewDraft(CompoundTag tag, ChipTier fallbackTier) {
        try {
            return read(tag);
        } catch (RuntimeException exception) {
            ChipForge.LOGGER.warn("芯片 NBT 读取失败，已安全降级为新的草稿芯片。原始 NBT: {}", tag, exception);
            return ChipSnapshot.newDraft(fallbackTier);
        }
    }

    /**
     * 从新版 Minecraft ValueInput 安全读取芯片快照。
     *
     * <p>1.21.11 的 BlockEntity 持久化入口不再直接传入 CompoundTag。这里把当前 schema 使用到的字段重建为
     * CompoundTag 后复用既有读取逻辑，确保 BlockEntity 层不会拥有第二套芯片 NBT 解析规则。</p>
     *
     * @param input BlockEntity 加载阶段传入的值读取器。
     * @param fallbackTier 安全降级时使用的芯片等级。
     * @return 读取成功的芯片快照，或降级后的新草稿快照。
     */
    public static ChipSnapshot readOrNewDraft(ValueInput input, ChipTier fallbackTier) {
        CompoundTag tag = valueInputToTag(input);
        return readOrNewDraft(tag, fallbackTier);
    }

    /**
     * 从 NBT 读取芯片快照。
     *
     * @param tag 原始芯片 NBT。
     * @return 解码后的芯片快照。
     */
    public static ChipSnapshot read(CompoundTag tag) {
        ChipStatus status = readStatus(tag);
        if (status == ChipStatus.BURNT) {
            return readBurnt(tag);
        }
        return readNormal(tag, status);
    }

    /**
     * 将 ValueInput 中的芯片字段重建为 CompoundTag。
     *
     * <p>该转换只覆盖 ChipNbtKeys 声明的当前芯片 schema 字段。BlockEntity 坐标、id、组件等 Minecraft 自有字段
     * 由父类处理，不能混入芯片领域模型。</p>
     *
     * @param input BlockEntity 加载阶段传入的值读取器。
     * @return 可交给既有 CompoundTag codec 的芯片 NBT。
     */
    private static CompoundTag valueInputToTag(ValueInput input) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(ChipNbtKeys.SCHEMA_VERSION, input.getIntOr(ChipNbtKeys.SCHEMA_VERSION, ChipNbtKeys.CURRENT_SCHEMA_VERSION));
        tag.putString(ChipNbtKeys.CHIP_ID, input.getStringOr(ChipNbtKeys.CHIP_ID, ""));
        tag.putString(ChipNbtKeys.TIER, input.getStringOr(ChipNbtKeys.TIER, ""));
        tag.putString(ChipNbtKeys.STATUS, input.getStringOr(ChipNbtKeys.STATUS, ChipStatus.DRAFT.serializedName()));
        tag.putString(ChipNbtKeys.NAME, input.getStringOr(ChipNbtKeys.NAME, ""));
        tag.putInt(ChipNbtKeys.THRESHOLD, input.getIntOr(ChipNbtKeys.THRESHOLD, ChipSnapshot.DEFAULT_THRESHOLD));
        tag.putInt(ChipNbtKeys.CURE_COUNT, input.getIntOr(ChipNbtKeys.CURE_COUNT, 0));
        tag.putInt(ChipNbtKeys.LAST_SEALED_COMPLEXITY, input.getIntOr(ChipNbtKeys.LAST_SEALED_COMPLEXITY, 0));
        input.read(ChipNbtKeys.FACES, CompoundTag.CODEC)
                .ifPresent(faces -> tag.put(ChipNbtKeys.FACES, faces));
        input.read(ChipNbtKeys.GRAPH, CompoundTag.CODEC)
                .ifPresent(graph -> tag.put(ChipNbtKeys.GRAPH, graph));
        input.read(ChipNbtKeys.METADATA, CompoundTag.CODEC)
                .ifPresent(metadata -> tag.put(ChipNbtKeys.METADATA, metadata));
        return tag;
    }

    /**
     * 写入正常芯片 NBT。
     *
     * @param chip 非熔毁芯片快照。
     * @return 包含完整静态配置的 CompoundTag。
     */
    private static CompoundTag writeNormal(ChipSnapshot chip) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(ChipNbtKeys.SCHEMA_VERSION, chip.schemaVersion());
        tag.putString(ChipNbtKeys.CHIP_ID, chip.chipId().toString());
        tag.putString(ChipNbtKeys.TIER, chip.tier().serializedName());
        tag.putString(ChipNbtKeys.STATUS, chip.status().serializedName());
        tag.putString(ChipNbtKeys.NAME, chip.name());
        tag.putInt(ChipNbtKeys.THRESHOLD, chip.threshold());
        tag.putInt(ChipNbtKeys.CURE_COUNT, chip.cureCount());
        tag.putInt(ChipNbtKeys.LAST_SEALED_COMPLEXITY, chip.lastSealedComplexity());
        tag.put(ChipNbtKeys.FACES, writeFaceConfig(chip.faceConfig()));
        tag.put(ChipNbtKeys.GRAPH, LogicGraphNbtCodec.write(chip.graph()));
        return tag;
    }

    /**
     * 写入熔毁芯片 NBT。
     *
     * <p>这里刻意不写 chipId、schemaVersion、faces、graph、threshold、cureCount 等字段，
     * 以满足“熔毁后只保留 status 和 metadata”的恢复阻断要求。</p>
     *
     * @param chip 熔毁芯片快照。
     * @return 只包含 status 和 metadata 的 CompoundTag。
     */
    private static CompoundTag writeBurnt(ChipSnapshot chip) {
        CompoundTag tag = new CompoundTag();
        tag.putString(ChipNbtKeys.STATUS, ChipStatus.BURNT.serializedName());
        tag.put(ChipNbtKeys.METADATA, writeBurntMetadata(chip.burntMetadata().orElseThrow()));
        return tag;
    }

    /**
     * 读取正常芯片 NBT。
     *
     * @param tag 原始芯片 NBT。
     * @param status 已读取出的非熔毁状态。
     * @return 正常芯片快照。
     */
    private static ChipSnapshot readNormal(CompoundTag tag, ChipStatus status) {
        int schemaVersion = tag.getIntOr(ChipNbtKeys.SCHEMA_VERSION, ChipNbtKeys.CURRENT_SCHEMA_VERSION);
        UUID chipId = readUuid(tag);
        ChipTier tier = readTier(tag);
        String name = tag.getStringOr(ChipNbtKeys.NAME, "");
        int threshold = tag.getIntOr(ChipNbtKeys.THRESHOLD, ChipSnapshot.DEFAULT_THRESHOLD);
        int cureCount = tag.getIntOr(ChipNbtKeys.CURE_COUNT, 0);
        int lastSealedComplexity = tag.getIntOr(ChipNbtKeys.LAST_SEALED_COMPLEXITY, 0);
        FaceConfig faceConfig = readFaceConfig(tag.getCompoundOrEmpty(ChipNbtKeys.FACES));
        LogicGraph graph = LogicGraphNbtCodec.read(tag.getCompoundOrEmpty(ChipNbtKeys.GRAPH));
        return new ChipSnapshot(
                schemaVersion,
                chipId,
                tier,
                status,
                name,
                threshold,
                cureCount,
                lastSealedComplexity,
                faceConfig,
                graph,
                Optional.empty()
        );
    }

    /**
     * 读取熔毁芯片 NBT。
     *
     * @param tag 原始熔毁芯片 NBT。
     * @return 只包含 metadata 语义的熔毁快照。
     */
    private static ChipSnapshot readBurnt(CompoundTag tag) {
        BurntChipMetadata metadata = readBurntMetadata(tag.getCompoundOrEmpty(ChipNbtKeys.METADATA));
        return ChipSnapshot.burntSnapshot(UUID.randomUUID(), metadata.tier(), metadata.complexity(), metadata.burnReason());
    }

    /**
     * 写入六面配置。
     *
     * @param faceConfig 六面配置。
     * @return 方向名到面模式名的 CompoundTag。
     */
    private static CompoundTag writeFaceConfig(FaceConfig faceConfig) {
        CompoundTag tag = new CompoundTag();
        for (Direction direction : Direction.values()) {
            tag.putString(directionKey(direction), faceConfig.mode(direction).serializedName());
        }
        return tag;
    }

    /**
     * 读取六面配置。
     *
     * @param tag 六面配置 CompoundTag。
     * @return 解码后的 FaceConfig；缺失或非法方向按禁用处理。
     */
    private static FaceConfig readFaceConfig(CompoundTag tag) {
        Map<Direction, FaceMode> modes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            String modeName = tag.getStringOr(directionKey(direction), FaceMode.DISABLED.serializedName());
            FaceMode mode = FaceMode.fromSerializedName(modeName).orElse(FaceMode.DISABLED);
            modes.put(direction, mode);
        }
        return new FaceConfig(modes);
    }

    /**
     * 写入熔毁 metadata。
     *
     * @param metadata 熔毁芯片元数据。
     * @return metadata CompoundTag。
     */
    private static CompoundTag writeBurntMetadata(BurntChipMetadata metadata) {
        CompoundTag tag = new CompoundTag();
        tag.putString(ChipNbtKeys.TIER, metadata.tier().serializedName());
        tag.putInt(ChipNbtKeys.COMPLEXITY, metadata.complexity());
        tag.putString(ChipNbtKeys.BURN_REASON, metadata.burnReason().serializedName());
        return tag;
    }

    /**
     * 读取熔毁 metadata。
     *
     * @param tag metadata CompoundTag。
     * @return 熔毁芯片元数据。
     */
    private static BurntChipMetadata readBurntMetadata(CompoundTag tag) {
        ChipTier tier = ChipTier.fromSerializedName(tag.getStringOr(ChipNbtKeys.TIER, ""))
                .orElseThrow(() -> new IllegalArgumentException("熔毁芯片 metadata 缺少有效 tier"));
        int complexity = tag.getIntOr(ChipNbtKeys.COMPLEXITY, 0);
        BurnReason reason = BurnReason.fromSerializedName(tag.getStringOr(ChipNbtKeys.BURN_REASON, ""))
                .orElseThrow(() -> new IllegalArgumentException("熔毁芯片 metadata 缺少有效 burnReason"));
        return new BurntChipMetadata(tier, complexity, reason);
    }

    /**
     * 读取芯片状态。
     *
     * @param tag 芯片根 NBT。
     * @return 解码后的芯片状态，缺省为草稿状态。
     */
    private static ChipStatus readStatus(CompoundTag tag) {
        String statusName = tag.getStringOr(ChipNbtKeys.STATUS, ChipStatus.DRAFT.serializedName());
        return ChipStatus.fromSerializedName(statusName)
                .orElseThrow(() -> new IllegalArgumentException("未知芯片状态: " + statusName));
    }

    /**
     * 读取芯片等级。
     *
     * @param tag 芯片根 NBT。
     * @return 解码后的芯片等级。
     */
    private static ChipTier readTier(CompoundTag tag) {
        String tierName = tag.getStringOr(ChipNbtKeys.TIER, "");
        return ChipTier.fromSerializedName(tierName)
                .orElseThrow(() -> new IllegalArgumentException("未知芯片等级: " + tierName));
    }

    /**
     * 读取芯片 UUID。
     *
     * @param tag 芯片根 NBT。
     * @return 解码后的 UUID。
     */
    private static UUID readUuid(CompoundTag tag) {
        String chipId = tag.getStringOr(ChipNbtKeys.CHIP_ID, "");
        if (chipId.isBlank()) {
            throw new IllegalArgumentException("芯片 NBT 缺少 chipId");
        }
        return UUID.fromString(chipId);
    }

    /**
     * 获取方向字段名。
     *
     * @param direction Minecraft 方块方向。
     * @return 稳定小写方向名，例如 north、south。
     */
    private static String directionKey(Direction direction) {
        return direction.getSerializedName();
    }
}
