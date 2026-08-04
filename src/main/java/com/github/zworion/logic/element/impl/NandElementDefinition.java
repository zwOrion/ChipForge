package com.github.zworion.logic.element.impl;

import com.github.zworion.logic.element.ElementEvalContext;
import com.github.zworion.logic.element.FixedPortElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.Map;

/**
 * NAND 与非门定义。
 *
 * <p>AND 的反相：两个输入均为真时输出 0，否则输出 15。</p>
 */
public final class NandElementDefinition extends FixedPortElementDefinition {
    /**
     * 构造 NAND 元件定义。
     */
    public NandElementDefinition() {
        super(ElementType.NAND, 2, 1);
    }

    /**
     * 执行 NAND 与非门。
     *
     * @param inputs 输入端口信号，使用 in0 和 in1。
     * @param params NAND 无参数。
     * @param context 芯片级执行上下文。
     * @return out 输出端口信号。
     */
    @Override
    public Map<String, Integer> evaluate(Map<String, Integer> inputs, Map<String, String> params, ElementEvalContext context) {
        boolean and = context.isHigh(input(inputs, "in0")) && context.isHigh(input(inputs, "in1"));
        return Map.of(OUT, context.boolSignal(!and));
    }
}
