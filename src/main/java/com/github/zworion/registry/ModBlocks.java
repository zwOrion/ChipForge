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

    /**
     * 初级逻辑芯片方块。
     *
     * <p>初级芯片作为 v0.1.0 最低门槛载体，硬度略低，适合早期红石逻辑实验。</p>
     */
    public static final DeferredBlock<LogicChipBlock> BASIC_LOGIC_CHIP = BLOCKS.register(
            "basic_logic_chip",
            () -> new LogicChipBlock(ChipTier.BASIC, chipProperties(2.0F, 6.0F))
    );

    /**
     * 中级逻辑芯片方块。
     *
     * <p>中级芯片拥有更高复杂度和频率承载能力，方块强度也略高于初级芯片。</p>
     */
    public static final DeferredBlock<LogicChipBlock> ADVANCED_LOGIC_CHIP = BLOCKS.register(
            "advanced_logic_chip",
            () -> new LogicChipBlock(ChipTier.ADVANCED, chipProperties(3.0F, 8.0F))
    );

    /**
     * 高级逻辑芯片方块。
     *
     * <p>高级芯片是 v0.1.0 中最高等级的单芯片载体，使用更高硬度和爆炸抗性体现工艺等级。</p>
     */
    public static final DeferredBlock<LogicChipBlock> ELITE_LOGIC_CHIP = BLOCKS.register(
            "elite_logic_chip",
            () -> new LogicChipBlock(ChipTier.ELITE, chipProperties(4.0F, 10.0F))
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
