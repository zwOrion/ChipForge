package com.github.zworion.logic.element;

import com.github.zworion.logic.model.ElementType;

import java.util.List;
import java.util.Map;

/**
 * 元件定义基础抽象类。
 *
 * <p>该类只封装所有元件共享的 type、默认复杂度和公共读取工具。
 * 固定端口、动态端口和具体计算规则仍由子类表达。</p>
 */
public abstract class AbstractElementDefinition implements ElementDefinition {
    /**
     * 元件类型。
     */
    private final ElementType type;

    /**
     * 构造元件定义。
     *
     * @param type 元件类型。
     */
    protected AbstractElementDefinition(ElementType type) {
        this.type = type;
    }

    /**
     * 获取该定义对应的元件类型。
     *
     * @return ElementType 中的稳定类型。
     */
    @Override
    public final ElementType type() {
        return type;
    }

    /**
     * 校验元件参数。
     *
     * <p>大多数固定端口元件没有参数，因此默认合法。MAP 等参数化元件会覆盖该方法。</p>
     *
     * @param params 元件参数。
     * @return 默认返回空错误列表。
     */
    @Override
    public List<String> validateParams(Map<String, String> params) {
        return List.of();
    }

    /**
     * 获取默认复杂度。
     *
     * @param params 元件参数。
     * @return ElementType 中定义的复杂度权重。
     */
    @Override
    public int complexity(Map<String, String> params) {
        return type.complexityWeight();
    }

    /**
     * 读取输入信号，缺失输入按 0 处理。
     *
     * @param inputs 输入信号映射。
     * @param portId 输入端口 ID。
     * @return 端口信号强度，缺失时为 0。
     */
    protected final int input(Map<String, Integer> inputs, String portId) {
        return inputs.getOrDefault(portId, 0);
    }
}
