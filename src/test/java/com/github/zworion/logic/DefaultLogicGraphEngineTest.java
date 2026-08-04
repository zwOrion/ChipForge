package com.github.zworion.logic;

import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import com.github.zworion.logic.validation.ValidationResult;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DefaultLogicGraphEngine 的图算法单元测试。
 *
 * <p>这些测试通过 LogicGraphEngine 公开接口验证复杂度、拓扑排序、环路检测和端口连线校验，
 * 避免绑定具体私有实现细节。</p>
 */
class DefaultLogicGraphEngineTest {
    /**
     * 待测逻辑图引擎。
     */
    private final LogicGraphEngine engine = new DefaultLogicGraphEngine();

    /**
     * 空图应该通过校验，并编译为空执行顺序。
     */
    @Test
    void emptyGraphCompilesToEmptyOrder() {
        LogicGraph graph = LogicGraph.empty();

        ValidationResult validation = engine.validate(graph, FaceConfig.allDisabled());
        CompiledGraph compiled = engine.compile(graph, FaceConfig.allDisabled());

        assertTrue(validation.valid());
        assertEquals(0, engine.complexityOf(graph));
        assertTrue(compiled.evaluationOrder().isEmpty());
    }

    /**
     * 单个 AND 元件应按输入引脚到元件再到输出引脚的结构通过校验。
     */
    @Test
    void singleElementGraphCompilesToSingleElementOrder() {
        LogicElement and = element("and1", ElementType.AND);
        LogicGraph graph = graph(
                List.of(and),
                List.of(
                        wire("w1", PortRefs.externalPin(Direction.NORTH), port("and1", "in0")),
                        wire("w2", PortRefs.externalPin(Direction.EAST), port("and1", "in1")),
                        wire("w3", port("and1", "out"), PortRefs.externalPin(Direction.SOUTH))
                )
        );

        ValidationResult validation = engine.validate(graph, inputNorthEastOutputSouth());
        CompiledGraph compiled = engine.compile(graph, inputNorthEastOutputSouth());

        assertTrue(validation.valid());
        assertIterableEquals(List.of("and1"), compiled.evaluationOrder());
        assertEquals(1, engine.complexityOf(graph));
    }

    /**
     * 一个输出端可以扇出到多个输入端，拓扑顺序必须保证源元件先于两个下游元件。
     */
    @Test
    void fanOutGraphAllowsOneOutputDrivingMultipleInputs() {
        LogicElement first = element("first", ElementType.AND);
        LogicElement left = element("left", ElementType.NOT);
        LogicElement right = element("right", ElementType.NOT);
        LogicGraph graph = graph(
                List.of(first, left, right),
                List.of(
                        wire("w1", PortRefs.externalPin(Direction.NORTH), port("first", "in0")),
                        wire("w2", PortRefs.externalPin(Direction.EAST), port("first", "in1")),
                        wire("w3", port("first", "out"), port("left", "in0")),
                        wire("w4", port("first", "out"), port("right", "in0")),
                        wire("w5", port("left", "out"), PortRefs.externalPin(Direction.SOUTH)),
                        wire("w6", port("right", "out"), PortRefs.externalPin(Direction.WEST))
                )
        );

        ValidationResult validation = engine.validate(graph, fanOutFaces());
        CompiledGraph compiled = engine.compile(graph, fanOutFaces());

        assertTrue(validation.valid());
        assertEquals("first", compiled.evaluationOrder().getFirst());
        assertTrue(compiled.evaluationOrder().containsAll(List.of("left", "right")));
        assertEquals(3, engine.complexityOf(graph));
    }

    /**
     * 引用不存在的端口时，校验结果应失败并给出可定位错误。
     */
    @Test
    void invalidPortReferenceFailsValidation() {
        LogicElement not = element("not1", ElementType.NOT);
        LogicGraph graph = graph(
                List.of(not),
                List.of(wire("w1", PortRefs.externalPin(Direction.NORTH), port("not1", "missing")))
        );

        ValidationResult validation = engine.validate(graph, inputNorthOutputSouth());

        assertFalse(validation.valid());
        assertTrue(containsError(validation, "不存在的端口"));
        assertThrows(IllegalArgumentException.class, () -> engine.compile(graph, inputNorthOutputSouth()));
    }

    /**
     * 两个元件互相依赖时应被识别为组合逻辑环路。
     */
    @Test
    void cyclicGraphFailsValidationAndCompile() {
        LogicElement first = element("first", ElementType.NOT);
        LogicElement second = element("second", ElementType.NOT);
        LogicGraph graph = graph(
                List.of(first, second),
                List.of(
                        wire("w1", port("first", "out"), port("second", "in0")),
                        wire("w2", port("second", "out"), port("first", "in0"))
                )
        );

        ValidationResult validation = engine.validate(graph, FaceConfig.allDisabled());

        assertFalse(validation.valid());
        assertTrue(containsError(validation, "组合逻辑环路"));
        assertThrows(IllegalArgumentException.class, () -> engine.compile(graph, FaceConfig.allDisabled()));
    }

    /**
     * 复杂度应来自元件定义注册表，而不是硬编码在图算法测试里。
     */
    @Test
    void complexitySumsDefinitionWeights() {
        LogicGraph graph = graph(
                List.of(
                        element("and1", ElementType.AND),
                        element("xor1", ElementType.XOR),
                        element("add1", ElementType.ADD),
                        element("map1", ElementType.MAP, Map.of("inputCount", "2", "outputCount", "2"))
                ),
                List.of()
        );

        assertEquals(11, engine.complexityOf(graph));
    }

    /**
     * 创建指定类型且无参数的元件。
     *
     * @param id 元件 ID。
     * @param type 元件类型。
     * @return 逻辑元件实例。
     */
    private static LogicElement element(String id, ElementType type) {
        return element(id, type, Map.of());
    }

    /**
     * 创建指定类型和参数的元件。
     *
     * @param id 元件 ID。
     * @param type 元件类型。
     * @param params 元件参数。
     * @return 逻辑元件实例。
     */
    private static LogicElement element(String id, ElementType type, Map<String, String> params) {
        return new LogicElement(id, type, 0, 0, params);
    }

    /**
     * 创建逻辑图。
     *
     * @param elements 元件列表。
     * @param wires 连线列表。
     * @return 当前 schema 的逻辑图。
     */
    private static LogicGraph graph(List<LogicElement> elements, List<Wire> wires) {
        return new LogicGraph(LogicGraph.CURRENT_SCHEMA_VERSION, elements, wires);
    }

    /**
     * 创建端口引用。
     *
     * @param ownerId 端口所属对象 ID。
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

    /**
     * 判断校验结果是否包含指定错误片段。
     *
     * @param validation 校验结果。
     * @param fragment 错误片段。
     * @return 任一错误包含该片段时返回 true。
     */
    private static boolean containsError(ValidationResult validation, String fragment) {
        return validation.errors().stream().anyMatch(error -> error.contains(fragment));
    }

    /**
     * 创建 north/east 输入、south 输出的面配置。
     *
     * @return 测试用面配置。
     */
    private static FaceConfig inputNorthEastOutputSouth() {
        return FaceConfig.allDisabled()
                .withMode(Direction.NORTH, FaceMode.INPUT)
                .withMode(Direction.EAST, FaceMode.INPUT)
                .withMode(Direction.SOUTH, FaceMode.OUTPUT);
    }

    /**
     * 创建 north 输入、south 输出的面配置。
     *
     * @return 测试用面配置。
     */
    private static FaceConfig inputNorthOutputSouth() {
        return FaceConfig.allDisabled()
                .withMode(Direction.NORTH, FaceMode.INPUT)
                .withMode(Direction.SOUTH, FaceMode.OUTPUT);
    }

    /**
     * 创建扇出图需要的面配置。
     *
     * @return north/east 输入、south/west 输出的面配置。
     */
    private static FaceConfig fanOutFaces() {
        return FaceConfig.allDisabled()
                .withMode(Direction.NORTH, FaceMode.INPUT)
                .withMode(Direction.EAST, FaceMode.INPUT)
                .withMode(Direction.SOUTH, FaceMode.OUTPUT)
                .withMode(Direction.WEST, FaceMode.OUTPUT);
    }
}
