package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.FixedPortElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.Map;

/**
 * SUB 减法器定义。
 *
 * <p>减法器使用原始红石强度相减，并将结果截断到 0-15；全局阈值不参与算术计算。</p>
 */
public final class SubElementDefinition extends FixedPortElementDefinition {
    /**
     * 构造 SUB 元件定义。
     */
    public SubElementDefinition() {
        super(ElementType.SUB, 2, 1);
    }

    /**
     * 执行 SUB 减法器。
     *
     * @param inputs 输入端口信号，使用 in0 和 in1。
     * @param params SUB 无参数。
     * @param context 芯片级执行上下文。
     * @return out 输出端口信号。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        int result = input(inputs, "in0") - input(inputs, "in1");
        return Map.of(OUT, context.clampSignal(result));
    }
}
