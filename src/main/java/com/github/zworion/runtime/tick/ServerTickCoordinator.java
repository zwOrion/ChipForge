package com.github.zworion.runtime.tick;

import net.minecraft.server.level.ServerLevel;

/**
 * 服务端 Tick 协调器接口。
 *
 * <p>后续时钟、延时、频率窗口和运行时定期落盘都应通过统一协调器接入服务端 Tick，避免多个模块散落注册事件。</p>
 */
public interface ServerTickCoordinator {
    /**
     * 执行一次服务端世界 Tick 级协调逻辑。
     *
     * @param level 当前服务端世界。
     */
    void tick(ServerLevel level);
}
