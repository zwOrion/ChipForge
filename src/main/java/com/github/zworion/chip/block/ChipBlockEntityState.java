package com.github.zworion.chip.block;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.runtime.signal.SignalVector;

import java.util.Objects;

/**
 * 芯片快照应用到 BlockEntity 后的初始运行态。
 *
 * <p>ChipSnapshot 只保存静态配置，不保存当前输出、输入基线和频率窗口等派生状态。
 * 当芯片从 NBT、物品数据或服务端操作写入 BlockEntity 时，必须通过本模型把静态快照转换为明确的运行态：
 * 输出先归零、输入基线重新建立、频率窗口由 BlockEntity 清空。已固化芯片会在后续邻居更新或固化流程中重新计算输出。</p>
 *
 * @param snapshot 应用到 BlockEntity 的芯片静态快照。
 * @param currentOutput 初始红石输出快照；转换时固定为六面全 0，避免保留旧运行态。
 * @param inputBaselineReady 输入基线是否已经建立；转换时固定为 false，下一次重算只建立基线。
 */
public record ChipBlockEntityState(
        ChipSnapshot snapshot,
        SignalVector currentOutput,
        boolean inputBaselineReady
) {
    /**
     * 归一化 BlockEntity 初始运行态。
     */
    public ChipBlockEntityState {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(currentOutput, "currentOutput");
    }

    /**
     * 从芯片静态快照创建 BlockEntity 初始运行态。
     *
     * <p>这里不区分草稿、已固化或熔毁状态，所有快照进入 BlockEntity 时都先丢弃旧派生输出。
     * 已固化芯片是否重新计算输出由 requiresOutputRecompute 暴露给调用方判断。</p>
     *
     * @param snapshot 芯片静态快照。
     * @return 对应的 BlockEntity 初始运行态。
     */
    public static ChipBlockEntityState fromSnapshot(ChipSnapshot snapshot) {
        return new ChipBlockEntityState(snapshot, SignalVector.zero(), false);
    }

    /**
     * 判断该状态是否需要在有世界上下文时重新计算输出。
     *
     * @return 已固化芯片返回 true；草稿和熔毁芯片固定输出为 0，不需要重算。
     */
    public boolean requiresOutputRecompute() {
        return snapshot.status() == ChipStatus.SEALED;
    }
}
