package com.github.zworion.network;

import com.github.zworion.network.payload.CureChipPayload;
import com.github.zworion.network.payload.ClearTestChipBoxCarriedPayload;
import com.github.zworion.network.payload.SaveDraftPayload;
import com.github.zworion.network.payload.TakeTestChipPayload;
import com.github.zworion.network.payload.UpdateFrequencyTestPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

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

    /**
     * 注册模组自定义网络 payload。
     *
     * <p>所有注册都使用同一个版本号，便于后续在协议字段变化时进行整体兼容判断。
     * 当前注册草稿保存、芯片固化和频率测试方块设置三个 C2S payload。</p>
     *
     * @param event NeoForge payload 注册事件。
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SaveDraftPayload.TYPE, SaveDraftPayload.STREAM_CODEC, SaveDraftPayload::handle);
        registrar.playToServer(CureChipPayload.TYPE, CureChipPayload.STREAM_CODEC, CureChipPayload::handle);
        registrar.playToServer(UpdateFrequencyTestPayload.TYPE, UpdateFrequencyTestPayload.STREAM_CODEC, UpdateFrequencyTestPayload::handle);
        registrar.playToServer(TakeTestChipPayload.TYPE, TakeTestChipPayload.STREAM_CODEC, TakeTestChipPayload::handle);
        registrar.playToServer(ClearTestChipBoxCarriedPayload.TYPE, ClearTestChipBoxCarriedPayload.STREAM_CODEC, ClearTestChipBoxCarriedPayload::handle);
    }
}
