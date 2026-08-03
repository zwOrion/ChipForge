package com.github.zworion.logic.compile;

import com.github.zworion.logic.model.LogicGraph;

import java.util.List;

public record CompiledGraph(
        LogicGraph source,
        List<String> evaluationOrder
) {
    public CompiledGraph {
        evaluationOrder = List.copyOf(evaluationOrder);
    }
}
