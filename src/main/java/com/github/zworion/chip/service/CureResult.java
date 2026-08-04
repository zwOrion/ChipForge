package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;

import java.util.List;

/**
 * 芯片固化操作结果。
 *
 * @param successful 固化是否成功。
 * @param chip 成功时为已固化快照，失败时通常为原始快照。
 * @param errors 固化失败原因列表，应使用中文并可展示给玩家。
 */
public record CureResult(
        boolean successful,
        ChipSnapshot chip,
        List<String> errors
) {
    /**
     * 归一化错误列表为不可变列表。
     */
    public CureResult {
        errors = List.copyOf(errors);
    }
}
