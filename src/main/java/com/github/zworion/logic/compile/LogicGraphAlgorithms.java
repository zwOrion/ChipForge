package com.github.zworion.logic.compile;

import com.github.zworion.logic.element.ElementDefinitions;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.Wire;
import com.github.zworion.logic.validation.ValidationResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * 逻辑图算法集合。
 *
 * <p>该类只处理纯图算法和复杂度计算，不关心 NeoForge 世界状态，也不执行红石信号计算。
 * 端口是否合法由 LogicGraphValidator 负责，拓扑排序只根据内部元件之间的依赖关系工作。</p>
 */
public final class LogicGraphAlgorithms {
    /**
     * 工具类不允许实例化。
     */
    private LogicGraphAlgorithms() {
    }

    /**
     * 计算逻辑图复杂度。
     *
     * @param graph 待计算逻辑图。
     * @return 所有元件定义复杂度权重的总和。
     */
    public static int complexityOf(LogicGraph graph) {
        int complexity = 0;
        for (LogicElement element : graph.elements()) {
            complexity += ElementDefinitions.get(element.type()).complexity(element.params());
        }
        return complexity;
    }

    /**
     * 对逻辑图执行拓扑排序。
     *
     * @param graph 待排序逻辑图。
     * @return 成功时包含全部元件 ID 的拓扑顺序；存在环路时返回失败结果。
     */
    public static TopologicalSortResult topologicalSort(LogicGraph graph) {
        Map<String, LogicElement> elementsById = indexElements(graph.elements());
        Map<String, Set<String>> outgoing = createEmptyAdjacency(elementsById.keySet());
        Map<String, Integer> indegree = createZeroIndegree(elementsById.keySet());

        /*
         * 只把“内部元件输出 -> 内部元件输入”的连线纳入拓扑依赖。
         * 外部输入引脚没有内部依赖，外部输出引脚也不产生新的内部节点。
         */
        for (Wire wire : graph.wires()) {
            if (wire.from() == null || wire.to() == null) {
                continue;
            }
            String fromOwner = wire.from().ownerId();
            String toOwner = wire.to().ownerId();
            if (!elementsById.containsKey(fromOwner) || !elementsById.containsKey(toOwner)) {
                continue;
            }
            if (outgoing.get(fromOwner).add(toOwner)) {
                indegree.put(toOwner, indegree.get(toOwner) + 1);
            }
        }

        Queue<String> ready = new ArrayDeque<>();
        for (Map.Entry<String, Integer> entry : indegree.entrySet()) {
            if (entry.getValue() == 0) {
                ready.add(entry.getKey());
            }
        }

        List<String> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            String current = ready.remove();
            order.add(current);
            for (String next : outgoing.get(current)) {
                int nextIndegree = indegree.get(next) - 1;
                indegree.put(next, nextIndegree);
                if (nextIndegree == 0) {
                    ready.add(next);
                }
            }
        }

        if (order.size() == elementsById.size()) {
            return TopologicalSortResult.success(order);
        }
        return TopologicalSortResult.failed(cycleErrors(indegree));
    }

    /**
     * 校验逻辑图是否不存在组合环路。
     *
     * @param graph 待校验逻辑图。
     * @return 不存在环路时返回成功；否则包含环路相关元件 ID。
     */
    public static ValidationResult validateAcyclic(LogicGraph graph) {
        TopologicalSortResult result = topologicalSort(graph);
        if (result.successful()) {
            return ValidationResult.ok();
        }
        return ValidationResult.failed(result.errors());
    }

    /**
     * 按元件 ID 建立索引。
     *
     * @param elements 元件列表。
     * @return 保持原始列表顺序的元件索引。
     */
    private static Map<String, LogicElement> indexElements(List<LogicElement> elements) {
        Map<String, LogicElement> elementsById = new LinkedHashMap<>();
        for (LogicElement element : elements) {
            elementsById.put(element.id(), element);
        }
        return elementsById;
    }

    /**
     * 创建空邻接表。
     *
     * @param elementIds 元件 ID 集合。
     * @return 每个元件 ID 对应一个空后继集合。
     */
    private static Map<String, Set<String>> createEmptyAdjacency(Set<String> elementIds) {
        Map<String, Set<String>> outgoing = new HashMap<>();
        for (String elementId : elementIds) {
            outgoing.put(elementId, new HashSet<>());
        }
        return outgoing;
    }

    /**
     * 创建入度表。
     *
     * @param elementIds 元件 ID 集合。
     * @return 每个元件 ID 入度均为 0 的映射。
     */
    private static Map<String, Integer> createZeroIndegree(Set<String> elementIds) {
        Map<String, Integer> indegree = new LinkedHashMap<>();
        for (String elementId : elementIds) {
            indegree.put(elementId, 0);
        }
        return indegree;
    }

    /**
     * 根据剩余入度生成环路错误信息。
     *
     * @param indegree 拓扑排序结束后的入度表。
     * @return 包含环路候选元件 ID 的错误信息列表。
     */
    private static List<String> cycleErrors(Map<String, Integer> indegree) {
        List<String> cycleElements = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : indegree.entrySet()) {
            if (entry.getValue() > 0) {
                cycleElements.add(entry.getKey());
            }
        }
        return List.of("组合逻辑环路检测失败，涉及元件: " + String.join(", ", cycleElements));
    }
}
