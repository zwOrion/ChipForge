package com.github.zworion.chip.service;

import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.runtime.signal.SignalVector;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * 芯片运行时红石响应服务。
 *
 * <p>该接口位于业务编排层，负责把 NeoForge 方块邻居更新转换为芯片输入读取、逻辑重算、输出写回和熔毁处理。</p>
 */
public interface ChipRuntimeService {
    /**
     * 处理邻居红石信号变化。
     *
     * @param level 服务端世界。
     * @param pos 芯片方块坐标。
     */
    void onNeighborSignalChanged(ServerLevel level, BlockPos pos);

    /**
     * 根据输入信号重新计算芯片输出。
     *
     * @param level 服务端世界。
     * @param pos 芯片方块坐标。
     * @param input 当前六面输入信号快照。
     */
    void recomputeOutput(ServerLevel level, BlockPos pos, SignalVector input);

    /**
     * 将芯片转换为熔毁状态。
     *
     * @param level 服务端世界。
     * @param pos 芯片方块坐标。
     * @param reason 熔毁原因。
     */
    void burn(ServerLevel level, BlockPos pos, BurnReason reason);
}
