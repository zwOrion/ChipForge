package com.github.zworion.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.github.zworion.ChipForge.MODID;

/**
 * 模组菜单类型注册入口。
 *
 * <p>芯片编辑器、查看器、工坊和回收站 GUI 对应的 MenuType 都会在这里注册。</p>
 */
public final class ModMenus {
    /**
     * ChipForge 命名空间下的 MenuType 延迟注册器。
     */
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, MODID);

    /**
     * 注册类不允许实例化。
     */
    private ModMenus() {
    }

    /**
     * 将菜单类型注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        MENU_TYPES.register(eventBus);
    }
}
