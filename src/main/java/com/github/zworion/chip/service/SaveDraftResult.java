package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;

import java.util.List;

/**
 * 保存草稿操作结果。
 *
 * @param successful 草稿是否保存成功。
 * @param chip 成功时为更新后的草稿快照，失败时通常为原始快照。
 * @param errors 保存失败原因列表，应使用中文并可展示给玩家。
 */
public record SaveDraftResult(
        boolean successful,
        ChipSnapshot chip,
        List<String> errors
) {
    /**
     * 归一化错误列表为不可变列表。
     */
    public SaveDraftResult {
        errors = List.copyOf(errors);
    }
}
