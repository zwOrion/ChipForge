package com.github.zworion.chip.model;

import java.util.List;

/**
 * 芯片配置校验结果。
 *
 * <p>该结果用于领域模型层的轻量校验，例如阈值范围、六面输入输出配置等。
 * 更复杂的逻辑图校验仍由 logic.validation.ValidationResult 表达。</p>
 *
 * @param valid 当前配置是否通过校验。
 * @param errors 校验失败时返回给 GUI、日志或服务端响应的中文错误信息。
 */
public record ChipValidationResult(
        boolean valid,
        List<String> errors
) {
    /**
     * 归一化错误列表并保证成功结果不携带错误。
     */
    public ChipValidationResult {
        errors = List.copyOf(errors);
        if (valid && !errors.isEmpty()) {
            throw new IllegalArgumentException("valid result cannot contain errors");
        }
    }

    /**
     * 创建成功校验结果。
     *
     * @return 不携带错误信息的成功结果。
     */
    public static ChipValidationResult ok() {
        return new ChipValidationResult(true, List.of());
    }

    /**
     * 创建失败校验结果。
     *
     * @param errors 失败原因列表，调用方应传入可读的中文错误。
     * @return 携带错误信息的失败结果。
     */
    public static ChipValidationResult failed(List<String> errors) {
        return new ChipValidationResult(false, errors);
    }
}
