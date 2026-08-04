package com.github.zworion.registry;

import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.github.zworion.ChipForge.MODID;

/**
 * 模组物品注册入口。
 *
 * <p>该类集中声明 Item 和 BlockItem。复杂交互物品后续应放在对应业务包中实现，再由这里注册。</p>
 */
public final class ModItems {
    /**
     * ChipForge 命名空间下的物品延迟注册器。
     */
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /**
     * 建筑师护目镜物品。
     *
     * <p>v0.1.0 只提供基础物品框架；v0.2.0 会扩展为优化区域和框选可视化入口。</p>
     */
    public static final DeferredItem<Item> ARCHITECT_GOGGLES = ITEMS.registerItem(
            "architect_goggles",
            Item::new,
            properties -> properties.stacksTo(1)
    );

    /**
     * 注册类不允许实例化。
     */
    private ModItems() {
    }

    /**
     * 将物品注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
