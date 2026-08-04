package com.github.zworion;

import com.github.zworion.config.Config;
import com.github.zworion.network.ModNetworking;
import com.github.zworion.registry.ModBlockEntities;
import com.github.zworion.registry.ModBlocks;
import com.github.zworion.registry.ModCreativeTabs;
import com.github.zworion.registry.ModItems;
import com.github.zworion.registry.ModMenus;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;

/**
 * ChipForge 模组主入口。
 *
 * <p>该类只负责接入 NeoForge 生命周期、注册项目的适配层入口以及挂载服务端配置。
 * 具体业务规则应放在 chip、logic、runtime 等业务包中，避免主类膨胀为全局流程控制器。</p>
 */
@Mod(ChipForge.MODID)
public class ChipForge {
    /**
     * 模组命名空间。
     *
     * <p>该值必须与 gradle.properties、资源目录 assets/chipforge 以及 neoforge.mods.toml 中的 mod id 保持一致。
     * 一旦发布后修改会破坏方块、物品、NBT 和资源定位兼容性。</p>
     */
    public static final String MODID = "chipforge";

    /**
     * 模组统一日志入口。
     *
     * <p>业务层和适配层后续均应复用该 logger，便于在启动日志中按同一来源过滤 ChipForge 相关信息。</p>
     */
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * 构造 NeoForge 模组实例并完成注册。
     *
     * @param modEventBus NeoForge 提供的模组生命周期事件总线，用于注册方块、物品、菜单和配置加载回调。
     * @param modContainer 当前模组容器，用于注册 server.toml 等配置规格。
     */
    public ChipForge(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(Config::onLoad);
        modEventBus.addListener(ModNetworking::register);

        /*
         * 所有 DeferredRegister 都必须在模组事件总线上注册。
         * 这里保持集中接线，具体注册对象仍由 registry 包负责声明。
         */
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModItems.register(modEventBus);
        ModMenus.register(modEventBus);
        ModCreativeTabs.register(modEventBus);

        /*
         * 服务端运行事件来自 NeoForge 全局事件总线，与模组生命周期事件总线分离。
         * 后续运行时 SavedData、Tick 协调器等服务端能力会通过这里的事件入口接入。
         */
        NeoForge.EVENT_BUS.register(this);
        modContainer.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
    }

    /**
     * NeoForge common setup 阶段回调。
     *
     * @param event common setup 生命周期事件；当前只用于记录启动流程，后续可承载线程安全的 enqueueWork 初始化。
     */
    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("ChipForge common setup");
    }

    /**
     * 服务端启动事件回调。
     *
     * @param event 服务端启动事件；后续运行时数据恢复、延迟任务调度等服务端初始化逻辑可以从这里接入。
     */
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("ChipForge server starting");
    }
}
