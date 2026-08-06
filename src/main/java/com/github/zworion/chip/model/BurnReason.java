package com.github.zworion.chip.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * 芯片熔毁原因。
 *
 * <p>熔毁原因会写入熔毁芯片 metadata，回收站和后续统计逻辑可以据此区分超频烧毁和寿命烧毁。</p>
 */
public enum BurnReason {
    /**
     * 20 Tick 窗口内有效输入激活次数超过芯片等级上限。
     */
    OVERCLOCK("overclock"),

    /**
     * 固化次数超过安全次数后触发寿命概率判定。
     */
    LIFETIME("lifetime");

    /**
     * 稳定持久化名称。
     */
    private final String serializedName;

    /**
     * 构造熔毁原因。
     *
     * @param serializedName NBT/JSON 中使用的小写稳定原因名。
     */
    BurnReason(String serializedName) {
        this.serializedName = serializedName;
    }

    /**
     * 获取稳定持久化名称。
     *
     * @return 用于 NBT/JSON 的小写原因名。
     */
    public String serializedName() {
        return serializedName;
    }

    /**
     * 从持久化字符串恢复熔毁原因。
     *
     * @param value NBT/JSON 中读取到的原因字符串，兼容稳定名称和历史枚举名。
     * @return 匹配到的熔毁原因；无法识别时返回空。
     */
    public static Optional<BurnReason> fromSerializedName(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(reason -> reason.serializedName.equalsIgnoreCase(value) || reason.name().equalsIgnoreCase(value))
                .findFirst();
    }
}
