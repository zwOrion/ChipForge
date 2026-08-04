package com.github.zworion.logic.element;

import com.github.zworion.logic.element.impl.MapElementDefinition;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.PortDirection;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 基础元件定义单元测试。
 *
 * <p>这些测试通过 ElementDefinition 公开接口验证每种元件的端口、复杂度、参数校验和单体计算规则。
 * 图级多元件组合输入输出会在 LogicGraphEngine.evaluate 实现后单独补充。</p>
 */
class ElementDefinitionTest {
    /**
     * 元件执行上下文，阈值为 8。
     */
    private static final ElementEvalContext THRESHOLD_8 = new ElementEvalContext(8);

    /**
     * AND 应只有两个输入都为真时输出 15。
     */
    @Test
    void andUsesThresholdTruthTable() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.AND);

        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 0), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 15, "in1", 0), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 15), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 8, "in1", 15), THRESHOLD_8));
    }

    /**
     * OR 应任一输入为真时输出 15。
     */
    @Test
    void orUsesThresholdTruthTable() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.OR);

        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 7), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 8, "in1", 0), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 0, "in1", 15), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 15, "in1", 15), THRESHOLD_8));
    }

    /**
     * NOT 应反转阈值判断后的真假。
     */
    @Test
    void notInvertsThresholdTruthValue() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.NOT);

        assertEquals(15, evaluateOut(definition, Map.of("in0", 0), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 7), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 8), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 15), THRESHOLD_8));
    }

    /**
     * NAND 应输出 AND 的反相。
     */
    @Test
    void nandInvertsAndResult() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.NAND);

        assertEquals(15, evaluateOut(definition, Map.of("in0", 0, "in1", 0), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 15, "in1", 0), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 0, "in1", 15), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 8, "in1", 15), THRESHOLD_8));
    }

    /**
     * NOR 应输出 OR 的反相。
     */
    @Test
    void norInvertsOrResult() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.NOR);

        assertEquals(15, evaluateOut(definition, Map.of("in0", 0, "in1", 7), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 8, "in1", 0), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 15), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 15, "in1", 15), THRESHOLD_8));
    }

    /**
     * XOR 应在两个输入真假不同时输出 15。
     */
    @Test
    void xorOutputsHighWhenTruthValuesDiffer() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.XOR);

        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 7), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 8, "in1", 0), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 0, "in1", 15), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 15, "in1", 15), THRESHOLD_8));
    }

    /**
     * ADD 应使用原始红石强度相加并截断到 15。
     */
    @Test
    void addUsesRawSignalAndClampsToFifteen() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.ADD);

        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 0), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 7, "in1", 8), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 15, "in1", 15), THRESHOLD_8));
    }

    /**
     * SUB 应使用原始红石强度相减并截断到 0。
     */
    @Test
    void subUsesRawSignalAndClampsToZero() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.SUB);

        assertEquals(10, evaluateOut(definition, Map.of("in0", 15, "in1", 5), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 5, "in1", 15), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 0, "in1", 0), THRESHOLD_8));
    }

    /**
     * CMP 应使用原始红石强度比较 in0 >= in1。
     */
    @Test
    void cmpUsesRawSignalComparison() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.CMP);

        assertEquals(15, evaluateOut(definition, Map.of("in0", 15, "in1", 5), THRESHOLD_8));
        assertEquals(15, evaluateOut(definition, Map.of("in0", 5, "in1", 5), THRESHOLD_8));
        assertEquals(0, evaluateOut(definition, Map.of("in0", 4, "in1", 5), THRESHOLD_8));
    }

    /**
     * MAP 应支持 1 输入 1 输出查表。
     */
    @Test
    void mapSupportsOneInputOneOutputTable() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.MAP);
        Map<String, String> params = Map.of(
                MapElementDefinition.INPUT_COUNT, "1",
                MapElementDefinition.OUTPUT_COUNT, "1",
                MapElementDefinition.TABLE, "0=3;1=12"
        );

        assertEquals(3, definition.evaluate(Map.of("in0", 0), params, THRESHOLD_8).get("out0"));
        assertEquals(12, definition.evaluate(Map.of("in0", 8), params, THRESHOLD_8).get("out0"));
    }

    /**
     * MAP 应支持 2 输入 2 输出查表。
     */
    @Test
    void mapSupportsTwoInputsTwoOutputsTable() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.MAP);
        Map<String, String> params = Map.of(
                MapElementDefinition.INPUT_COUNT, "2",
                MapElementDefinition.OUTPUT_COUNT, "2",
                MapElementDefinition.TABLE, "00=0,1;10=5,6;11=14,15"
        );

        assertEquals(Map.of("out0", 0, "out1", 1), definition.evaluate(Map.of("in0", 0, "in1", 0), params, THRESHOLD_8));
        assertEquals(Map.of("out0", 5, "out1", 6), definition.evaluate(Map.of("in0", 8, "in1", 0), params, THRESHOLD_8));
        assertEquals(Map.of("out0", 14, "out1", 15), definition.evaluate(Map.of("in0", 15, "in1", 15), params, THRESHOLD_8));
    }

    /**
     * MAP 查不到表项时应默认输出全 0。
     */
    @Test
    void mapMissingTableEntryOutputsZero() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.MAP);
        Map<String, String> params = Map.of(
                MapElementDefinition.INPUT_COUNT, "3",
                MapElementDefinition.OUTPUT_COUNT, "1",
                MapElementDefinition.TABLE, "111=15"
        );

        assertEquals(Map.of("out0", 0), definition.evaluate(Map.of("in0", 15, "in1", 0, "in2", 15), params, THRESHOLD_8));
    }

    /**
     * 逻辑门应遵守阈值边界：阈值为 0 时任意合法信号都为真，阈值为 15 时只有 15 为真。
     */
    @Test
    void booleanGatesRespectThresholdBoundaries() {
        ElementDefinition and = ElementDefinitions.get(ElementType.AND);
        ElementDefinition or = ElementDefinitions.get(ElementType.OR);
        ElementDefinition not = ElementDefinitions.get(ElementType.NOT);

        assertEquals(15, evaluateOut(and, Map.of("in0", 0, "in1", 0), new ElementEvalContext(0)));
        assertEquals(0, evaluateOut(and, Map.of("in0", 14, "in1", 15), new ElementEvalContext(15)));
        assertEquals(15, evaluateOut(and, Map.of("in0", 15, "in1", 15), new ElementEvalContext(15)));
        assertEquals(0, evaluateOut(or, Map.of("in0", 0, "in1", 0), new ElementEvalContext(1)));
        assertEquals(15, evaluateOut(or, Map.of("in0", 1, "in1", 0), new ElementEvalContext(1)));
        assertEquals(15, evaluateOut(not, Map.of("in0", 0), new ElementEvalContext(1)));
        assertEquals(0, evaluateOut(not, Map.of("in0", 1), new ElementEvalContext(1)));
    }

    /**
     * 元件执行上下文应拒绝非法阈值，避免后续计算接受超出 0-15 的配置。
     */
    @Test
    void contextRejectsInvalidThresholds() {
        assertThrows(IllegalArgumentException.class, () -> new ElementEvalContext(-1));
        assertThrows(IllegalArgumentException.class, () -> new ElementEvalContext(16));
    }

    /**
     * 元件缺少输入时应按 0 处理，保证草稿预览和不完整连线不会导致计算异常。
     */
    @Test
    void missingInputsDefaultToZero() {
        ElementDefinition and = ElementDefinitions.get(ElementType.AND);
        ElementDefinition add = ElementDefinitions.get(ElementType.ADD);

        assertEquals(0, evaluateOut(and, Map.of("in0", 15), THRESHOLD_8));
        assertEquals(5, evaluateOut(add, Map.of("in0", 5), THRESHOLD_8));
    }

    /**
     * MAP 应校验端口数量和映射表格式。
     */
    @Test
    void mapValidatesCountsAndTableFormat() {
        ElementDefinition definition = ElementDefinitions.get(ElementType.MAP);

        List<String> errors = definition.validateParams(Map.of(
                MapElementDefinition.INPUT_COUNT, "9",
                MapElementDefinition.OUTPUT_COUNT, "x",
                MapElementDefinition.TABLE, "10=15"
        ));

        assertTrue(contains(errors, "inputCount 必须在 1-8 之间"));
        assertTrue(contains(errors, "outputCount 必须是整数"));
    }

    /**
     * 所有固定端口元件应暴露标准 inN/out 端口。
     */
    @Test
    void fixedPortDefinitionsExposeStandardPorts() {
        ElementDefinition and = ElementDefinitions.get(ElementType.AND);
        ElementDefinition not = ElementDefinitions.get(ElementType.NOT);

        assertEquals(List.of(
                new PortSpec("in0", PortDirection.INPUT, true),
                new PortSpec("in1", PortDirection.INPUT, true)
        ), and.inputPorts(Map.of()));
        assertEquals(List.of(new PortSpec("out", PortDirection.OUTPUT, false)), and.outputPorts(Map.of()));
        assertEquals(List.of(new PortSpec("in0", PortDirection.INPUT, true)), not.inputPorts(Map.of()));
        assertEquals(List.of(new PortSpec("out", PortDirection.OUTPUT, false)), not.outputPorts(Map.of()));
    }

    /**
     * 所有元件复杂度应等于需求中定义的权重。
     */
    @Test
    void definitionsExposeExpectedComplexityWeights() {
        assertEquals(1, ElementDefinitions.get(ElementType.AND).complexity(Map.of()));
        assertEquals(1, ElementDefinitions.get(ElementType.OR).complexity(Map.of()));
        assertEquals(1, ElementDefinitions.get(ElementType.NOT).complexity(Map.of()));
        assertEquals(1, ElementDefinitions.get(ElementType.NAND).complexity(Map.of()));
        assertEquals(1, ElementDefinitions.get(ElementType.NOR).complexity(Map.of()));
        assertEquals(2, ElementDefinitions.get(ElementType.XOR).complexity(Map.of()));
        assertEquals(3, ElementDefinitions.get(ElementType.ADD).complexity(Map.of()));
        assertEquals(3, ElementDefinitions.get(ElementType.SUB).complexity(Map.of()));
        assertEquals(3, ElementDefinitions.get(ElementType.CMP).complexity(Map.of()));
        assertEquals(5, ElementDefinitions.get(ElementType.MAP).complexity(Map.of()));
    }

    /**
     * 执行元件并读取固定 out 端口。
     *
     * @param definition 元件定义。
     * @param inputs 输入信号。
     * @param context 执行上下文。
     * @return out 端口输出值。
     */
    private static int evaluateOut(ElementDefinition definition, Map<String, Integer> inputs, ElementEvalContext context) {
        return definition.evaluate(inputs, Map.of(), context).get("out");
    }

    /**
     * 判断错误列表是否包含指定片段。
     *
     * @param errors 错误列表。
     * @param fragment 错误片段。
     * @return 包含时返回 true。
     */
    private static boolean contains(List<String> errors, String fragment) {
        return errors.stream().anyMatch(error -> error.contains(fragment));
    }
}
