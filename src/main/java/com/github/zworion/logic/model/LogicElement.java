package com.github.zworion.logic.model;

import java.util.Map;

/**
 * 逻辑图中的一个元件实例。
 *
 * <p>元件实例只保存编辑器坐标、类型和参数，不直接保存计算结果。
 * 计算结果应由编译后的执行器在同一 Tick 内临时产生。</p>
 *
 * @param id 图内唯一元件 ID。
 * @param type 元件类型。
 * @param x 编辑器画布 X 坐标。
 * @param y 编辑器画布 Y 坐标。
 * @param params 元件参数，例如 MAP 映射表或比较器配置。
 */
public record LogicElement(
        String id,
        ElementType type,
        int x,
        int y,
        Map<String, String> params
) {
    /**
     * 归一化元件参数为不可变 Map。
     */
    public LogicElement {
        params = Map.copyOf(params);
    }
}
