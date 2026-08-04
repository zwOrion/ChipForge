package com.github.zworion.logic.compile;

import com.github.zworion.logic.model.LogicGraph;

import java.util.List;

/**
 * 编译后的逻辑图。
 *
 * <p>编译结果保存可执行所需的派生数据，例如拓扑顺序。该对象不应修改原始 LogicGraph，
 * 以便编辑器和校验器可以安全复用源图。</p>
 *
 * @param source 编译来源逻辑图。
 * @param evaluationOrder 按拓扑排序得到的元件执行顺序。
 */
public record CompiledGraph(
        LogicGraph source,
        List<String> evaluationOrder
) {
    /**
     * 归一化执行顺序为不可变列表。
     */
    public CompiledGraph {
        evaluationOrder = List.copyOf(evaluationOrder);
    }
}
