package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;

import java.util.List;

/**
 * 芯片静态配置校验结果。
 *
 * <p>该结果用于草稿保存和固化前校验。它保留合并玩家输入后的草稿快照、逻辑图复杂度和错误列表，
 * 让网络 payload 只负责玩家、菜单、库存和世界状态校验，不再重复实现纯领域规则。</p>
 *
 * @param draft 已合并名称、阈值、六面配置和逻辑图的草稿快照。
 * @param complexity 当前逻辑图复杂度；校验失败且无法计算复杂度时为 0。
 * @param errors 校验错误列表；空列表代表配置可保存或可固化。
 */
public record ChipConfigurationValidation(
        ChipSnapshot draft,
        int complexity,
        List<String> errors
) {
    /**
     * 归一化错误列表为不可变列表。
     */
    public ChipConfigurationValidation {
        errors = List.copyOf(errors);
    }

    /**
     * 判断校验是否通过。
     *
     * @return 没有错误时返回 true。
     */
    public boolean valid() {
        return errors.isEmpty();
    }

    /**
     * 创建失败校验结果。
     *
     * @param draft 当前草稿快照或原始快照。
     * @param error 单条错误信息。
     * @return 包含该错误的失败结果。
     */
    public static ChipConfigurationValidation failed(ChipSnapshot draft, String error) {
        return failed(draft, List.of(error));
    }

    /**
     * 创建失败校验结果。
     *
     * @param draft 当前草稿快照或原始快照。
     * @param errors 错误信息列表。
     * @return 包含错误列表的失败结果。
     */
    public static ChipConfigurationValidation failed(ChipSnapshot draft, List<String> errors) {
        return new ChipConfigurationValidation(draft, 0, errors);
    }
}
