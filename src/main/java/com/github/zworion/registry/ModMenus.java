package com.github.zworion.registry;

import com.github.zworion.chip.menu.ChipEditorMenu;
import com.github.zworion.testblock.menu.FrequencyTestMenu;
import com.github.zworion.testchip.menu.TestChipBoxMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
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
     * 芯片编辑器/查看器菜单类型。
     *
     * <p>当前 v0.1.0 先使用同一个 MenuType 承载草稿编辑入口和已固化查看入口；
     * 具体可编辑能力由同步的 ChipStatus 决定。</p>
     */
    public static final DeferredHolder<MenuType<?>, MenuType<ChipEditorMenu>> CHIP_EDITOR = MENU_TYPES.register(
            "chip_editor",
            () -> IMenuTypeExtension.create(ChipEditorMenu::fromNetwork)
    );

    /**
     * 频率测试方块菜单类型。
     *
     * <p>该菜单没有物品槽，只同步测试方块位置和两个滑块初始值，后续修改通过 payload 写回服务端。</p>
     */
    public static final DeferredHolder<MenuType<?>, MenuType<FrequencyTestMenu>> FREQUENCY_TEST_BLOCK = MENU_TYPES.register(
            "frequency_test_block",
            () -> IMenuTypeExtension.create(FrequencyTestMenu::fromNetwork)
    );

    /**
     * 测试芯片箱菜单类型。
     *
     * <p>该菜单没有容器槽位，只同步方块坐标，并通过专用 payload 申请取出预设芯片。</p>
     */
    public static final DeferredHolder<MenuType<?>, MenuType<TestChipBoxMenu>> TEST_CHIP_BOX = MENU_TYPES.register(
            "test_chip_box",
            () -> IMenuTypeExtension.create(TestChipBoxMenu::fromNetwork)
    );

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
