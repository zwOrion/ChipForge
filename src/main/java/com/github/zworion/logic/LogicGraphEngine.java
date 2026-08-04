package com.github.zworion.logic;

import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.logic.compile.CompiledGraph;
import com.github.zworion.logic.eval.EvaluationResult;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.validation.ValidationResult;
import com.github.zworion.runtime.signal.SignalVector;

/**
 * 逻辑图校验、编译和执行的核心接口。
 *
 * <p>该接口属于纯逻辑层，不应依赖世界状态。BlockEntity、GUI 和网络层只能通过该接口提交图数据和输入信号。</p>
 */
public interface LogicGraphEngine {
    /**
     * 校验逻辑图结构和外部引脚配置。
     *
     * @param graph 待校验逻辑图。
     * @param faces 芯片六面配置，用于确认外部引脚是否合法。
     * @return 校验结果，失败时应包含可定位到元件或连线的中文错误。
     */
    ValidationResult validate(LogicGraph graph, FaceConfig faces);

    /**
     * 编译逻辑图为可执行结构。
     *
     * @param graph 已通过校验的逻辑图。
     * @param faces 芯片六面配置。
     * @return 编译结果，包含拓扑执行顺序等运行所需数据。
     */
    CompiledGraph compile(LogicGraph graph, FaceConfig faces);

    /**
     * 在同一 Tick 内执行已编译逻辑图。
     *
     * @param graph 编译后的逻辑图。
     * @param inputs 当前外部输入信号。
     * @param threshold 全局真假判断阈值，合法值为 0-15。
     * @return 外部输出引脚信号结果。
     */
    EvaluationResult evaluate(CompiledGraph graph, SignalVector inputs, int threshold);

    /**
     * 计算逻辑图复杂度。
     *
     * @param graph 待计算逻辑图。
     * @return 所有元件复杂度权重的总和。
     */
    int complexityOf(LogicGraph graph);
}
