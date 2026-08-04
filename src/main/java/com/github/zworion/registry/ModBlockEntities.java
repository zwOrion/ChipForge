package com.github.zworion.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.github.zworion.ChipForge.MODID;

/**
 * 模组 BlockEntity 类型注册入口。
 *
 * <p>芯片、工坊、回收站等需要保存状态的方块都会在这里声明对应 BlockEntityType。</p>
 */
public final class ModBlockEntities {
    /**
     * ChipForge 命名空间下的 BlockEntityType 延迟注册器。
     */
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /**
     * 注册类不允许实例化。
     */
    private ModBlockEntities() {
    }

    /**
     * 将 BlockEntityType 注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        BLOCK_ENTITY_TYPES.register(eventBus);
    }
}
