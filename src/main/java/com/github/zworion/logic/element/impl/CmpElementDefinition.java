package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.FixedPortElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.Map;

/**
 * CMP 比较器定义。
 *
 * <p>比较器使用原始红石强度比较：in0 大于等于 in1 时输出 15，否则输出 0。</p>
 */
public final class CmpElementDefinition extends FixedPortElementDefinition {
    /**
     * 构造 CMP 元件定义。
     */
    public CmpElementDefinition() {
        super(ElementType.CMP, 2, 1);
    }

    /**
     * 执行 CMP 比较器。
     *
     * @param inputs 输入端口信号，使用 in0 和 in1。
     * @param params CMP 无参数。
     * @param context 芯片级执行上下文。
     * @return out 输出端口信号。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        boolean result = input(inputs, "in0") >= input(inputs, "in1");
        return Map.of(OUT, context.boolSignal(result));
    }
}
