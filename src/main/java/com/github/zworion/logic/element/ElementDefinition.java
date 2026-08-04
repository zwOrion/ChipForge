package com.github.zworion.logic.element;

import com.github.zworion.logic.model.ElementType;

import java.util.List;
import java.util.Map;

/**
 * 逻辑元件类型定义接口。
 *
 * <p>ElementDefinition 是“某种元件如何工作”的无状态规则对象。
 * LogicElement 只保存图中的实例数据，校验、复杂度、端口和计算规则都通过该接口统一获取。</p>
 */
public interface ElementDefinition {
    /**
     * 获取该定义对应的元件类型。
     *
     * @return ElementType 中的稳定类型。
     */
    ElementType type();

    /**
     * 根据元件参数获取输入端口规格。
     *
     * @param params 元件参数。
     * @return 输入端口规格列表。
     */
    List<PortSpec> inputPorts(Map<String, String> params);

    /**
     * 根据元件参数获取输出端口规格。
     *
     * @param params 元件参数。
     * @return 输出端口规格列表。
     */
    List<PortSpec> outputPorts(Map<String, String> params);

    /**
     * 校验元件参数。
     *
     * @param params 元件参数。
     * @return 空列表表示合法；否则包含中文错误信息。
     */
    List<String> validateParams(Map<String, String> params);

    /**
     * 计算元件复杂度。
     *
     * @param params 元件参数。
     * @return 该元件计入逻辑图复杂度的权重。
     */
    int complexity(Map<String, String> params);

    /**
     * 执行单个元件。
     *
     * @param inputs 输入端口到红石信号强度的映射。
     * @param params 元件参数。
     * @param context 芯片级执行上下文。
     * @return 输出端口到红石信号强度的映射。
     */
    Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context);
}
