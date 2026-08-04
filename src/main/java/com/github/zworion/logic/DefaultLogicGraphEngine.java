package com.github.zworion.logic;

import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.compile.LogicGraphAlgorithms;
import com.github.zworion.logic.compile.TopologicalSortResult;
import com.github.zworion.logic.element.ElementDefinition;
import com.github.zworion.logic.element.ElementDefinitions;
import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import com.github.zworion.logic.validation.LogicGraphValidator;
import com.github.zworion.logic.validation.ValidationResult;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 逻辑图引擎默认实现。
 *
 * <p>该实现只处理纯逻辑图校验、编译和执行，不直接访问 NeoForge 世界对象。
 * 红石读取、邻居更新、方块状态写回由上层 runtime/block entity 负责。</p>
 */
public final class DefaultLogicGraphEngine implements LogicGraphEngine {
    /**
     * 校验逻辑图结构、端口连线和组合环路。
     *
     * @param graph 待校验逻辑图。
     * @param faces 芯片六面配置，用于确认外部引脚是否合法。
     * @return 完整校验结果。
     */
    @Override
    public ValidationResult validate(LogicGraph graph, FaceConfig faces) {
        List<String> errors = new ArrayList<>();
        ValidationResult portValidation = LogicGraphValidator.validatePortsAndWires(graph, faces);
        errors.addAll(portValidation.errors());
        ValidationResult cycleValidation = LogicGraphAlgorithms.validateAcyclic(graph);
        errors.addAll(cycleValidation.errors());
        if (errors.isEmpty()) {
            return ValidationResult.ok();
        }
        return ValidationResult.failed(errors);
    }

    /**
     * 编译逻辑图为拓扑执行顺序。
     *
     * @param graph 已通过校验的逻辑图。
     * @param faces 芯片六面配置。
     * @return 包含拓扑顺序的编译结果。
     */
    @Override
    public CompiledGraph compile(LogicGraph graph, FaceConfig faces) {
        ValidationResult validation = validate(graph, faces);
        if (!validation.valid()) {
            throw new IllegalArgumentException("逻辑图校验失败，无法编译: " + String.join("; ", validation.errors()));
        }
        TopologicalSortResult sortResult = LogicGraphAlgorithms.topologicalSort(graph);
        if (!sortResult.successful()) {
            throw new IllegalArgumentException("逻辑图拓扑排序失败，无法编译: " + String.join("; ", sortResult.errors()));
        }
        return new CompiledGraph(graph, sortResult.evaluationOrder());
    }

    /**
     * 执行已编译逻辑图。
     *
     * <p>执行过程只在方法内部维护临时端口信号表：先写入外部输入引脚信号，
     * 再按拓扑顺序执行每个内部元件，最后从连到外部输出引脚的连线收集输出。
     * 未连接的输出面保持 0，缺失输入端口按元件定义规则默认为 0。</p>
     *
     * @param graph 编译后的逻辑图。
     * @param inputs 当前外部输入信号。
     * @param threshold 全局真假判断阈值，合法值为 0-15。
     * @return 外部输出面信号快照。
     */
    @Override
    public EvaluationResult evaluate(CompiledGraph graph, SignalVector inputs, int threshold) {
        ElementEvalContext context = new ElementEvalContext(threshold);
        Map<String, LogicElement> elementsById = indexElements(graph.source());
        Map<PortRef, Integer> portSignals = seedExternalInputs(inputs);

        for (String elementId : graph.evaluationOrder()) {
            LogicElement element = elementsById.get(elementId);
            if (element == null) {
                throw new IllegalArgumentException("编译结果引用了不存在的元件: " + elementId);
            }
            ElementDefinition definition = ElementDefinitions.get(element.type());
            Map<String, Integer> elementInputs = collectElementInputs(element, graph.source().wires(), portSignals);
            Map<String, Integer> elementOutputs = definition.evaluate(elementInputs, element.params(), context);
            publishElementOutputs(element, elementOutputs, portSignals);
        }

        return new EvaluationResult(collectExternalOutputs(graph.source().wires(), portSignals));
    }

    /**
     * 计算逻辑图复杂度。
     *
     * @param graph 待计算逻辑图。
     * @return 所有元件复杂度权重的总和。
     */
    @Override
    public int complexityOf(LogicGraph graph) {
        return LogicGraphAlgorithms.complexityOf(graph);
    }

    /**
     * 按元件 ID 建立索引。
     *
     * @param graph 逻辑图。
     * @return 保持图内元件顺序的索引。
     */
    private static Map<String, LogicElement> indexElements(LogicGraph graph) {
        Map<String, LogicElement> elementsById = new LinkedHashMap<>();
        for (LogicElement element : graph.elements()) {
            elementsById.put(element.id(), element);
        }
        return elementsById;
    }

    /**
     * 将六面外部输入信号写入端口信号表。
     *
     * @param inputs 六面输入信号快照。
     * @return 外部引脚端口到信号值的映射。
     */
    private static Map<PortRef, Integer> seedExternalInputs(SignalVector inputs) {
        Map<PortRef, Integer> portSignals = new HashMap<>();
        for (Direction direction : Direction.values()) {
            portSignals.put(PortRefs.externalPin(direction), inputs.get(direction));
        }
        return portSignals;
    }

    /**
     * 收集指定元件所有入线对应的输入端口信号。
     *
     * @param element 当前要执行的元件。
     * @param wires 逻辑图全部连线。
     * @param portSignals 已计算出的端口信号。
     * @return 元件输入端口 ID 到信号值的映射。
     */
    private static Map<String, Integer> collectElementInputs(LogicElement element, List<Wire> wires, Map<PortRef, Integer> portSignals) {
        Map<String, Integer> inputs = new HashMap<>();
        for (Wire wire : wires) {
            if (wire.to().isExternalPin() || !element.id().equals(wire.to().ownerId())) {
                continue;
            }
            inputs.put(wire.to().portId(), readSignal(wire.from(), portSignals));
        }
        return inputs;
    }

    /**
     * 将元件输出写回端口信号表，供后续元件或外部输出读取。
     *
     * @param element 已执行的元件。
     * @param elementOutputs 元件输出端口信号。
     * @param portSignals 全局临时端口信号表。
     */
    private static void publishElementOutputs(LogicElement element, Map<String, Integer> elementOutputs, Map<PortRef, Integer> portSignals) {
        for (Map.Entry<String, Integer> entry : elementOutputs.entrySet()) {
            portSignals.put(new PortRef(element.id(), entry.getKey()), entry.getValue());
        }
    }

    /**
     * 从连接到外部输出引脚的连线收集最终输出信号。
     *
     * @param wires 逻辑图全部连线。
     * @param portSignals 已计算出的端口信号。
     * @return 六面输出信号快照；未被驱动的方向保持 0。
     */
    private static SignalVector collectExternalOutputs(List<Wire> wires, Map<PortRef, Integer> portSignals) {
        EnumMap<Direction, Integer> outputs = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            outputs.put(direction, SignalVector.MIN_SIGNAL);
        }
        for (Wire wire : wires) {
            if (!wire.to().isExternalPin()) {
                continue;
            }
            PortRefs.externalPinDirection(wire.to().ownerId())
                    .ifPresent(direction -> outputs.put(direction, readSignal(wire.from(), portSignals)));
        }
        return new SignalVector(outputs);
    }

    /**
     * 从端口信号表读取信号，缺失端口按 0 处理。
     *
     * <p>正常编译图不会缺失已连接的上游输出；这里保留默认 0 是为了让执行器在草稿预览和手工构造测试中保持稳定。</p>
     *
     * @param portRef 端口引用。
     * @param portSignals 已计算出的端口信号。
     * @return 端口信号强度，范围最终由 SignalVector 或元件上下文保证。
     */
    private static int readSignal(PortRef portRef, Map<PortRef, Integer> portSignals) {
        return portSignals.getOrDefault(portRef, SignalVector.MIN_SIGNAL);
    }
}
