package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.FixedPortElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.Map;

/**
 * NOR 或非门定义。
 *
 * <p>OR 的反相：任一输入为真时输出 0，否则输出 15。</p>
 */
public final class NorElementDefinition extends FixedPortElementDefinition {
    /**
     * 构造 NOR 元件定义。
     */
    public NorElementDefinition() {
        super(ElementType.NOR, 2, 1);
    }

    /**
     * 执行 NOR 或非门。
     *
     * @param inputs 输入端口信号，使用 in0 和 in1。
     * @param params NOR 无参数。
     * @param context 芯片级执行上下文。
     * @return out 输出端口信号。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        boolean or = context.isHigh(input(inputs, "in0")) || context.isHigh(input(inputs, "in1"));
        return Map.of(OUT, context.boolSignal(!or));
    }
}
