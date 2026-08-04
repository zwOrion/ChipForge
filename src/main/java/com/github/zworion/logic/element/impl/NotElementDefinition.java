package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.FixedPortElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.Map;

/**
 * NOT 非门定义。
 *
 * <p>输入按芯片全局阈值判断为真时输出 0，否则输出 15。</p>
 */
public final class NotElementDefinition extends FixedPortElementDefinition {
    /**
     * 构造 NOT 元件定义。
     */
    public NotElementDefinition() {
        super(ElementType.NOT, 1, 1);
    }

    /**
     * 执行 NOT 非门。
     *
     * @param inputs 输入端口信号，使用 in0。
     * @param params NOT 无参数。
     * @param context 芯片级执行上下文。
     * @return out 输出端口信号。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        return Map.of(OUT, context.boolSignal(!context.isHigh(input(inputs, "in0"))));
    }
}
