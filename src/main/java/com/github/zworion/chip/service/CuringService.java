package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.model.LogicGraph;

/**
 * 芯片草稿保存、固化和调整的业务服务接口。
 *
 * <p>该接口负责封装状态转换和材料消耗前的业务判定。具体扣除玩家库存应由 NeoForge 适配层在服务端二次校验后完成。</p>
 */
public interface CuringService {
    /**
     * 预览固化成本和复杂度约束。
     *
     * @param chip 待固化芯片快照。
     * @return 固化预览结果，用于 GUI 按钮状态和材料提示。
     */
    CurePreview previewCost(ChipSnapshot chip);

    /**
     * 固化草稿芯片。
     *
     * @param chip 待固化芯片快照。
     * @return 固化结果，成功时返回 SEALED 状态的新快照。
     */
    CureResult seal(ChipSnapshot chip);

    /**
     * 将已固化芯片调整回草稿状态。
     *
     * @param chip 已固化芯片快照。
     * @return 调整结果，返回保留内部逻辑图的草稿快照。
     */
    AdjustResult adjust(ChipSnapshot chip);

    /**
     * 保存草稿编辑内容。
     *
     * @param chip 当前芯片快照。
     * @param graph 编辑器提交的逻辑图。
     * @param faces 编辑器提交的六面配置。
     * @return 草稿保存结果，失败时包含服务端校验错误。
     */
    SaveDraftResult saveDraft(ChipSnapshot chip, LogicGraph graph, FaceConfig faces);
}
