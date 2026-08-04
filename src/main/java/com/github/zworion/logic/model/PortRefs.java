package com.github.zworion.logic.model;

import net.minecraft.core.Direction;

import java.util.Optional;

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
     * 外部引脚统一端口 ID。
     *
     * <p>一个物理面就是一个引脚，因此每个外部引脚只有一个 signal 端口。
     * 输入面在逻辑图中表现为 OUTPUT 端口，输出面在逻辑图中表现为 INPUT 端口。</p>
     */
    public static final String EXTERNAL_PIN_PORT = "signal";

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

    /**
     * 创建外部引脚 ownerId。
     *
     * @param direction Minecraft 方块方向。
     * @return 形如 pin:north 的外部引脚 ownerId。
     */
    public static String externalPinOwner(Direction direction) {
        return EXTERNAL_PIN_PREFIX + direction.getSerializedName();
    }

    /**
     * 创建外部引脚端口引用。
     *
     * @param direction Minecraft 方块方向。
     * @return 指向该物理面的 signal 端口引用。
     */
    public static PortRef externalPin(Direction direction) {
        return new PortRef(externalPinOwner(direction), EXTERNAL_PIN_PORT);
    }

    /**
     * 从外部引脚 ownerId 解析方向。
     *
     * @param ownerId 外部引脚 ownerId。
     * @return 解析出的方向；不是外部引脚或方向非法时返回空。
     */
    public static Optional<Direction> externalPinDirection(String ownerId) {
        if (!isExternalPinOwner(ownerId)) {
            return Optional.empty();
        }
        String directionName = ownerId.substring(EXTERNAL_PIN_PREFIX.length());
        return Optional.ofNullable(Direction.byName(directionName));
    }
}
