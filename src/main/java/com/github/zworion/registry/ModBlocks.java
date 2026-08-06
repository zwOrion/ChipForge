package com.github.zworion.registry;

import com.github.zworion.chip.block.LogicChipBlock;
import com.github.zworion.chip.model.ChipTier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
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

    /*
     * Minecraft 1.21.11 的 BlockBehaviour.Properties 在构造 Block 时必须已经绑定方块 ResourceKey。
     * 因此芯片方块统一使用 NeoForge 的 registerBlock helper，由 DeferredRegister 根据注册名注入 id；
     * 如果改回普通 register + 手动 new Block，会在服务端启动注册阶段触发 “Block id not set”。
     */

    /**
     * 铜基逻辑芯片方块。
     *
     * <p>铜基芯片作为 v0.1.0 最低门槛载体，硬度略低，适合早期红石逻辑实验。</p>
     */
    public static final DeferredBlock<LogicChipBlock> COPPER_LOGIC_CHIP = BLOCKS.registerBlock(
            "copper_logic_chip",
            properties -> new LogicChipBlock(ChipTier.COPPER, properties),
            () -> chipProperties(2.0F, 6.0F)
    );

    /**
     * 铁基逻辑芯片方块。
     *
     * <p>铁基芯片拥有更高复杂度和频率承载能力，方块强度也略高于铜基芯片。</p>
     */
    public static final DeferredBlock<LogicChipBlock> IRON_LOGIC_CHIP = BLOCKS.registerBlock(
            "iron_logic_chip",
            properties -> new LogicChipBlock(ChipTier.IRON, properties),
            () -> chipProperties(3.0F, 8.0F)
    );

    /**
     * 金基逻辑芯片方块。
     *
     * <p>金基芯片是 v0.1.0 中最高等级的单芯片载体，使用更高硬度和爆炸抗性体现工艺等级。</p>
     */
    public static final DeferredBlock<LogicChipBlock> GOLD_LOGIC_CHIP = BLOCKS.registerBlock(
            "gold_logic_chip",
            properties -> new LogicChipBlock(ChipTier.GOLD, properties),
            () -> chipProperties(4.0F, 10.0F)
    );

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

    /**
     * 创建芯片方块基础属性。
     *
     * @param hardness 破坏硬度。
     * @param resistance 爆炸抗性。
     * @return 需要正确工具采集的方块属性。
     */
    private static BlockBehaviour.Properties chipProperties(float hardness, float resistance) {
        return Block.Properties.of()
                .strength(hardness, resistance)
                .requiresCorrectToolForDrops();
    }
}
