package com.github.zworion.testchip.service;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.runtime.signal.SignalVector;
import com.github.zworion.testchip.model.TestChipDefinition;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 测试芯片预设目录单元测试。
 *
 * <p>测试芯片箱依赖该目录生成固定 NBT 的预置芯片，因此这里覆盖预设数量、ID 唯一性、
 * 固化状态、固化次数和逻辑图可编译性，避免后续新增预设时破坏基础发放前提。</p>
 */
final class TestChipCatalogTest {
    /**
     * 芯片编辑器初始画布可见格子数。
     *
     * <p>测试芯片预设必须落在该范围内，避免玩家点击“调整”进入编辑器时，元件存在但由于坐标过大而显示在视口外。</p>
     */
    private static final int INITIAL_CANVAS_GRID_SIZE = 8;

    /**
     * 逻辑图引擎，用于验证每个预设芯片的图结构可编译。
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 校验 v0.1.0 初始预设集合完整且 ID 唯一。
     */
    @Test
    void containsInitialPresetDefinitionsWithUniqueIds() {
        List<TestChipDefinition> definitions = TestChipCatalog.all();
        Set<String> ids = new HashSet<>();
        for (TestChipDefinition definition : definitions) {
            assertTrue(ids.add(definition.id()), "测试芯片预设 ID 必须唯一: " + definition.id());
        }
        assertEquals(21, definitions.size());
        assertTrue(TestChipCatalog.find("copper_and_gate").isPresent());
        assertTrue(TestChipCatalog.find("iron_half_adder").isPresent());
        assertTrue(TestChipCatalog.find("gold_burn_test").isPresent());
    }

    /**
     * 校验所有预设芯片都是固化状态且固化次数为 0。
     */
    @Test
    void presetsAreSealedNormalChipsWithZeroCureCount() {
        for (TestChipDefinition definition : TestChipCatalog.all()) {
            ChipSnapshot snapshot = definition.snapshot();
            assertEquals(ChipStatus.SEALED, snapshot.status(), definition.id());
            assertEquals(0, snapshot.cureCount(), definition.id());
            assertTrue(snapshot.burntMetadata().isEmpty(), definition.id());
            assertEquals(snapshot.lastSealedComplexity(), LOGIC_ENGINE.complexityOf(snapshot.graph()), definition.id());
        }
    }

    /**
     * 校验所有预设逻辑图都能按自己的面配置通过编译。
     */
    @Test
    void presetGraphsCompileWithTheirFaceConfig() {
        for (TestChipDefinition definition : TestChipCatalog.all()) {
            ChipSnapshot snapshot = definition.snapshot();
            LOGIC_ENGINE.compile(snapshot.graph(), snapshot.faceConfig());
        }
    }

    /**
     * 校验所有预设元件默认落在编辑器初始可视画布内。
     */
    @Test
    void presetElementsAreVisibleInInitialEditorViewport() {
        for (TestChipDefinition definition : TestChipCatalog.all()) {
            for (LogicElement element : definition.snapshot().graph().elements()) {
                assertTrue(element.x() >= 0 && element.x() < INITIAL_CANVAS_GRID_SIZE, definition.id() + " x=" + element.x());
                assertTrue(element.y() >= 0 && element.y() < INITIAL_CANVAS_GRID_SIZE, definition.id() + " y=" + element.y());
            }
        }
    }

    /**
     * 校验测试箱里最基础的非门预设能按西入东出求值。
     */
    @Test
    void notPresetEvaluatesFromInputFaceToOutputFace() {
        TestChipDefinition definition = TestChipCatalog.find("copper_not_gate").orElseThrow();
        ChipSnapshot snapshot = definition.snapshot();
        CompiledGraph compiled = LOGIC_ENGINE.compile(snapshot.graph(), snapshot.faceConfig());

        assertEquals(15, LOGIC_ENGINE.evaluate(compiled, signals(Map.of(Direction.WEST, 0)), snapshot.threshold()).outputs().get(Direction.EAST));
        assertEquals(0, LOGIC_ENGINE.evaluate(compiled, signals(Map.of(Direction.WEST, 15)), snapshot.threshold()).outputs().get(Direction.EAST));
    }

    /**
     * 校验测试箱里的与门预设需要两个输入面同时为真才输出。
     */
    @Test
    void andPresetEvaluatesFromBothInputFacesToOutputFace() {
        TestChipDefinition definition = TestChipCatalog.find("copper_and_gate").orElseThrow();
        ChipSnapshot snapshot = definition.snapshot();
        CompiledGraph compiled = LOGIC_ENGINE.compile(snapshot.graph(), snapshot.faceConfig());

        assertEquals(15, LOGIC_ENGINE.evaluate(compiled, signals(Map.of(Direction.WEST, 15, Direction.NORTH, 15)), snapshot.threshold()).outputs().get(Direction.EAST));
        assertEquals(0, LOGIC_ENGINE.evaluate(compiled, signals(Map.of(Direction.WEST, 15, Direction.NORTH, 0)), snapshot.threshold()).outputs().get(Direction.EAST));
        assertEquals(0, LOGIC_ENGINE.evaluate(compiled, signals(Map.of(Direction.WEST, 0, Direction.NORTH, 15)), snapshot.threshold()).outputs().get(Direction.EAST));
    }

    /**
     * 创建测试用六面信号快照。
     *
     * @param values 需要设置的方向信号。
     * @return 未指定方向自动补 0 的信号快照。
     */
    private static SignalVector signals(Map<Direction, Integer> values) {
        EnumMap<Direction, Integer> normalized = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            normalized.put(direction, values.getOrDefault(direction, 0));
        }
        return new SignalVector(normalized);
    }
}
