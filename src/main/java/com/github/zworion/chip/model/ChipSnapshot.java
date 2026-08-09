package com.github.zworion.chip.model;

import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * 芯片静态配置快照。
 *
 * <p>该对象是芯片 BlockEntity NBT、GUI 同步、固化服务和复制逻辑之间传递的领域模型。
 * 它只描述静态配置和生命周期状态，不包含“最后活跃时间”“频率窗口”等运行时状态。</p>
 *
 * @param schemaVersion 芯片 NBT schema 版本。
 * @param chipId 芯片唯一身份；复制芯片必须生成新 UUID。
 * @param tier 芯片等级。
 * @param status 芯片生命周期状态。
 * @param name 玩家可编辑名称；空值会归一化为默认名称。
 * @param threshold 全局逻辑阈值，正常芯片合法范围为 1-15；熔毁芯片内部清理时固定写 0。
 * @param cureCount 已固化次数，调整不增加次数，再次固化才递增。
 * @param lastSealedComplexity 最后一次固化时的复杂度。
 * @param faceConfig 六个物理面的输入、输出、禁用配置。
 * @param graph 芯片内部组合逻辑图。
 * @param burntMetadata 熔毁芯片保留的最小回收元数据。
 */
public record ChipSnapshot(
        int schemaVersion,
        UUID chipId,
        ChipTier tier,
        ChipStatus status,
        String name,
        int threshold,
        int cureCount,
        int lastSealedComplexity,
        FaceConfig faceConfig,
        LogicGraph graph,
        Optional<BurntChipMetadata> burntMetadata
) {
    /**
     * 当前芯片快照 schema 版本。
     */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * 新建草稿芯片的默认阈值。
     */
    public static final int DEFAULT_THRESHOLD = 1;

    /**
     * 正常芯片红石信号阈值最小值。
     *
     * <p>0 会让所有红石强度都被判断为真，编辑体验和玩家直觉都较差，因此正常芯片配置从 1 开始。
     * 熔毁芯片清理数据时仍允许模型内部把 threshold 置 0，但不会走正常配置校验。</p>
     */
    public static final int MIN_THRESHOLD = 1;

    /**
     * 红石信号阈值最大值。
     */
    public static final int MAX_THRESHOLD = 15;

    /**
     * 归一化和校验芯片快照。
     *
     * <p>正常芯片必须保留名称、阈值、面配置和逻辑图；熔毁芯片必须清空这些可恢复数据，
     * 只保留 metadata，从模型层防止熔毁芯片被恢复使用。</p>
     */
    public ChipSnapshot {
        if (schemaVersion <= 0) {
            throw new IllegalArgumentException("schemaVersion must be positive");
        }
        Objects.requireNonNull(chipId, "chipId");
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(burntMetadata, "burntMetadata");

        if (status == ChipStatus.BURNT) {
            /*
             * 熔毁芯片是不可恢复终态。这里强制清空所有可恢复逻辑数据，
             * 避免后续 NBT 写入或 GUI 同步不小心保留内部电路。
             */
            BurntChipMetadata metadata = burntMetadata.orElseThrow(
                    () -> new IllegalArgumentException("burnt chip requires metadata")
            );
            name = "";
            threshold = 0;
            cureCount = 0;
            lastSealedComplexity = metadata.complexity();
            faceConfig = FaceConfig.allDisabled();
            graph = LogicGraph.empty();
        } else {
            name = normalizeName(chipId, name);
            requireThresholdInRange(threshold);
            Objects.requireNonNull(faceConfig, "faceConfig");
            Objects.requireNonNull(graph, "graph");
            if (burntMetadata.isPresent()) {
                /*
                 * 非熔毁芯片不能携带 metadata，否则可能让回收站或调试工具误判芯片状态。
                 */
                throw new IllegalArgumentException("non-burnt chip cannot contain burnt metadata");
            }
        }

        if (cureCount < 0) {
            throw new IllegalArgumentException("cureCount must be non-negative");
        }
        if (lastSealedComplexity < 0) {
            throw new IllegalArgumentException("lastSealedComplexity must be non-negative");
        }
    }

    /**
     * 创建带随机 UUID 的草稿芯片。
     *
     * @param tier 芯片等级。
     * @return 新建草稿芯片快照。
     */
    public static ChipSnapshot newDraft(ChipTier tier) {
        return newDraft(UUID.randomUUID(), tier);
    }

    /**
     * 创建指定 UUID 的草稿芯片。
     *
     * @param chipId 芯片唯一身份。
     * @param tier 芯片等级。
     * @return 默认名称、默认阈值、六面禁用、空逻辑图的草稿快照。
     */
    public static ChipSnapshot newDraft(UUID chipId, ChipTier tier) {
        return new ChipSnapshot(
                CURRENT_SCHEMA_VERSION,
                chipId,
                tier,
                ChipStatus.DRAFT,
                defaultName(chipId),
                DEFAULT_THRESHOLD,
                0,
                0,
                FaceConfig.allDisabled(),
                LogicGraph.empty(),
                Optional.empty()
        );
    }

    /**
     * 判断当前芯片是否仍是未被玩家修改过的原厂默认草稿。
     *
     * <p>新放置的空芯片会生成随机 chipId 和默认名称，但这些字段只是 BlockEntity 内部身份，
     * 不代表玩家已经编辑过芯片。挖掘掉落时可用该判断决定是否省略 NBT，让“完全没动过”的芯片继续与
     * 合成得到的普通芯片堆叠。只要玩家保存过面配置、逻辑图、名称、阈值，或芯片已经固化/熔毁，
     * 该方法都会返回 false，确保有意义的芯片数据不会丢失。</p>
     *
     * @return 当前快照等价于新建默认草稿时返回 true。
     */
    public boolean isPristineDraft() {
        return status == ChipStatus.DRAFT
                && name.equals(defaultName(chipId))
                && threshold == DEFAULT_THRESHOLD
                && cureCount == 0
                && lastSealedComplexity == 0
                && faceConfig.isAllDisabled()
                && graph.equals(LogicGraph.empty())
                && burntMetadata.isEmpty();
    }

    /**
     * 用编辑器提交的数据创建草稿快照。
     *
     * @param name 玩家输入名称；空白时会使用默认名称。
     * @param threshold 全局阈值，必须在 1-15。
     * @param faceConfig 六面配置。
     * @param graph 内部逻辑图。
     * @return 状态为 DRAFT 的新快照。
     */
    public ChipSnapshot withDraftData(String name, int threshold, FaceConfig faceConfig, LogicGraph graph) {
        ensureNotBurnt();
        return new ChipSnapshot(
                schemaVersion,
                chipId,
                tier,
                ChipStatus.DRAFT,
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
     * 创建固化后的快照。
     *
     * @param sealedComplexity 本次固化时计算出的逻辑复杂度。
     * @return 状态为 SEALED、固化次数加一的新快照。
     */
    public ChipSnapshot sealed(int sealedComplexity) {
        requireTransition(ChipStatus.SEALED);
        if (sealedComplexity < 0) {
            throw new IllegalArgumentException("sealedComplexity must be non-negative");
        }
        return new ChipSnapshot(
                schemaVersion,
                chipId,
                tier,
                ChipStatus.SEALED,
                name,
                threshold,
                cureCount + 1,
                sealedComplexity,
                faceConfig,
                graph,
                Optional.empty()
        );
    }

    /**
     * 创建进入调整后的草稿快照。
     *
     * @return 保留逻辑图、名称、阈值和面配置，但状态回到 DRAFT 的新快照。
     */
    public ChipSnapshot adjusted() {
        requireTransition(ChipStatus.DRAFT);
        return new ChipSnapshot(
                schemaVersion,
                chipId,
                tier,
                ChipStatus.DRAFT,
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
     * 围绕指定方块面旋转芯片物理朝向。
     *
     * <p>该操作会同时旋转六面配置和逻辑图中的外部 pin 引用。内部元件和元件之间的连线不变，
     * 但凡是连接到 pin:north、pin:east 等物理引脚的线都必须跟着面配置一起搬运。
     * 否则玩家看到的输入/输出面已经旋转，内部逻辑却仍然监听旧方向，会表现为“元件不接收当前输入”。</p>
     *
     * @param clickedFace 玩家点击到的方块面。
     * @return 保持状态和业务数据不变、物理引脚引用整体旋转后的新快照。
     */
    public ChipSnapshot rotatedFaces(Direction clickedFace) {
        ensureNotBurnt();
        return new ChipSnapshot(
                schemaVersion,
                chipId,
                tier,
                status,
                name,
                threshold,
                cureCount,
                lastSealedComplexity,
                faceConfig.rotatedClockwiseAround(clickedFace),
                rotateGraphExternalPins(graph, clickedFace),
                Optional.empty()
        );
    }

    /**
     * 旋转逻辑图中引用的外部物理引脚。
     *
     * <p>旋转工具表达的是整块芯片绕物理轴旋转 90 度，因此外部 pin 方向也要跟着变。
     * 这里只改 PortRef 的 ownerId，保留 wire id、端口 id、内部元件坐标和元件参数，确保逻辑功能不变。</p>
     *
     * @param graph 原始逻辑图。
     * @param clickedFace 玩家点击到的旋转轴面。
     * @return 外部 pin 已同步旋转的新逻辑图。
     */
    private static LogicGraph rotateGraphExternalPins(LogicGraph graph, Direction clickedFace) {
        List<Wire> rotatedWires = new ArrayList<>(graph.wires().size());
        for (Wire wire : graph.wires()) {
            rotatedWires.add(new Wire(
                    wire.id(),
                    rotatePortRefExternalPin(wire.from(), clickedFace),
                    rotatePortRefExternalPin(wire.to(), clickedFace)
            ));
        }
        return new LogicGraph(graph.schemaVersion(), graph.elements(), rotatedWires);
    }

    /**
     * 旋转单个端口引用中的外部 pin 方向。
     *
     * <p>内部元件端口不带 pin: 前缀，必须原样保留；外部 pin 解析失败时也原样保留，
     * 让损坏数据继续交由图校验器报告，而不是在旋转阶段吞掉错误。</p>
     *
     * @param ref 原始端口引用。
     * @param clickedFace 玩家点击到的旋转轴面。
     * @return 旋转后的端口引用。
     */
    private static PortRef rotatePortRefExternalPin(PortRef ref, Direction clickedFace) {
        if (!ref.isExternalPin()) {
            return ref;
        }
        return PortRefs.externalPinDirection(ref.ownerId())
                .map(direction -> new PortRef(
                        PortRefs.externalPinOwner(FaceConfig.rotatedDirectionClockwiseAround(clickedFace, direction)),
                        ref.portId()
                ))
                .orElse(ref);
    }

    /**
     * 创建当前芯片的熔毁快照。
     *
     * @param reason 熔毁原因。
     * @return 状态为 BURNT 且只保留 metadata 的新快照。
     */
    public ChipSnapshot burnt(BurnReason reason) {
        requireTransition(ChipStatus.BURNT);
        return burntSnapshot(chipId, tier, lastSealedComplexity, reason);
    }

    /**
     * 复制芯片并生成随机新身份。
     *
     * @return UUID 和默认名称已更新、固化次数归零的新快照。
     */
    public ChipSnapshot duplicateWithNewIdentity() {
        return duplicateWithNewIdentity(UUID.randomUUID());
    }

    /**
     * 复制芯片并指定新身份。
     *
     * @param newChipId 新芯片 UUID。
     * @return 保留逻辑、等级、状态和玩家自定义名称，但固化次数归零的新快照。
     */
    public ChipSnapshot duplicateWithNewIdentity(UUID newChipId) {
        ensureNotBurnt();
        /*
         * 如果原名称只是默认名称，则随新 UUID 生成新的默认名；
         * 如果玩家手动改过名称，则保留玩家命名。
         */
        String duplicatedName = name.equals(defaultName(chipId)) ? defaultName(newChipId) : name;
        return new ChipSnapshot(
                CURRENT_SCHEMA_VERSION,
                newChipId,
                tier,
                status,
                duplicatedName,
                threshold,
                0,
                lastSealedComplexity,
                faceConfig,
                graph,
                Optional.empty()
        );
    }

    /**
     * 校验芯片可编辑配置。
     *
     * @return 包含阈值、六面配置和复杂度基础检查结果的校验对象。
     */
    public ChipValidationResult validateEditableConfiguration() {
        ensureNotBurnt();
        List<String> errors = new ArrayList<>();
        if (!isThresholdInRange(threshold)) {
            errors.add("阈值必须在 1-15 之间");
        }
        errors.addAll(faceConfig.validateForLogicChip());
        if (lastSealedComplexity > tier.complexityLimit()) {
            errors.add("复杂度不能超过芯片等级上限");
        }
        if (errors.isEmpty()) {
            return ChipValidationResult.ok();
        }
        return ChipValidationResult.failed(errors);
    }

    /**
     * 创建熔毁芯片快照。
     *
     * @param chipId 芯片 UUID。
     * @param tier 熔毁前芯片等级。
     * @param complexity 最后固化复杂度。
     * @param reason 熔毁原因。
     * @return 已清空逻辑数据、只保留 metadata 的 BURNT 快照。
     */
    public static ChipSnapshot burntSnapshot(UUID chipId, ChipTier tier, int complexity, BurnReason reason) {
        return new ChipSnapshot(
                CURRENT_SCHEMA_VERSION,
                chipId,
                tier,
                ChipStatus.BURNT,
                "",
                0,
                0,
                complexity,
                FaceConfig.allDisabled(),
                LogicGraph.empty(),
                Optional.of(new BurntChipMetadata(tier, complexity, reason))
        );
    }

    /**
     * 根据 UUID 生成默认芯片名称。
     *
     * @param chipId 芯片 UUID。
     * @return 形如“芯片-4c5ef7”的默认名称。
     */
    public static String defaultName(UUID chipId) {
        Objects.requireNonNull(chipId, "chipId");
        String compactId = chipId.toString().replace("-", "");
        return "芯片-" + compactId.substring(0, 6);
    }

    /**
     * 判断阈值是否位于红石合法范围。
     *
     * @param threshold 待检查阈值。
     * @return 阈值在 1-15 内时返回 true。
     */
    public static boolean isThresholdInRange(int threshold) {
        return threshold >= MIN_THRESHOLD && threshold <= MAX_THRESHOLD;
    }

    /**
     * 归一化芯片名称。
     *
     * @param chipId 芯片 UUID，用于生成默认名称。
     * @param name 玩家输入或 NBT 中读取到的名称。
     * @return 非空白名称；空白输入会转换为默认名称。
     */
    private static String normalizeName(UUID chipId, String name) {
        if (name == null || name.isBlank()) {
            return defaultName(chipId);
        }
        return name.trim();
    }

    /**
     * 强制要求阈值在合法范围内。
     *
     * @param threshold 待检查阈值。
     */
    private static void requireThresholdInRange(int threshold) {
        if (!isThresholdInRange(threshold)) {
            throw new IllegalArgumentException("threshold must be between 1 and 15");
        }
    }

    /**
     * 确认当前芯片不是熔毁状态。
     */
    private void ensureNotBurnt() {
        if (status == ChipStatus.BURNT) {
            throw new IllegalStateException("burnt chip cannot be modified or copied");
        }
    }

    /**
     * 校验状态转换是否合法。
     *
     * @param next 目标状态。
     */
    private void requireTransition(ChipStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException("illegal chip status transition: " + status + " -> " + next);
        }
    }
}
