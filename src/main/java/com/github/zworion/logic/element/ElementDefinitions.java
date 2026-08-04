package com.github.zworion.logic.element;

import com.github.zworion.logic.element.impl.AddElementDefinition;
import com.github.zworion.logic.element.impl.AndElementDefinition;
import com.github.zworion.logic.element.impl.CmpElementDefinition;
import com.github.zworion.logic.element.impl.MapElementDefinition;
import com.github.zworion.logic.element.impl.NandElementDefinition;
import com.github.zworion.logic.element.impl.NorElementDefinition;
import com.github.zworion.logic.element.impl.NotElementDefinition;
import com.github.zworion.logic.element.impl.OrElementDefinition;
import com.github.zworion.logic.element.impl.SubElementDefinition;
import com.github.zworion.logic.element.impl.XorElementDefinition;
import com.github.zworion.logic.model.ElementType;

import java.util.EnumMap;
import java.util.Map;

/**
 * 元件定义注册表。
 *
 * <p>该注册表把持久化数据中的 ElementType 映射到无状态 ElementDefinition。
 * 执行器、校验器、复杂度计算和 GUI 元件库都应通过这里获取元件规则。</p>
 */
public final class ElementDefinitions {
    /**
     * 所有 v0.1.0 基础元件定义。
     */
    private static final Map<ElementType, ElementDefinition> DEFINITIONS = createDefinitions();

    /**
     * 工具类不允许实例化。
     */
    private ElementDefinitions() {
    }

    /**
     * 获取指定类型的元件定义。
     *
     * @param type 元件类型。
     * @return 对应的无状态元件定义。
     */
    public static ElementDefinition get(ElementType type) {
        ElementDefinition definition = DEFINITIONS.get(type);
        if (definition == null) {
            throw new IllegalArgumentException("未注册的元件类型: " + type);
        }
        return definition;
    }

    /**
     * 获取全部元件定义。
     *
     * @return 不可变元件定义映射。
     */
    public static Map<ElementType, ElementDefinition> all() {
        return DEFINITIONS;
    }

    /**
     * 创建元件定义映射。
     *
     * @return ElementType 到 ElementDefinition 的不可变映射。
     */
    private static Map<ElementType, ElementDefinition> createDefinitions() {
        EnumMap<ElementType, ElementDefinition> definitions = new EnumMap<>(ElementType.class);
        register(definitions, new AndElementDefinition());
        register(definitions, new OrElementDefinition());
        register(definitions, new NotElementDefinition());
        register(definitions, new NandElementDefinition());
        register(definitions, new NorElementDefinition());
        register(definitions, new XorElementDefinition());
        register(definitions, new AddElementDefinition());
        register(definitions, new SubElementDefinition());
        register(definitions, new CmpElementDefinition());
        register(definitions, new MapElementDefinition());
        return Map.copyOf(definitions);
    }

    /**
     * 注册一个元件定义。
     *
     * @param definitions 正在构建的定义映射。
     * @param definition 待注册定义。
     */
    private static void register(Map<ElementType, ElementDefinition> definitions, ElementDefinition definition) {
        ElementDefinition previous = definitions.put(definition.type(), definition);
        if (previous != null) {
            throw new IllegalStateException("重复注册元件定义: " + definition.type());
        }
    }
}
