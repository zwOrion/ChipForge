package com.github.zworion.registry;

import com.github.zworion.chip.block.LogicChipBlockEntity;
import com.github.zworion.testblock.block.FrequencyTestBlockEntity;
import com.github.zworion.testchip.block.TestChipBoxBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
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
     * 铜基逻辑芯片 BlockEntityType。
     *
     * <p>该类型只允许绑定铜基芯片方块，便于后续调试日志、数据迁移和 GameTest 精确定位等级。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicChipBlockEntity>> COPPER_LOGIC_CHIP = BLOCK_ENTITY_TYPES.register(
            "copper_logic_chip",
            () -> new BlockEntityType<>(LogicChipBlockEntity::new, ModBlocks.COPPER_LOGIC_CHIP.get())
    );

    /**
     * 铁基逻辑芯片 BlockEntityType。
     *
     * <p>虽然三个等级共用同一个 Java 类，但注册为独立类型可以保持存档 ID 与玩家看到的方块等级一致。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicChipBlockEntity>> IRON_LOGIC_CHIP = BLOCK_ENTITY_TYPES.register(
            "iron_logic_chip",
            () -> new BlockEntityType<>(LogicChipBlockEntity::new, ModBlocks.IRON_LOGIC_CHIP.get())
    );

    /**
     * 金基逻辑芯片 BlockEntityType。
     *
     * <p>金基芯片拥有独立注册 ID，后续如果金基芯片需要额外服务端行为，可以在不迁移低等级类型的情况下扩展。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogicChipBlockEntity>> GOLD_LOGIC_CHIP = BLOCK_ENTITY_TYPES.register(
            "gold_logic_chip",
            () -> new BlockEntityType<>(LogicChipBlockEntity::new, ModBlocks.GOLD_LOGIC_CHIP.get())
    );

    /**
     * 频率测试方块 BlockEntityType。
     *
     * <p>该类型只绑定测试方块，用于保存频率、强度并执行服务端红石脉冲调度。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FrequencyTestBlockEntity>> FREQUENCY_TEST_BLOCK = BLOCK_ENTITY_TYPES.register(
            "frequency_test_block",
            () -> new BlockEntityType<>(FrequencyTestBlockEntity::new, ModBlocks.FREQUENCY_TEST_BLOCK.get())
    );

    /**
     * 测试芯片箱 BlockEntityType。
     *
     * <p>该类型只绑定测试芯片箱方块。实体不保存库存，仅作为菜单 stillValid 校验目标。</p>
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TestChipBoxBlockEntity>> TEST_CHIP_BOX = BLOCK_ENTITY_TYPES.register(
            "test_chip_box",
            () -> new BlockEntityType<>(TestChipBoxBlockEntity::new, ModBlocks.TEST_CHIP_BOX.get())
    );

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
