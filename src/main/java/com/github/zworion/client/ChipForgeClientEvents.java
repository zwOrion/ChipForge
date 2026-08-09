package com.github.zworion.client;

import com.github.zworion.ChipForge;
import com.github.zworion.client.gui.ChipEditorScreen;
import com.github.zworion.client.gui.FrequencyTestScreen;
import com.github.zworion.client.gui.TestChipBoxScreen;
import com.github.zworion.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * ChipForge 客户端事件接入。
 *
 * <p>该类只在客户端加载，用于注册 Screen、渲染器等纯客户端能力。
 * 服务端逻辑不能引用这里的类，避免 dedicated server 加载客户端专用 Minecraft 类。</p>
 */
@EventBusSubscriber(modid = ChipForge.MODID, value = Dist.CLIENT)
public final class ChipForgeClientEvents {
    /**
     * 工具类不允许实例化。
     */
    private ChipForgeClientEvents() {
    }

    /**
     * 注册菜单对应的客户端 Screen。
     *
     * @param event NeoForge 客户端菜单屏幕注册事件。
     */
    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.CHIP_EDITOR.get(), ChipEditorScreen::new);
        event.register(ModMenus.FREQUENCY_TEST_BLOCK.get(), FrequencyTestScreen::new);
        event.register(ModMenus.TEST_CHIP_BOX.get(), TestChipBoxScreen::new);
    }
}
