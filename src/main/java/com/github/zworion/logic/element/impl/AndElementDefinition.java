package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.FixedPortElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.Map;

/**
 * AND 与门定义。
 *
 * <p>两个输入均按芯片全局阈值判断为真时输出 15，否则输出 0。</p>
 */
public final class AndElementDefinition extends FixedPortElementDefinition {
    /**
     * 构造 AND 元件定义。
     */
    public AndElementDefinition() {
        super(ElementType.AND, 2, 1);
    }

    /**
     * 执行 AND 与门。
     *
     * @param inputs 输入端口信号，使用 in0 和 in1。
     * @param params AND 无参数。
     * @param context 芯片级执行上下文。
     * @return out 输出端口信号。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        boolean result = context.isHigh(input(inputs, "in0")) && context.isHigh(input(inputs, "in1"));
        return Map.of(OUT, context.boolSignal(result));
    }
}
