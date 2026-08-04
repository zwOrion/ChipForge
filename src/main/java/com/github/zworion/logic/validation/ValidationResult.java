package com.github.zworion.logic.validation;

import java.util.List;

/**
 * 逻辑图校验结果。
 *
 * <p>用于表达端口、连线、拓扑排序、组合环路等逻辑图层面的错误。
 * 错误信息应尽量包含元件 ID 或连线 ID，便于 GUI 高亮定位。</p>
 *
 * @param valid 逻辑图是否通过校验。
 * @param errors 校验失败时的中文错误信息列表。
 */
public record ValidationResult(
        boolean valid,
        List<String> errors
) {
    /**
     * 归一化错误列表为不可变列表。
     */
    public ValidationResult {
        errors = List.copyOf(errors);
    }

    /**
     * 创建成功校验结果。
     *
     * @return 不包含错误信息的成功结果。
     */
    public static ValidationResult ok() {
        return new ValidationResult(true, List.of());
    }

    /**
     * 创建失败校验结果。
     *
     * @param errors 中文错误信息列表。
     * @return 失败校验结果。
     */
    public static ValidationResult failed(List<String> errors) {
        return new ValidationResult(false, errors);
    }
}
