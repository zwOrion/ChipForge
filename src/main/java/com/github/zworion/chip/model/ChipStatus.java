package com.github.zworion.chip.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * 芯片生命周期状态。
 *
 * <p>状态转换只允许通过明确的业务动作发生：草稿固化为已固化，已固化可调整回草稿，已固化可因超频或寿命熔毁。
 * 熔毁状态为终态，不能恢复为可用芯片。</p>
 */
public enum ChipStatus {
    /**
     * 草稿状态：保留编辑数据，但不响应红石信号。
     */
    DRAFT("draft"),

    /**
     * 已固化状态：响应红石信号，并参与频率和寿命规则。
     */
    SEALED("sealed"),

    /**
     * 熔毁状态：只保留回收所需 metadata，原有逻辑数据必须清空。
     */
    BURNT("burnt");

    /**
     * 稳定持久化名称。
     */
    private final String serializedName;

    /**
     * 构造芯片状态。
     *
     * @param serializedName NBT/JSON 中使用的小写稳定状态名。
     */
    ChipStatus(String serializedName) {
        this.serializedName = serializedName;
    }

    /**
     * 获取稳定持久化名称。
     *
     * @return 用于 NBT/JSON 的小写状态名。
     */
    public String serializedName() {
        return serializedName;
    }

    /**
     * 判断当前状态是否允许转换到目标状态。
     *
     * @param next 目标状态。
     * @return 如果该转换符合芯片生命周期规则则返回 true。
     */
    public boolean canTransitionTo(ChipStatus next) {
        return switch (this) {
            case DRAFT -> next == SEALED;
            case SEALED -> next == DRAFT || next == BURNT;
            case BURNT -> false;
        };
    }

    /**
     * 从持久化字符串恢复芯片状态。
     *
     * @param value NBT/JSON 中读取到的状态字符串，兼容稳定名称和历史枚举名。
     * @return 匹配到的芯片状态；无法识别时返回空。
     */
    public static Optional<ChipStatus> fromSerializedName(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(status -> status.serializedName.equalsIgnoreCase(value) || status.name().equalsIgnoreCase(value))
                .findFirst();
    }
}
