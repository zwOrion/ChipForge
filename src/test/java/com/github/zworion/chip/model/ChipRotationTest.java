package com.github.zworion.chip.model;

import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片旋转规则测试。
 *
 * <p>旋转工具本身是物品交互入口，核心规则都沉淀在 FaceConfig 和 ChipSnapshot 里，因此这里直接测试领域模型。
 * 这样可以把“点击某面后六面如何轮转”这条规则固定下来，不受 GUI 或方块交互实现细节影响。</p>
 */
class ChipRotationTest {
    /**
     * 验证围绕北面顺时针旋转时，东/西配置会被转到上/下。
     *
     * <p>这是用户反馈的场景：玩家站在北侧朝南点击正对面时，屏幕左侧的东面应顺时针转到上方，
     * 屏幕右侧的西面应顺时针转到下方。</p>
     */
    @Test
    void rotateAroundNorthFaceMovesEastWestToUpDown() {
        FaceConfig original = FaceConfig.allDisabled()
                .withMode(Direction.EAST, FaceMode.INPUT)
                .withMode(Direction.WEST, FaceMode.OUTPUT);

        FaceConfig rotated = original.rotatedClockwiseAround(Direction.NORTH);

        assertEquals(FaceMode.INPUT, rotated.mode(Direction.UP));
        assertEquals(FaceMode.OUTPUT, rotated.mode(Direction.DOWN));
        assertEquals(FaceMode.DISABLED, rotated.mode(Direction.EAST));
        assertEquals(FaceMode.DISABLED, rotated.mode(Direction.WEST));
        assertEquals(FaceMode.DISABLED, rotated.mode(Direction.NORTH));
        assertEquals(FaceMode.DISABLED, rotated.mode(Direction.SOUTH));
    }

    /**
     * 验证六个点击面都符合“从被点击面的外侧看进去，顺时针旋转 90 度”的方向映射。
     */
    @Test
    void rotateAroundEachFaceUsesOutsideClockwiseView() {
        assertRotation(Direction.UP, Direction.NORTH, Direction.EAST);
        assertRotation(Direction.DOWN, Direction.NORTH, Direction.WEST);
        assertRotation(Direction.NORTH, Direction.EAST, Direction.UP);
        assertRotation(Direction.SOUTH, Direction.WEST, Direction.UP);
        assertRotation(Direction.EAST, Direction.SOUTH, Direction.UP);
        assertRotation(Direction.WEST, Direction.NORTH, Direction.UP);
    }

    /**
     * 验证芯片快照旋转时同步改变六面配置和外部 pin 引用，不改变其它静态字段。
     */
    @Test
    void snapshotRotationKeepsOtherFieldsAndRotatesExternalPins() {
        FaceConfig originalFaces = FaceConfig.allDisabled()
                .withMode(Direction.EAST, FaceMode.INPUT)
                .withMode(Direction.WEST, FaceMode.OUTPUT);
        LogicGraph originalGraph = new LogicGraph(
                LogicGraph.CURRENT_SCHEMA_VERSION,
                List.of(),
                List.of(new Wire(
                        "w1",
                        PortRefs.externalPin(Direction.EAST),
                        PortRefs.externalPin(Direction.WEST)
                ))
        );
        ChipSnapshot sealed = ChipSnapshot.newDraft(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"), ChipTier.IRON)
                .withDraftData("旋转测试", 3, originalFaces, originalGraph)
                .sealed(7);

        ChipSnapshot rotated = sealed.rotatedFaces(Direction.NORTH);

        assertEquals(sealed.schemaVersion(), rotated.schemaVersion());
        assertEquals(sealed.chipId(), rotated.chipId());
        assertEquals(sealed.tier(), rotated.tier());
        assertEquals(sealed.status(), rotated.status());
        assertEquals(sealed.name(), rotated.name());
        assertEquals(sealed.threshold(), rotated.threshold());
        assertEquals(sealed.cureCount(), rotated.cureCount());
        assertEquals(sealed.lastSealedComplexity(), rotated.lastSealedComplexity());
        assertEquals(originalFaces.rotatedClockwiseAround(Direction.NORTH), rotated.faceConfig());
        assertEquals(new PortRef("pin:up", "signal"), rotated.graph().wires().getFirst().from());
        assertEquals(new PortRef("pin:down", "signal"), rotated.graph().wires().getFirst().to());
        assertTrue(rotated.burntMetadata().isEmpty());
    }

    /**
     * 校验单个输入面旋转后的新方向。
     *
     * @param clickedFace 玩家点击的旋转轴面。
     * @param originalInput 原始输入所在方向。
     * @param expectedInput 顺时针旋转后输入应落到的方向。
     */
    private static void assertRotation(Direction clickedFace, Direction originalInput, Direction expectedInput) {
        FaceConfig original = FaceConfig.allDisabled().withMode(originalInput, FaceMode.INPUT);

        FaceConfig rotated = original.rotatedClockwiseAround(clickedFace);

        assertEquals(FaceMode.INPUT, rotated.mode(expectedInput));
        assertEquals(FaceMode.DISABLED, rotated.mode(originalInput));
    }
}
