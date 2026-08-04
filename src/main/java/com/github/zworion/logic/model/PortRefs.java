package com.github.zworion.logic.model;

/**
 * 端口引用命名工具。
 *
 * <p>该类集中维护外部引脚 ownerId 前缀，避免 NBT codec、图校验器和 GUI 各自拼接字符串。</p>
 */
public final class PortRefs {
    /**
     * 外部引脚 ownerId 前缀。
     */
    public static final String EXTERNAL_PIN_PREFIX = "pin:";

    /**
     * 工具类不允许实例化。
     */
    private PortRefs() {
    }

    /**
     * 判断 ownerId 是否表示芯片外部引脚。
     *
     * @param ownerId 端口所属对象 ID。
     * @return 使用外部引脚前缀时返回 true。
     */
    public static boolean isExternalPinOwner(String ownerId) {
        return ownerId != null && ownerId.startsWith(EXTERNAL_PIN_PREFIX);
    }
}
