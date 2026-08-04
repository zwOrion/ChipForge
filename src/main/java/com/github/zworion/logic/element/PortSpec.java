package com.github.zworion.logic.element;

import com.github.zworion.logic.model.PortDirection;

/**
 * 元件端口规格。
 *
 * <p>端口规格描述某类元件在指定参数下拥有的输入或输出端口。
 * 校验器和 GUI 都应从 ElementDefinition 获取端口规格，避免端口命名散落在多个模块。</p>
 *
 * @param id 端口 ID，例如 in0、in1、out、out0。
 * @param direction 端口方向。
 * @param required 输入端口是否必须被连线驱动；输出端口通常不要求必须连接。
 */
public record PortSpec(
        String id,
        PortDirection direction,
        boolean required
) {
    /**
     * 创建必需输入端口规格。
     *
     * @param id 输入端口 ID。
     * @return 方向为 INPUT 且 required=true 的端口规格。
     */
    public static PortSpec requiredInput(String id) {
        return new PortSpec(id, PortDirection.INPUT, true);
    }

    /**
     * 创建输出端口规格。
     *
     * @param id 输出端口 ID。
     * @return 方向为 OUTPUT 且 required=false 的端口规格。
     */
    public static PortSpec output(String id) {
        return new PortSpec(id, PortDirection.OUTPUT, false);
    }
}
