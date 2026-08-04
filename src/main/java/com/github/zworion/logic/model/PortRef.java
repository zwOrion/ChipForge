package com.github.zworion.logic.model;

/**
 * 逻辑图中的端口引用。
 *
 * <p>ownerId 可以指向内部元件，也可以使用 pin: 前缀指向芯片外部物理面。
 * 该结构只表达引用关系，具体端口合法性由逻辑图校验器负责。</p>
 *
 * @param ownerId 端口所属对象 ID，内部元件 ID 或外部引脚 ID。
 * @param portId 所属对象内的端口 ID。
 */
public record PortRef(
        String ownerId,
        String portId
) {
    /**
     * 判断该端口引用是否指向芯片外部引脚。
     *
     * @return ownerId 使用 pin: 前缀时返回 true。
     */
    public boolean isExternalPin() {
        return ownerId != null && ownerId.startsWith("pin:");
    }
}
