package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片静态配置校验器测试。
 *
 * <p>这些测试覆盖保存草稿和固化共用的复杂度上限规则，确保图结构合法时，
 * 等级限制本身仍会独立决定配置是否允许保存或固化。</p>
 */
class ChipConfigurationValidatorTest {
    /**
     * 测试用六面配置，north 为输入、south 为输出。
     */
    private static final FaceConfig INPUT_NORTH_OUTPUT_SOUTH = FaceConfig.allDisabled()
            .withMode(Direction.NORTH, FaceMode.INPUT)
            .withMode(Direction.SOUTH, FaceMode.OUTPUT);

    /**
     * 初级芯片复杂度正好等于 20 时应通过校验。
     */
    @Test
    void basicChipAllowsComplexityEqualToLimit() {
        ChipConfigurationValidation validation = validate(ChipTier.BASIC, chainedMapGraph(4));

        assertTrue(validation.valid());
        assertEquals(ChipTier.BASIC.complexityLimit(), validation.complexity());
    }

    /**
     * 初级芯片复杂度超过 20 时应被拒绝，并返回可展示的中文错误。
     */
    @Test
    void basicChipRejectsComplexityAboveLimit() {
        ChipConfigurationValidation validation = validate(ChipTier.BASIC, chainedMapGraph(5));

        assertFalse(validation.valid());
        assertEquals(0, validation.complexity());
        assertTrue(validation.errors().stream().anyMatch(error -> error.contains("复杂度不能超过芯片等级上限")));
    }

    /**
     * 同一张 25 复杂度图在中级芯片 50 上限内应通过校验，证明规则按芯片等级生效。
     */
    @Test
    void advancedChipAllowsGraphRejectedByBasicTier() {
        ChipConfigurationValidation validation = validate(ChipTier.ADVANCED, chainedMapGraph(5));

        assertTrue(validation.valid());
        assertEquals(25, validation.complexity());
    }

    /**
     * 芯片配置阈值从 1 开始，避免阈值 0 让所有红石信号都被判定为真。
     */
    @Test
    void rejectsZeroThreshold() {
        ChipSnapshot current = ChipSnapshot.newDraft(ChipTier.BASIC);

        ChipConfigurationValidation validation = ChipConfigurationValidator.validate(
                current,
                "阈值测试芯片",
                0,
                INPUT_NORTH_OUTPUT_SOUTH,
                chainedMapGraph(1)
        );

        assertFalse(validation.valid());
        assertTrue(validation.errors().stream().anyMatch(error -> error.contains("阈值必须在 1-15 之间")));
    }

    /**
     * 执行指定等级和逻辑图的配置校验。
     *
     * @param tier 芯片等级。
     * @param graph 待校验逻辑图。
     * @return 配置校验结果。
     */
    private static ChipConfigurationValidation validate(ChipTier tier, LogicGraph graph) {
        ChipSnapshot current = ChipSnapshot.newDraft(tier);
        return ChipConfigurationValidator.validate(current, "复杂度测试芯片", 8, INPUT_NORTH_OUTPUT_SOUTH, graph);
    }

    /**
     * 创建由 MAP 元件串联组成的合法图。
     *
     * <p>每个 MAP 复杂度为 5，串联可以在只使用一个输入面和一个输出面的情况下构造任意 5 的倍数复杂度，
     * 同时所有强制输入端口都有驱动，避免测试误命中“悬空输入”校验。</p>
     *
     * @param elementCount MAP 元件数量。
     * @return north 输入、south 输出的串联 MAP 图。
     */
    private static LogicGraph chainedMapGraph(int elementCount) {
        List<LogicElement> elements = new ArrayList<>();
        List<Wire> wires = new ArrayList<>();
        for (int i = 0; i < elementCount; i++) {
            String elementId = "map" + i;
            elements.add(new LogicElement(
                    elementId,
                    ElementType.MAP,
                    i,
                    0,
                    Map.of("inputCount", "1", "outputCount", "1", "table", "1=15")
            ));

            PortRef input = i == 0 ? PortRefs.externalPin(Direction.NORTH) : port("map" + (i - 1), "out0");
            wires.add(wire("w_in_" + i, input, port(elementId, "in0")));
        }
        wires.add(wire("w_out", port("map" + (elementCount - 1), "out0"), PortRefs.externalPin(Direction.SOUTH)));
        return new LogicGraph(LogicGraph.CURRENT_SCHEMA_VERSION, elements, wires);
    }

    /**
     * 创建内部元件端口引用。
     *
     * @param ownerId 元件 ID。
     * @param portId 端口 ID。
     * @return 端口引用。
     */
    private static PortRef port(String ownerId, String portId) {
        return new PortRef(ownerId, portId);
    }

    /**
     * 创建连线。
     *
     * @param id 连线 ID。
     * @param from 起点端口。
     * @param to 终点端口。
     * @return 连线实例。
     */
    private static Wire wire(String id, PortRef from, PortRef to) {
        return new Wire(id, from, to);
    }
}
