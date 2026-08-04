package com.github.zworion.network;

/**
 * 模组网络包注册入口。
 *
 * <p>后续所有 C2S/S2C payload 都应在这里集中注册，并在服务端处理器中进行距离、维度、权限和目标方块状态校验。</p>
 */
public final class ModNetworking {
    /**
     * 注册类不允许实例化。
     */
    private ModNetworking() {
    }
}
