package com.github.zworion.registry;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.github.zworion.ChipForge.MODID;

/**
 * 模组方块注册入口。
 *
 * <p>该类只声明和注册 Block，不承载方块行为。具体芯片方块行为后续应放在 chip.block 包中。</p>
 */
public final class ModBlocks {
    /**
     * ChipForge 命名空间下的方块延迟注册器。
     */
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);

    /**
     * 注册类不允许实例化。
     */
    private ModBlocks() {
    }

    /**
     * 将方块注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
