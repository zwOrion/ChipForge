package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipValidationResult;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.validation.ValidationResult;

import java.util.List;

/**
 * 芯片草稿保存和固化前的静态配置校验器。
 *
 * <p>该校验器只处理不依赖 Minecraft 世界的纯数据规则：阈值范围、六面输入输出配置、
 * 逻辑图结构和芯片等级复杂度上限。玩家距离、库存材料、方块状态和粒子效果仍由 NeoForge 适配层处理。</p>
 */
public final class ChipConfigurationValidator {
    /**
     * 逻辑图校验和复杂度计算服务。
     *
     * <p>该服务无世界副作用，可以在保存草稿、固化和单元测试之间复用。</p>
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 工具类不允许实例化。
     */
    private ChipConfigurationValidator() {
    }

    /**
     * 校验玩家提交的芯片静态配置。
     *
     * <p>调用方传入当前芯片快照以及待保存/固化的数据。本方法会先构造新的草稿快照，
     * 再按领域模型、逻辑图校验器和等级复杂度上限依次校验，返回第一阶段发现的错误列表。</p>
     *
     * @param current 服务端当前芯片快照。
     * @param name 玩家提交的芯片名称。
     * @param threshold 玩家提交的全局阈值，必须为 1-15。
     * @param faceConfig 玩家提交的六面配置。
     * @param graph 待保存或固化的逻辑图。
     * @return 包含草稿快照、复杂度和错误信息的校验结果。
     */
    public static ChipConfigurationValidation validate(ChipSnapshot current, String name, int threshold, FaceConfig faceConfig, LogicGraph graph) {
        if (!ChipSnapshot.isThresholdInRange(threshold)) {
            return ChipConfigurationValidation.failed(current, "阈值必须在 1-15 之间");
        }

        ChipSnapshot draft = current.withDraftData(name, threshold, faceConfig, graph);
        ChipValidationResult chipValidation = draft.validateEditableConfiguration();
        if (!chipValidation.valid()) {
            return ChipConfigurationValidation.failed(draft, chipValidation.errors());
        }

        ValidationResult graphValidation = LOGIC_ENGINE.validate(graph, faceConfig);
        if (!graphValidation.valid()) {
            return ChipConfigurationValidation.failed(draft, graphValidation.errors());
        }

        int complexity = LOGIC_ENGINE.complexityOf(graph);
        if (complexity > draft.tier().complexityLimit()) {
            return ChipConfigurationValidation.failed(draft, List.of("复杂度不能超过芯片等级上限"));
        }
        return new ChipConfigurationValidation(draft, complexity, List.of());
    }
}
