package com.github.zworion.logic.compile;

import java.util.List;

/**
 * 拓扑排序结果。
 *
 * <p>拓扑排序成功时返回执行顺序；失败时返回组合逻辑环路错误。
 * 该结果是编译阶段的中间值，公开出来便于单元测试直接验证图算法行为。</p>
 *
 * @param successful 拓扑排序是否成功。
 * @param evaluationOrder 成功时的元件执行顺序。
 * @param errors 失败时的中文错误信息。
 */
public record TopologicalSortResult(
        boolean successful,
        List<String> evaluationOrder,
        List<String> errors
) {
    /**
     * 归一化结果列表。
     */
    public TopologicalSortResult {
        evaluationOrder = List.copyOf(evaluationOrder);
        errors = List.copyOf(errors);
    }

    /**
     * 创建成功结果。
     *
     * @param evaluationOrder 拓扑排序得到的执行顺序。
     * @return 成功拓扑排序结果。
     */
    public static TopologicalSortResult success(List<String> evaluationOrder) {
        return new TopologicalSortResult(true, evaluationOrder, List.of());
    }

    /**
     * 创建失败结果。
     *
     * @param errors 环路或排序失败错误信息。
     * @return 失败拓扑排序结果。
     */
    public static TopologicalSortResult failed(List<String> errors) {
        return new TopologicalSortResult(false, List.of(), errors);
    }
}
