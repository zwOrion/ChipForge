package com.github.zworion.registry;

import com.github.zworion.chip.block.LogicChipBlock;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.testblock.block.FrequencyTestBlock;
import com.github.zworion.testchip.block.TestChipBoxBlock;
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
     * 频率测试方块。
     *
     * <p>该方块只用于开发和手工验收，通过创造物品栏获取，不提供生存配方。</p>
     */
    public static final DeferredBlock<FrequencyTestBlock> FREQUENCY_TEST_BLOCK = BLOCKS.registerBlock(
            "frequency_test_block",
            FrequencyTestBlock::new,
            () -> Block.Properties.of().strength(1.0F, 3.0F)
    );

    /**
     * 测试芯片箱方块。
     *
     * <p>该方块只用于创造模式测试，右键打开非容器式 GUI 并无限发放预设固化芯片，不提供生存配方。</p>
     */
    public static final DeferredBlock<TestChipBoxBlock> TEST_CHIP_BOX = BLOCKS.registerBlock(
            "test_chip_box",
            TestChipBoxBlock::new,
            () -> Block.Properties.of().strength(2.0F, 2.5F)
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
                /*
                 * 芯片方块不应该充当原版红石导体。
                 *
                 * <p>输入信号可以通过相邻方块的 getSignal 读取，输出信号也由 getSignal / getDirectSignal 提供。
                 * 这里显式关闭导电，目的是阻断“输入侧把电通过方块本体串到其他侧面”的原版传导路径，
                 * 避免熔毁态或禁用面出现南北上下误触发。</p>
                 */
                .isRedstoneConductor((state, level, pos) -> false)
                .requiresCorrectToolForDrops();
    }
}
