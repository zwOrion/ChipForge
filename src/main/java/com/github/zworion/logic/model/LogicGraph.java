package com.github.zworion.logic.model;

import java.util.List;

/**
 * 芯片内部组合逻辑图。
 *
 * <p>逻辑图由元件和连线组成，必须经过校验和拓扑排序后才能执行。
 * 该模型不引用 Level、BlockPos 等世界对象，以保持可测试和可迁移。</p>
 *
 * @param schemaVersion 逻辑图 schema 版本。
 * @param elements 元件实例列表。
 * @param wires 连线列表。
 */
public record LogicGraph(
        int schemaVersion,
        List<LogicElement> elements,
        List<Wire> wires
) {
    /**
     * 当前逻辑图 schema 版本。
     */
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * 归一化逻辑图列表为不可变列表。
     */
    public LogicGraph {
        elements = List.copyOf(elements);
        wires = List.copyOf(wires);
    }

    /**
     * 创建空逻辑图。
     *
     * @return 不包含元件和连线的当前 schema 逻辑图。
     */
    public static LogicGraph empty() {
        return new LogicGraph(CURRENT_SCHEMA_VERSION, List.of(), List.of());
    }
}
