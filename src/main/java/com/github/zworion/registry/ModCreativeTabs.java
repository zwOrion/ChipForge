package com.github.zworion.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.github.zworion.ChipForge.MODID;

/**
 * 创造模式物品栏注册入口。
 *
 * <p>该类只负责把 ChipForge 的可见物品放入独立物品栏，具体物品注册仍由 ModItems 和 ModBlocks 负责。</p>
 */
public final class ModCreativeTabs {
    /**
     * ChipForge 命名空间下的创造模式物品栏延迟注册器。
     */
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /**
     * ChipForge 主创造模式物品栏。
     *
     * <p>当前展示三档芯片、护目镜和芯片旋转工具；后续工坊、回收站和更多工具物品注册后会继续加入 displayItems。</p>
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CHIPFORGE_TAB = CREATIVE_TABS.register(
            "chipforge",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.chipforge"))
                    .withTabsBefore(CreativeModeTabs.REDSTONE_BLOCKS)
                    .icon(() -> ModItems.COPPER_LOGIC_CHIP.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.COPPER_LOGIC_CHIP.get());
                        output.accept(ModItems.IRON_LOGIC_CHIP.get());
                        output.accept(ModItems.GOLD_LOGIC_CHIP.get());
                        output.accept(ModItems.FREQUENCY_TEST_BLOCK.get());
                        output.accept(ModItems.TEST_CHIP_BOX.get());
                        output.accept(ModItems.ARCHITECT_GOGGLES.get());
                        output.accept(ModItems.CHIP_ROTATION_TOOL.get());
                    })
                    .build()
    );

    /**
     * 注册类不允许实例化。
     */
    private ModCreativeTabs() {
    }

    /**
     * 将创造模式物品栏注册器挂载到 NeoForge 模组事件总线。
     *
     * @param eventBus 模组事件总线，必须来自模组构造函数参数。
     */
    public static void register(IEventBus eventBus) {
        CREATIVE_TABS.register(eventBus);
    }
}
