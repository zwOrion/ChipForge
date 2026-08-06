package com.github.zworion.chip.model;

import net.minecraft.util.StringRepresentable;

import java.util.Arrays;
import java.util.Optional;

/**
 * 芯片六个物理面的配置模式。
 *
 * <p>需求规定一个面就是一个引脚，因此每个 Direction 只能独立配置为输入、输出或禁用。</p>
 */
public enum FaceMode implements StringRepresentable {
    /**
     * 输入面：读取相邻方块红石强度，信号变化会计入该芯片的输入脉冲窗口。
     */
    INPUT("input"),

    /**
     * 输出面：由芯片计算结果驱动相邻方块红石更新。
     */
    OUTPUT("output"),

    /**
     * 禁用面：不参与红石输入、输出和逻辑图外部引脚映射。
     */
    DISABLED("disabled");

    /**
     * 稳定持久化名称。
     */
    private final String serializedName;

    /**
     * 构造面模式。
     *
     * @param serializedName NBT/JSON 中使用的小写稳定模式名。
     */
    FaceMode(String serializedName) {
        this.serializedName = serializedName;
    }

    /**
     * 获取稳定持久化名称。
     *
     * @return 用于 NBT/JSON 的小写模式名。
     */
    public String serializedName() {
        return serializedName;
    }

    /**
     * 获取 Minecraft 方块状态系统使用的稳定名称。
     *
     * <p>EnumProperty 会通过该方法把枚举值写入 blockstate 字符串。这里与 NBT/JSON 的
     * serializedName 保持一致，避免视觉状态和持久化状态出现两套命名。</p>
     *
     * @return 方块状态、模型条件和资源 JSON 中使用的小写模式名。
     */
    @Override
    public String getSerializedName() {
        return serializedName;
    }

    /**
     * 从持久化字符串恢复面模式。
     *
     * @param value NBT/JSON 中读取到的模式字符串，兼容稳定名称和历史枚举名。
     * @return 匹配到的面模式；无法识别时返回空。
     */
    public static Optional<FaceMode> fromSerializedName(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(mode -> mode.serializedName.equalsIgnoreCase(value) || mode.name().equalsIgnoreCase(value))
                .findFirst();
    }
}
