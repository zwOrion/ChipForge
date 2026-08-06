package com.github.zworion.chip.model;

import com.github.zworion.logic.model.LogicGraph;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片快照生命周期测试。
 *
 * <p>这些测试覆盖固化、调整和寿命熔毁在领域模型层的关键数据约束，
 * 确保服务端 payload 只是在这些不可变快照之间编排状态转换。</p>
 */
class ChipSnapshotLifecycleTest {
    /**
     * 固化应增加固化次数并记录最后固化复杂度。
     */
    @Test
    void sealedSnapshotIncrementsCureCountAndRecordsComplexity() {
        ChipSnapshot draft = draftWithEditableData();

        ChipSnapshot sealed = draft.sealed(7);

        assertEquals(ChipStatus.SEALED, sealed.status());
        assertEquals(1, sealed.cureCount());
        assertEquals(7, sealed.lastSealedComplexity());
    }

    /**
     * 调整应只把已固化芯片切回草稿，不消耗次数，也不清空玩家配置。
     */
    @Test
    void adjustedSnapshotKeepsEditableDataAndCureCount() {
        ChipSnapshot sealed = draftWithEditableData().sealed(7);

        ChipSnapshot adjusted = sealed.adjusted();

        assertEquals(ChipStatus.DRAFT, adjusted.status());
        assertEquals(sealed.cureCount(), adjusted.cureCount());
        assertEquals(sealed.lastSealedComplexity(), adjusted.lastSealedComplexity());
        assertEquals(sealed.name(), adjusted.name());
        assertEquals(sealed.threshold(), adjusted.threshold());
        assertEquals(sealed.faceConfig(), adjusted.faceConfig());
        assertEquals(sealed.graph(), adjusted.graph());
    }

    /**
     * 寿命熔毁应清空可恢复逻辑数据，只保留回收站需要的 metadata。
     */
    @Test
    void lifetimeBurnKeepsOnlyBurnMetadata() {
        ChipSnapshot sealed = draftWithEditableData().sealed(7);

        ChipSnapshot burnt = sealed.burnt(BurnReason.LIFETIME);

        assertEquals(ChipStatus.BURNT, burnt.status());
        assertEquals(ChipTier.COPPER, burnt.tier());
        assertEquals(7, burnt.lastSealedComplexity());
        assertEquals("", burnt.name());
        assertEquals(0, burnt.threshold());
        assertEquals(0, burnt.cureCount());
        assertTrue(burnt.faceConfig().isAllDisabled());
        assertEquals(LogicGraph.empty(), burnt.graph());
        assertTrue(burnt.burntMetadata().isPresent());
        assertEquals(BurnReason.LIFETIME, burnt.burntMetadata().get().burnReason());
        assertFalse(burnt.burntMetadata().get().burnReason() == BurnReason.OVERCLOCK);
    }

    /**
     * 新建后未被玩家修改过的草稿应被视为原厂默认草稿。
     */
    @Test
    void pristineDraftIsRecognized() {
        ChipSnapshot draft = ChipSnapshot.newDraft(ChipTier.IRON);

        assertTrue(draft.isPristineDraft());
    }

    /**
     * 只要玩家编辑过名称、阈值或面配置，草稿就不再是原厂默认草稿。
     */
    @Test
    void editedDraftIsNotRecognizedAsPristine() {
        ChipSnapshot draft = ChipSnapshot.newDraft(ChipTier.IRON)
                .withDraftData("已编辑芯片", 2, FaceConfig.allDisabled().withMode(Direction.NORTH, FaceMode.INPUT), LogicGraph.empty());

        assertFalse(draft.isPristineDraft());
    }

    /**
     * 创建带名称、阈值和有效六面配置的测试草稿。
     *
     * @return 可固化的基础芯片草稿。
     */
    private static ChipSnapshot draftWithEditableData() {
        FaceConfig faceConfig = FaceConfig.allDisabled()
                .withMode(Direction.NORTH, FaceMode.INPUT)
                .withMode(Direction.SOUTH, FaceMode.OUTPUT);
        return ChipSnapshot.newDraft(ChipTier.COPPER)
                .withDraftData("测试芯片", 8, faceConfig, LogicGraph.empty());
    }
}
