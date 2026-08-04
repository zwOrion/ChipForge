package com.github.zworion.logic.validation;

import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.element.ElementDefinition;
import com.github.zworion.logic.element.ElementDefinitions;
import com.github.zworion.logic.element.PortSpec;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortDirection;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 逻辑图结构校验器。
 *
 * <p>该校验器负责 v0.1.0 的端口与连线规则：元件/连线 ID 唯一、端口引用存在、
 * 只允许输出连输入、输入端最多一条入线、外部引脚必须引用已配置面，以及必需输入端口不能悬空。</p>
 */
public final class LogicGraphValidator {
    /**
     * 工具类不允许实例化。
     */
    private LogicGraphValidator() {
    }

    /**
     * 校验逻辑图端口和连线结构。
     *
     * @param graph 待校验逻辑图。
     * @param faceConfig 芯片六面配置。
     * @return 校验结果，失败时包含可定位到元件、端口或连线的中文错误。
     */
    public static ValidationResult validatePortsAndWires(LogicGraph graph, FaceConfig faceConfig) {
        List<String> errors = new ArrayList<>();
        Map<String, LogicElement> elementsById = indexElements(graph.elements(), errors);
        validateElementParams(graph.elements(), errors);
        validateWireIds(graph.wires(), errors);
        validateWires(graph.wires(), elementsById, faceConfig, errors);
        validateRequiredInputs(graph.elements(), graph.wires(), elementsById, faceConfig, errors);
        if (errors.isEmpty()) {
            return ValidationResult.ok();
        }
        return ValidationResult.failed(errors);
    }

    /**
     * 按元件 ID 建立索引并校验唯一性。
     *
     * @param elements 逻辑图元件列表。
     * @param errors 错误收集列表。
     * @return 元件 ID 到元件实例的映射。
     */
    private static Map<String, LogicElement> indexElements(List<LogicElement> elements, List<String> errors) {
        Map<String, LogicElement> elementsById = new HashMap<>();
        Set<String> duplicateIds = new HashSet<>();
        for (LogicElement element : elements) {
            if (element.id() == null || element.id().isBlank()) {
                errors.add("元件 ID 不能为空");
                continue;
            }
            LogicElement previous = elementsById.putIfAbsent(element.id(), element);
            if (previous != null) {
                duplicateIds.add(element.id());
            }
        }
        for (String duplicateId : duplicateIds) {
            errors.add("元件 ID 重复: " + duplicateId);
        }
        return elementsById;
    }

    /**
     * 校验所有元件参数。
     *
     * @param elements 逻辑图元件列表。
     * @param errors 错误收集列表。
     */
    private static void validateElementParams(List<LogicElement> elements, List<String> errors) {
        for (LogicElement element : elements) {
            ElementDefinition definition = ElementDefinitions.get(element.type());
            for (String error : definition.validateParams(element.params())) {
                errors.add("元件 " + element.id() + " 参数错误: " + error);
            }
        }
    }

    /**
     * 校验连线 ID 唯一性。
     *
     * @param wires 连线列表。
     * @param errors 错误收集列表。
     */
    private static void validateWireIds(List<Wire> wires, List<String> errors) {
        Set<String> seenIds = new HashSet<>();
        Set<String> duplicateIds = new HashSet<>();
        for (Wire wire : wires) {
            if (wire.id() == null || wire.id().isBlank()) {
                errors.add("连线 ID 不能为空");
                continue;
            }
            if (!seenIds.add(wire.id())) {
                duplicateIds.add(wire.id());
            }
        }
        for (String duplicateId : duplicateIds) {
            errors.add("连线 ID 重复: " + duplicateId);
        }
    }

    /**
     * 校验每条连线的端口引用和方向。
     *
     * @param wires 连线列表。
     * @param elementsById 元件 ID 索引。
     * @param faceConfig 芯片六面配置。
     * @param errors 错误收集列表。
     */
    private static void validateWires(List<Wire> wires, Map<String, LogicElement> elementsById, FaceConfig faceConfig, List<String> errors) {
        Map<PortKey, List<String>> incomingWires = new HashMap<>();
        for (Wire wire : wires) {
            Optional<ResolvedPort> from = resolvePort(wire.from(), elementsById, faceConfig, errors, "连线 " + wire.id() + " 起点");
            Optional<ResolvedPort> to = resolvePort(wire.to(), elementsById, faceConfig, errors, "连线 " + wire.id() + " 终点");
            if (from.isEmpty() || to.isEmpty()) {
                continue;
            }
            validateWireDirection(wire, from.get(), to.get(), errors);
            if (to.get().direction() == PortDirection.INPUT) {
                incomingWires.computeIfAbsent(to.get().key(), ignored -> new ArrayList<>()).add(wire.id());
            }
        }
        validateSingleInputDriver(incomingWires, errors);
    }

    /**
     * 校验单条连线是否满足输出到输入的方向规则。
     *
     * @param wire 连线实例。
     * @param from 已解析起点端口。
     * @param to 已解析终点端口。
     * @param errors 错误收集列表。
     */
    private static void validateWireDirection(Wire wire, ResolvedPort from, ResolvedPort to, List<String> errors) {
        if (from.direction() == PortDirection.OUTPUT && to.direction() == PortDirection.INPUT) {
            return;
        }
        if (from.direction() == PortDirection.OUTPUT && to.direction() == PortDirection.OUTPUT) {
            errors.add("连线 " + wire.id() + " 不能连接输出端到输出端: " + from.describe() + " -> " + to.describe());
            return;
        }
        if (from.direction() == PortDirection.INPUT && to.direction() == PortDirection.INPUT) {
            errors.add("连线 " + wire.id() + " 不能连接输入端到输入端: " + from.describe() + " -> " + to.describe());
            return;
        }
        errors.add("连线 " + wire.id() + " 方向错误，必须从输出端连接到输入端: " + from.describe() + " -> " + to.describe());
    }

    /**
     * 校验每个输入端口最多被一条连线驱动。
     *
     * @param incomingWires 输入端口到入线 ID 列表的映射。
     * @param errors 错误收集列表。
     */
    private static void validateSingleInputDriver(Map<PortKey, List<String>> incomingWires, List<String> errors) {
        for (Map.Entry<PortKey, List<String>> entry : incomingWires.entrySet()) {
            if (entry.getValue().size() > 1) {
                errors.add("输入端口最多只能连接一条连线: " + entry.getKey().describe() + " <- " + String.join(", ", entry.getValue()));
            }
        }
    }

    /**
     * 校验所有必需输入端口是否已被连线驱动。
     *
     * @param elements 逻辑图元件列表。
     * @param wires 连线列表。
     * @param elementsById 元件 ID 索引。
     * @param faceConfig 芯片六面配置。
     * @param errors 错误收集列表。
     */
    private static void validateRequiredInputs(List<LogicElement> elements, List<Wire> wires, Map<String, LogicElement> elementsById, FaceConfig faceConfig, List<String> errors) {
        Set<PortKey> drivenInputs = wires.stream()
                .map(Wire::to)
                .filter(Objects::nonNull)
                .map(portRef -> resolvePort(portRef, elementsById, faceConfig, new ArrayList<>(), "必需输入检查"))
                .flatMap(Optional::stream)
                .filter(port -> port.direction() == PortDirection.INPUT)
                .map(ResolvedPort::key)
                .collect(Collectors.toSet());

        for (LogicElement element : elements) {
            ElementDefinition definition = ElementDefinitions.get(element.type());
            for (PortSpec inputPort : definition.inputPorts(element.params())) {
                if (inputPort.required() && !drivenInputs.contains(new PortKey(element.id(), inputPort.id()))) {
                    errors.add("元件 " + element.id() + " 的必需输入端口未连接: " + inputPort.id());
                }
            }
        }
    }

    /**
     * 解析端口引用为带方向的端口。
     *
     * @param portRef 端口引用。
     * @param elementsById 元件 ID 索引。
     * @param faceConfig 芯片六面配置。
     * @param errors 错误收集列表。
     * @param context 错误上下文描述。
     * @return 解析成功的端口；失败时返回空。
     */
    private static Optional<ResolvedPort> resolvePort(PortRef portRef, Map<String, LogicElement> elementsById, FaceConfig faceConfig, List<String> errors, String context) {
        if (portRef == null) {
            errors.add(context + " 端口引用不能为空");
            return Optional.empty();
        }
        if (portRef.isExternalPin()) {
            return resolveExternalPort(portRef, faceConfig, errors, context);
        }
        return resolveElementPort(portRef, elementsById, errors, context);
    }

    /**
     * 解析内部元件端口。
     *
     * @param portRef 端口引用。
     * @param elementsById 元件 ID 索引。
     * @param errors 错误收集列表。
     * @param context 错误上下文描述。
     * @return 解析成功的端口；失败时返回空。
     */
    private static Optional<ResolvedPort> resolveElementPort(PortRef portRef, Map<String, LogicElement> elementsById, List<String> errors, String context) {
        LogicElement element = elementsById.get(portRef.ownerId());
        if (element == null) {
            errors.add(context + " 引用了不存在的元件: " + portRef.ownerId());
            return Optional.empty();
        }
        ElementDefinition definition = ElementDefinitions.get(element.type());
        Map<String, PortSpec> portsById = allPortsById(definition, element);
        PortSpec portSpec = portsById.get(portRef.portId());
        if (portSpec == null) {
            errors.add(context + " 引用了元件 " + element.id() + " 不存在的端口: " + portRef.portId());
            return Optional.empty();
        }
        return Optional.of(new ResolvedPort(new PortKey(portRef.ownerId(), portRef.portId()), portSpec.direction(), "元件 " + element.id() + "." + portSpec.id()));
    }

    /**
     * 解析外部引脚端口。
     *
     * @param portRef 外部引脚端口引用。
     * @param faceConfig 芯片六面配置。
     * @param errors 错误收集列表。
     * @param context 错误上下文描述。
     * @return 解析成功的外部引脚端口；失败时返回空。
     */
    private static Optional<ResolvedPort> resolveExternalPort(PortRef portRef, FaceConfig faceConfig, List<String> errors, String context) {
        if (!PortRefs.EXTERNAL_PIN_PORT.equals(portRef.portId())) {
            errors.add(context + " 外部引脚端口必须是 " + PortRefs.EXTERNAL_PIN_PORT + ": " + portRef.portId());
            return Optional.empty();
        }
        Optional<Direction> direction = PortRefs.externalPinDirection(portRef.ownerId());
        if (direction.isEmpty()) {
            errors.add(context + " 引用了非法外部引脚方向: " + portRef.ownerId());
            return Optional.empty();
        }
        FaceMode mode = faceConfig.mode(direction.get());
        if (mode == FaceMode.DISABLED) {
            errors.add(context + " 引用了未配置的外部引脚面: " + direction.get().getSerializedName());
            return Optional.empty();
        }
        /*
         * 物理输入面把外部红石信号送入逻辑图，因此在图里是 OUTPUT；
         * 物理输出面接收逻辑图结果，因此在图里是 INPUT。
         */
        PortDirection portDirection = mode == FaceMode.INPUT ? PortDirection.OUTPUT : PortDirection.INPUT;
        return Optional.of(new ResolvedPort(new PortKey(portRef.ownerId(), portRef.portId()), portDirection, "外部引脚 " + direction.get().getSerializedName() + "." + portRef.portId()));
    }

    /**
     * 获取元件所有端口并按 ID 建立索引。
     *
     * @param definition 元件定义。
     * @param element 元件实例。
     * @return 端口 ID 到端口规格的映射。
     */
    private static Map<String, PortSpec> allPortsById(ElementDefinition definition, LogicElement element) {
        Map<String, PortSpec> portsById = new HashMap<>();
        Function<PortSpec, PortSpec> mergeFunction = Function.identity();
        definition.inputPorts(element.params()).forEach(port -> portsById.put(port.id(), mergeFunction.apply(port)));
        definition.outputPorts(element.params()).forEach(port -> portsById.put(port.id(), mergeFunction.apply(port)));
        return portsById;
    }

    /**
     * 已解析端口。
     *
     * @param key 端口唯一键。
     * @param direction 端口方向。
     * @param description 面向错误信息的端口描述。
     */
    private record ResolvedPort(
            PortKey key,
            PortDirection direction,
            String description
    ) {
        /**
         * 获取错误信息中的端口描述。
         *
         * @return 可读端口描述。
         */
        String describe() {
            return description;
        }
    }

    /**
     * 端口唯一键。
     *
     * @param ownerId 端口所属对象 ID。
     * @param portId 端口 ID。
     */
    private record PortKey(
            String ownerId,
            String portId
    ) {
        /**
         * 获取错误信息中的端口键描述。
         *
         * @return ownerId.portId 格式的描述。
         */
        String describe() {
            return ownerId + "." + portId;
        }
    }
}
