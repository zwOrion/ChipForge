package com.github.zworion.logic;

import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.compile.LogicGraphAlgorithms;
import com.github.zworion.logic.compile.TopologicalSortResult;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.validation.LogicGraphValidator;
import com.github.zworion.logic.validation.ValidationResult;
import com.github.zworion.runtime.signal.SignalVector;

import java.util.ArrayList;
import java.util.List;

/**
 * 逻辑图引擎默认实现。
 *
 * <p>v0.1.0 当前实现校验、复杂度计算和编译拓扑排序。完整执行器会在 4.2 阶段接入，
 * 因此 evaluate 暂时显式抛出异常，避免调用方误以为已经完成红石计算。</p>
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
     * @param graph 编译后的逻辑图。
     * @param inputs 当前外部输入信号。
     * @param threshold 全局真假判断阈值，合法值为 0-15。
     * @return 当前阶段不会返回结果。
     */
    @Override
    public EvaluationResult evaluate(CompiledGraph graph, SignalVector inputs, int threshold) {
        throw new UnsupportedOperationException("逻辑图执行器将在 4.2 阶段实现");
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
}
